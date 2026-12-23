package io.github.macias34.inertia.boot

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.sun.net.httpserver.HttpServer
import io.github.macias34.inertia.HttpSsrGateway
import io.github.macias34.inertia.InertiaConfig
import io.github.macias34.inertia.InertiaFilter
import io.github.macias34.inertia.MergingSessionFlashMapManager
import io.github.macias34.inertia.RootView
import io.github.macias34.inertia.SsrGateway
import io.github.macias34.inertia.SsrResponse
import io.github.macias34.inertia.precognition.PrecognitionAdvisor
import io.github.macias34.inertia.precognition.PrecognitionExceptionResolver
import io.github.macias34.inertia.precognition.PrecognitionFilter
import io.github.macias34.inertia.precognition.PrecognitionInterceptorConfigurer
import io.github.macias34.inertia.precognition.PrecognitiveControllersCheck
import io.github.macias34.inertia.validation.InertiaValidationExceptionResolver
import io.github.macias34.inertia.vite.Vite
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration
import org.springframework.boot.test.context.assertj.AssertableWebApplicationContext
import org.springframework.boot.test.context.runner.WebApplicationContextRunner
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.validation.SmartValidator
import org.springframework.web.servlet.FlashMapManager
import org.springframework.web.servlet.support.SessionFlashMapManager
import tools.jackson.databind.json.JsonMapper
import java.net.InetSocketAddress
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText

private val webAppWithBoot = WebApplicationContextRunner().withConfiguration(
    AutoConfigurations.of(
        JacksonAutoConfiguration::class.java,
        ValidationAutoConfiguration::class.java,
        WebMvcAutoConfiguration::class.java,
        InertiaAutoConfiguration::class.java,
    ),
)

private fun AssertableWebApplicationContext.theContext() = this.sourceApplicationContext

private val renderedOnTheServer = SsrResponse(head = "<title>rendered</title>", body = "<div>on the server</div>")

private fun withAnSsrServer(renderingAt: String, use: (url: String) -> Unit) {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext(renderingAt) { exchange ->
        val answer = """{"head":["<title>rendered</title>"],"body":"<div>on the server</div>"}""".toByteArray()
        exchange.responseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(200, answer.size.toLong())
        exchange.responseBody.use { it.write(answer) }
    }
    server.start()
    try {
        use("http://127.0.0.1:${server.address.port}")
    } finally {
        server.stop(0)
    }
}

private fun SsrGateway?.renderedPage(): SsrResponse? =
    this?.dispatch(page = JsonMapper().createObjectNode(), request = MockHttpServletRequest())

private fun manifestFile(content: String): Path =
    createTempDirectory("manifest").resolve("manifest.json").also { it.writeText(content) }

class InertiaAutoConfigurationTest :
    FunSpec({
        test("an empty web app gets every bean") {
            webAppWithBoot.run { assertable ->
                val context = assertable.theContext()

                context.getBean(InertiaConfig::class.java).shouldBeInstanceOf<InertiaConfig>()
                context.getBean("inertiaFilter").shouldBeInstanceOf<FilterRegistrationBean<*>>()
                context.getBean("precognitionFilter").shouldBeInstanceOf<FilterRegistrationBean<*>>()
                context.getBean(PrecognitionAdvisor::class.java).shouldBeInstanceOf<PrecognitionAdvisor>()
                context.getBeansOfType(InertiaValidationExceptionResolver::class.java).size shouldBe 1
                context.getBeansOfType(PrecognitionExceptionResolver::class.java).size shouldBe 1
                context.getBeansOfType(PrecognitionInterceptorConfigurer::class.java).size shouldBe 1
                context.getBeansOfType(PrecognitiveControllersCheck::class.java).size shouldBe 1
            }
        }

        test("the flash map manager is the merging one, with WebMvc auto-configuration present") {
            webAppWithBoot.run { assertable ->
                val context = assertable.theContext()

                context.getBean("flashMapManager").shouldBeInstanceOf<MergingSessionFlashMapManager>()
                context.getBeansOfType(FlashMapManager::class.java).size shouldBe 1
            }
        }

        test("the filters sit on every path at the order of the library") {
            webAppWithBoot.run { assertable ->
                val inertia = assertable.theContext().getBean("inertiaFilter") as FilterRegistrationBean<*>
                val precognition = assertable.theContext().getBean("precognitionFilter") as FilterRegistrationBean<*>

                inertia.urlPatterns.toList() shouldContainExactly listOf("/*")
                inertia.order shouldBe InertiaFilter.ORDER
                precognition.urlPatterns.toList() shouldContainExactly listOf("/*")
                precognition.order shouldBe PrecognitionFilter.ORDER
            }
        }

        test("the config takes the context's JsonMapper and SmartValidator") {
            webAppWithBoot.run { assertable ->
                val context = assertable.theContext()
                val config = context.getBean(InertiaConfig::class.java)

                (config.jsonMapper === context.getBean(JsonMapper::class.java)) shouldBe true
                (config.validator === context.getBean(SmartValidator::class.java)) shouldBe true
            }
        }

        test("inertia.* sets the defaults of every page") {
            webAppWithBoot.withPropertyValues(
                "inertia.encrypt-history=true",
                "inertia.all-errors=true",
                "inertia.store-previous-url=true",
                "inertia.preserve-big-integers=true",
            ).run { assertable ->
                val config = assertable.theContext().getBean(InertiaConfig::class.java)

                config.encryptHistory shouldBe true
                config.allErrors shouldBe true
                config.storePreviousUrl shouldBe true
                config.preserveBigIntegers shouldBe true
            }
        }

        test("without inertia.ssr.enabled there is no gateway") {
            webAppWithBoot.run { assertable ->
                assertable.theContext().getBean(InertiaConfig::class.java).ssr shouldBe null
            }
        }

        test("inertia.ssr.enabled=true gives an HttpSsrGateway at the configured url") {
            withAnSsrServer(renderingAt = "/render") { server ->
                webAppWithBoot.withPropertyValues(
                    "inertia.ssr.enabled=true",
                    "inertia.ssr.url=$server",
                    "inertia.ssr.timeout=2s",
                ).run { assertable ->
                    val ssr = assertable.theContext().getBean(InertiaConfig::class.java).ssr

                    ssr.shouldBeInstanceOf<HttpSsrGateway>()
                    ssr.renderedPage() shouldBe renderedOnTheServer
                }
            }
        }

        test("inertia.ssr.hot-url sends the render to the Vite dev server's /__inertia_ssr, not to /render") {
            withAnSsrServer(renderingAt = "/__inertia_ssr") { devServer ->
                webAppWithBoot.withPropertyValues(
                    "inertia.ssr.enabled=true",
                    "inertia.ssr.url=$devServer",
                    "inertia.ssr.hot-url=$devServer",
                ).run { assertable ->
                    assertable.theContext().getBean(InertiaConfig::class.java).ssr.renderedPage() shouldBe
                        renderedOnTheServer
                }
            }
        }

        listOf("empty" to "", "blank" to "   ").forEach { (kind, hotUrl) ->
            test("a $kind hot url counts as unset: the render goes to the SSR server's /render") {
                withAnSsrServer(renderingAt = "/render") { server ->
                    webAppWithBoot.withPropertyValues(
                        "inertia.ssr.enabled=true",
                        "inertia.ssr.url=$server",
                        "inertia.ssr.hot-url=$hotUrl",
                    ).run { assertable ->
                        assertable.theContext().getBean(InertiaConfig::class.java).ssr.renderedPage() shouldBe
                            renderedOnTheServer
                    }
                }
            }
        }

        test("an app's own InertiaConfig wins") {
            val own = InertiaConfig(rootView = RootView { _, _ -> "own" })

            webAppWithBoot.withBean("appsOwnConfig", InertiaConfig::class.java, { own }).run { assertable ->
                val context = assertable.theContext()

                context.getBeansOfType(InertiaConfig::class.java).values.toList() shouldBe listOf(own)
                context.containsBean("inertiaConfig") shouldBe false
            }
        }

        test("an app's own flashMapManager wins") {
            webAppWithBoot
                .withBean("flashMapManager", FlashMapManager::class.java, { SessionFlashMapManager() })
                .run { assertable ->
                    assertable.theContext().getBean("flashMapManager").shouldBeInstanceOf<SessionFlashMapManager>()
                    (assertable.theContext().getBean("flashMapManager") is MergingSessionFlashMapManager) shouldBe false
                }
        }

        test("the version is the hash of the manifest, and empty without one") {
            val manifest = manifestFile("""{"src/main.tsx":{"file":"assets/main.js"}}""")

            webAppWithBoot.withPropertyValues("inertia.vite.manifest=file:$manifest").run { assertable ->
                val version = assertable.theContext().getBean(
                    InertiaConfig::class.java,
                ).version(MockHttpServletRequest())

                version.length shouldBe 64
            }
            webAppWithBoot.run { assertable ->
                assertable.theContext().getBean(InertiaConfig::class.java).version(MockHttpServletRequest()) shouldBe ""
            }
        }

        test("in dev, with the dev server url, the version is empty although a manifest exists") {
            val manifest = manifestFile("""{"src/main.tsx":{"file":"assets/main.js"}}""")

            webAppWithBoot.withPropertyValues(
                "inertia.vite.manifest=file:$manifest",
                "inertia.vite.dev-server-url=http://localhost:5173",
            ).run { assertable ->
                assertable.theContext().getBean(InertiaConfig::class.java).version(MockHttpServletRequest()) shouldBe ""
            }
        }

        listOf("empty" to "", "blank" to "   ").forEach { (kind, devServerUrl) ->
            test("a $kind dev server url counts as unset: the manifest Vite bean and its hash as the version") {
                val manifest = manifestFile("""{"src/main.tsx":{"file":"assets/main.js"}}""")

                webAppWithBoot.withPropertyValues(
                    "inertia.vite.manifest=file:$manifest",
                    "inertia.vite.dev-server-url=$devServerUrl",
                ).run { assertable ->
                    val context = assertable.theContext()

                    context.getBeansOfType(Vite::class.java).size shouldBe 1
                    context.getBean("inertiaViteManifest").shouldBeInstanceOf<Vite>()
                    context.getBean(InertiaConfig::class.java).version(MockHttpServletRequest()).length shouldBe 64
                }
            }
        }

        test("an app with neither a manifest nor a dev server url is warned at startup") {
            val logger = LoggerFactory.getLogger(InertiaAutoConfiguration::class.java.name) as Logger
            val logged = ListAppender<ILoggingEvent>().also { it.start() }
            logger.addAppender(logged)
            try {
                webAppWithBoot.withPropertyValues("inertia.vite.manifest=classpath:/nowhere/manifest.json").run { }
            } finally {
                logger.detachAppender(logged)
            }

            val warnings = logged.list.filter { it.level == Level.WARN }.map { it.formattedMessage }
            warnings.size shouldBe 1
            warnings.single() shouldContain "classpath:/nowhere/manifest.json"
            warnings.single() shouldContain "inertia.vite.dev-server-url"
        }

        test("an app with a dev server url is not warned") {
            val logger = LoggerFactory.getLogger(InertiaAutoConfiguration::class.java.name) as Logger
            val logged = ListAppender<ILoggingEvent>().also { it.start() }
            logger.addAppender(logged)
            try {
                webAppWithBoot.withPropertyValues("inertia.vite.dev-server-url=http://localhost:5173").run { }
            } finally {
                logger.detachAppender(logged)
            }

            logged.list.filter { it.level == Level.WARN } shouldBe emptyList()
        }
    })
