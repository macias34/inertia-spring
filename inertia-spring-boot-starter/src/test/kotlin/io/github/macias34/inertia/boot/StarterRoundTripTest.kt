package io.github.macias34.inertia.boot

import io.github.macias34.inertia.Inertia
import io.github.macias34.inertia.precognition.Precognitive
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.util.concurrent.atomic.AtomicInteger

data class Author(val firstName: String)

data class NoteForm(@field:NotBlank val title: String? = null)

class BodiesThatRan {
    val count = AtomicInteger()
}

@Controller
open class NotesController(private val bodies: BodiesThatRan) {
    @GetMapping("/notes")
    open fun index(): ResponseEntity<ByteArray> = Inertia.render("Notes/Index") {
        put(key = "author", value = Author(firstName = "Ada"))
        put(key = "comments", value = deferred { listOf("first") })
        put(key = "items", value = merge(listOf("one")))
    }

    @Precognitive
    @PostMapping("/notes")
    open fun create(@Valid @RequestBody form: NoteForm): ResponseEntity<String> {
        bodies.count.incrementAndGet()
        return ResponseEntity.ok("created ${form.title}")
    }
}

@Configuration
@EnableAutoConfiguration
@Import(NotesController::class)
open class StarterApp {
    @Bean
    open fun bodiesThatRan(): BodiesThatRan = BodiesThatRan()

    @Bean
    open fun shareTheApp(): InertiaShare = InertiaShare { _ -> put(key = "appName", value = "Notes") }
}

private val json = JsonMapper()

private fun pageIn(html: String): JsonNode {
    val data = Regex("""<script data-page="app" type="application/json">(.*?)</script>""").find(html)
    return json.readTree(checkNotNull(data) { "no data-page in $html" }.groupValues[1])
}

@SpringBootTest(classes = [StarterApp::class])
@AutoConfigureMockMvc
class StarterRoundTripTest {
    @Autowired
    lateinit var mvc: MockMvc

    @Autowired
    lateinit var bodies: BodiesThatRan

    @Test
    fun `an HTML visit holds the page in data-page with the shared props`() {
        val html = mvc.perform(get("/notes")).andReturn().response.contentAsString

        val page = pageIn(html)
        page.at("/component").asString() shouldBe "Notes/Index"
        page.at("/props/appName").asString() shouldBe "Notes"
        html shouldContain """<div id="app"></div>"""
        html shouldContain "<head>"
    }

    @Test
    fun `a precognitive post answers 204 without running the body`() {
        val answer = mvc.perform(
            post("/notes").header("Precognition", "true").contentType("application/json").content("""{"title":"A"}"""),
        ).andReturn().response

        answer.status shouldBe 204
        answer.getHeader("Precognition-Success") shouldBe "true"
        bodies.count.get() shouldBe 0
    }

    @Test
    fun `an invalid precognitive post answers 422 with the errors`() {
        val answer = mvc.perform(
            post("/notes").header("Precognition", "true").contentType("application/json").content("""{"title":""}"""),
        ).andReturn().response

        answer.status shouldBe 422
        bodies.count.get() shouldBe 0
    }

    @Nested
    @SpringBootTest(
        classes = [StarterApp::class],
        properties = ["spring.jackson.property-naming-strategy=SNAKE_CASE", "inertia.encrypt-history=true"],
    )
    @AutoConfigureMockMvc
    inner class WithSnakeCaseJackson {
        @Autowired
        lateinit var mvc: MockMvc

        @Test
        fun `props come out in snake case and the keys of the page stay camel case`() {
            val page = pageIn(mvc.perform(get("/notes")).andReturn().response.contentAsString)

            page.at("/props/author/first_name").asString() shouldBe "Ada"
            page.at("/props/author/firstName").isMissingNode shouldBe true
            page.at("/deferredProps/default/0").asString() shouldBe "comments"
            page.at("/mergeProps/0").asString() shouldBe "items"
            page.at("/encryptHistory").asBoolean() shouldBe true
            page.has("deferred_props") shouldBe false
            page.has("merge_props") shouldBe false
            page.has("encrypt_history") shouldBe false
        }
    }

    @Nested
    @SpringBootTest(
        classes = [StarterApp::class],
        properties = ["inertia.vite.dev-server-url=http://localhost:5173", "inertia.vite.entry=src/app.tsx"],
    )
    @AutoConfigureMockMvc
    inner class WithAViteDevServer {
        @Autowired
        lateinit var mvc: MockMvc

        @Test
        fun `the head holds the dev server tags and the React refresh preamble`() {
            val html = mvc.perform(get("/notes")).andReturn().response.contentAsString

            html shouldContain """<script type="module" src="http://localhost:5173/build/@vite/client"></script>"""
            html shouldContain """<script type="module" src="http://localhost:5173/build/src/app.tsx"></script>"""
            html shouldContain "@react-refresh"
            html.indexOf("@vite/client") shouldBe html.substringBefore("</head>").indexOf("@vite/client")
            html shouldNotContain "@inertiaHead"
        }
    }

    @Nested
    @SpringBootTest(
        classes = [StarterApp::class],
        properties = ["inertia.vite.dev-server-url=http://localhost:5173", "inertia.vite.react-refresh=false"],
    )
    @AutoConfigureMockMvc
    inner class WithAViteDevServerAndReactRefreshOff {
        @Autowired
        lateinit var mvc: MockMvc

        @Test
        fun `the head holds the dev server tags without the React refresh preamble`() {
            val head = mvc.perform(get("/notes")).andReturn().response.contentAsString.substringBefore("</head>")

            head shouldContain """<script type="module" src="http://localhost:5173/build/@vite/client"></script>"""
            head shouldNotContain "@react-refresh"
        }
    }

    @Nested
    @SpringBootTest(
        classes = [StarterApp::class],
        properties = ["inertia.vite.manifest=classpath:/vite/manifest.json", "inertia.vite.base=/b/"],
    )
    @AutoConfigureMockMvc
    inner class WithAViteBuild {
        @Autowired
        lateinit var mvc: MockMvc

        @Test
        fun `the head holds the built tags under the base`() {
            val html = mvc.perform(get("/notes")).andReturn().response.contentAsString
            val head = html.substringBefore("</head>")

            head shouldContain """<link rel="stylesheet" href="/b/assets/main.css">"""
            head shouldContain """<script type="module" src="/b/assets/main.js"></script>"""
            head shouldNotContain "@vite/client"
        }
    }

    @Nested
    @SpringBootTest(
        classes = [StarterApp::class],
        properties = ["inertia.root-view=classpath:/templates/mentions-inertia.html"],
    )
    @AutoConfigureMockMvc
    inner class WithATemplateThatMentionsInertia {
        @Autowired
        lateinit var mvc: MockMvc

        @Test
        fun `only the directives are replaced, not the same letters inside other text`() {
            val html = mvc.perform(get("/notes")).andReturn().response.contentAsString

            html shouldContain """<a href="mailto:hello@inertia.dev">hello@inertia.dev</a>"""
            html shouldContain """import "@inertia/ui""""
            html shouldContain """import "@inertiajs/react""""
            html shouldContain """<body><script data-page="app""""
            html.split("""<div id="app"></div>""").size shouldBe 2
        }
    }
}
