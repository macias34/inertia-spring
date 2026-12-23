package io.github.macias34.inertia.boot

import io.github.macias34.inertia.HttpSsrGateway
import io.github.macias34.inertia.InertiaConfig
import io.github.macias34.inertia.InertiaFilter
import io.github.macias34.inertia.MergingSessionFlashMapManager
import io.github.macias34.inertia.RootView
import io.github.macias34.inertia.SsrGateway
import io.github.macias34.inertia.validation.InertiaValidationExceptionResolver
import io.github.macias34.inertia.vite.Vite
import org.apache.commons.logging.Log
import org.apache.commons.logging.LogFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.autoconfigure.condition.ConditionalOnResource
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Conditional
import org.springframework.context.annotation.Import
import org.springframework.core.io.Resource
import org.springframework.core.io.ResourceLoader
import org.springframework.validation.SmartValidator
import org.springframework.web.servlet.FlashMapManager
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.kotlinModule
import kotlin.time.toKotlinDuration

@AutoConfiguration(
    before = [WebMvcAutoConfiguration::class],
    after = [JacksonAutoConfiguration::class, ValidationAutoConfiguration::class],
)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(InertiaProperties::class)
@Import(PrecognitionConfiguration::class)
public class InertiaAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(Vite::class)
    @Conditional(ViteDevServerConfigured::class)
    public fun inertiaViteDevServer(properties: InertiaProperties): Vite =
        Vite.ofDevServer(url = checkNotNull(properties.vite.devServerUrl), base = properties.vite.base)

    @Bean
    @ConditionalOnMissingBean(Vite::class)
    @ConditionalOnResource(resources = ["\${inertia.vite.manifest:classpath:/static/build/.vite/manifest.json}"])
    public fun inertiaViteManifest(properties: InertiaProperties, resourceLoader: ResourceLoader): Vite {
        val manifest = resourceLoader.getResource(properties.vite.manifest)

        return Vite.ofManifest(
            manifest = manifest.contentAsByteArray,
            source = properties.vite.manifest,
            base = properties.vite.base,
        )
    }

    @Bean
    @ConditionalOnMissingBean(RootView::class)
    public fun inertiaRootView(
        properties: InertiaProperties,
        resourceLoader: ResourceLoader,
        vite: ObjectProvider<Vite>,
    ): RootView {
        val template: Resource = resourceLoader.getResource(properties.rootView)
        val theAppHasNoVite = vite.getIfAvailable() == null
        if (theAppHasNoVite) {
            log.warn(
                "No Vite build found: the manifest ${properties.vite.manifest} does not exist and " +
                    "inertia.vite.dev-server-url is not set, so pages carry no script tags " +
                    "and the asset version is empty",
            )
        }
        val reactRefreshIsOn = properties.vite.reactRefresh
        val viteTags = vite.getIfAvailable()
            ?.let { found ->
                val reactRefresh = if (reactRefreshIsOn) found.reactRefresh().lines() else emptyList()
                reactRefresh + found.tags(properties.vite.entry)
            }
            .orEmpty()
            .filter { it.isNotEmpty() }
            .joinToString(separator = "\n")

        return TemplateRootView(template = template, viteTags = viteTags)
    }

    @Bean
    @ConditionalOnMissingBean(SsrGateway::class)
    @ConditionalOnProperty(prefix = "inertia.ssr", name = ["enabled"], havingValue = "true")
    public fun inertiaSsrGateway(properties: InertiaProperties): SsrGateway {
        val hotUrl = properties.ssr.hotUrl
        val hotUrlIsSet = !hotUrl.isNullOrBlank()

        return HttpSsrGateway(
            url = properties.ssr.url,
            hotUrl = if (hotUrlIsSet) hotUrl else null,
            timeout = properties.ssr.timeout.toKotlinDuration(),
            throwOnError = properties.ssr.throwOnError,
        )
    }

    @Bean
    @ConditionalOnMissingBean(InertiaConfig::class)
    @Suppress("LongParameterList")
    public fun inertiaConfig(
        properties: InertiaProperties,
        rootView: RootView,
        jsonMapper: ObjectProvider<JsonMapper>,
        validator: ObjectProvider<SmartValidator>,
        shares: ObjectProvider<InertiaShare>,
        vite: ObjectProvider<Vite>,
        ssr: ObjectProvider<SsrGateway>,
    ): InertiaConfig {
        val sharesOfTheApp = shares.orderedStream().toList()
        val assetVersion = vite.getIfAvailable()?.manifestHash().orEmpty()

        return InertiaConfig(
            rootView = rootView,
            version = { assetVersion },
            share = { request -> sharesOfTheApp.forEach { share -> with(share) { share(request) } } },
            encryptHistory = properties.encryptHistory,
            preserveBigIntegers = properties.preserveBigIntegers,
            allErrors = properties.allErrors,
            storePreviousUrl = properties.storePreviousUrl,
            ssr = ssr.getIfAvailable(),
            jsonMapper = jsonMapper.getIfAvailable { JsonMapper.builder().addModule(kotlinModule()).build() },
            validator = validator.getIfUnique(),
        )
    }

    @Bean
    @ConditionalOnMissingBean(name = ["inertiaFilter"])
    public fun inertiaFilter(config: InertiaConfig): FilterRegistrationBean<InertiaFilter> =
        FilterRegistrationBean(InertiaFilter(config)).apply {
            addUrlPatterns("/*")
            order = InertiaFilter.ORDER
        }

    @Bean(name = ["flashMapManager"])
    @ConditionalOnMissingBean(name = ["flashMapManager"])
    public fun flashMapManager(): FlashMapManager = MergingSessionFlashMapManager()

    @Bean
    @ConditionalOnMissingBean(InertiaValidationExceptionResolver::class)
    public fun inertiaValidationExceptionResolver(): InertiaValidationExceptionResolver =
        InertiaValidationExceptionResolver()

    private companion object {
        val log: Log = LogFactory.getLog(InertiaAutoConfiguration::class.java)
    }
}
