package io.github.macias34.gallery

import io.github.macias34.gallery.notes.NoteRepository
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.datatest.withData
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.springframework.beans.factory.getBean
import org.springframework.boot.runApplication
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.time.Duration.Companion.seconds

private const val SAVED = "ran;desc=\"notes.save()\""

private val HttpResponse<*>.aNoteWasSaved: Boolean
    get() = headers().allValues("Server-Timing").any { it.startsWith(SAVED) }

class VisitorNotesTest :
    BehaviorSpec({
        val app = runApplication<GalleryApplication>("--server.port=0", "--gallery.visitor-notes.deleted-every=500ms")
        val repository = app.getBean<NoteRepository>()
        val sampleTitles = repository.findAll().map { it.title }
        val browser = HttpClient.newHttpClient()

        afterSpec { app.close() }

        fun send(path: String, form: String): HttpResponse<Void> {
            val address = URI.create("http://localhost:${app.environment.getProperty("local.server.port")}$path")
            val request = HttpRequest.newBuilder(address)
                .header("Content-Type", "application/json")
                .header("X-Inertia", "true")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build()
            return browser.send(request, HttpResponse.BodyHandlers.discarding())
        }

        Given("the forty sample notes") {
            sampleTitles shouldHaveSize 40

            When("a visitor adds a note and invites someone") {
                val note = send(path = "/form", form = """{"title":"Hello","body":"From a visitor."}""")
                val invitation = send(
                    path = "/live-validation",
                    form = """{"name":"Alan","email":"alan@example.com"}""",
                )

                Then("both are saved, and the next cleanup leaves only the samples") {
                    note.aNoteWasSaved shouldBe true
                    invitation.aNoteWasSaved shouldBe true

                    eventually(5.seconds) {
                        repository.findAll().map { it.title } shouldBe sampleTitles
                    }
                }
            }
        }

        Given("a visitor who sends texts that are too long") {
            withData(
                nameFn = { (path, _) -> "nothing is saved through $path" },
                "/form" to """{"title":"Hello","body":"${"a".repeat(201)}"}""",
                "/live-validation" to """{"name":"${"a".repeat(41)}","email":"alan@example.com"}""",
                "/live-validation" to """{"name":"Alan","email":"alan@${"a.".repeat(40)}com"}""",
            ) { (path, form) ->
                val response = send(path = path, form = form)

                response.statusCode() shouldBe 303
                response.aNoteWasSaved shouldBe false
            }
        }
    })
