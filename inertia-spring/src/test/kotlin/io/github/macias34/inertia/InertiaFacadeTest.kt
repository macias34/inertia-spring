package io.github.macias34.inertia

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping

class InertiaFacadeTest :
    BehaviorSpec({
        fun <T> visitNotes(visit: Visitor.() -> T): T =
            inertiaApp(controllers = listOf(FacadeNotesController()), keepsASession = true, visit = visit)

        Given("a controller that renders through the Inertia facade") {
            When("an Inertia visit asks for the list") {
                val answer = visitNotes { get(path = "/notes", headers = inertiaVisit) }

                Then("the page comes as JSON for that component") {
                    answer.status shouldBe HttpStatus.OK
                    answer.header("X-Inertia") shouldBe "true"
                    answer.page.at("/component") shouldBe json("\"Notes/Index\"")
                }
            }

            When("a form flashes a message and redirects to the list") {
                val page = visitNotes {
                    post(path = "/notes")
                    get(path = "/notes", headers = inertiaVisit).page
                }

                Then("the list shows the message") {
                    page.at("/flash") shouldBe json("""{"message":"Saved"}""")
                }
            }

            When("a form sends the visitor back from a page on this site") {
                val answer = visitNotes {
                    post(path = "/notes/back", headers = mapOf(HttpHeaders.REFERER to "http://localhost/notes"))
                }

                Then("they land on the Referer with See Other") {
                    answer.status shouldBe HttpStatus.SEE_OTHER
                    answer.header(HttpHeaders.LOCATION) shouldBe "http://localhost/notes"
                }
            }

            When("a handler sends the visitor to another site") {
                val answer = visitNotes { get(path = "/notes/away", headers = inertiaVisit) }

                Then("an Inertia visit gets the location answer") {
                    answer.status shouldBe HttpStatus.CONFLICT
                    answer.header("X-Inertia-Location") shouldBe "https://example.com"
                }
            }

            When("a handler shares a prop for the page it renders") {
                val answer = visitNotes { get(path = "/notes/shared", headers = inertiaVisit) }

                Then("the page carries it") {
                    answer.page.at("/props/appName") shouldBe json("\"Notes\"")
                }
            }
        }

        Given("code that no request runs") {
            Then("render is refused") {
                val refusal = shouldThrow<IllegalStateException> { Inertia.render(component = "Notes/Index") }

                refusal.message shouldBe "Inertia.render runs inside a request that DispatcherServlet handles"
            }
        }
    })

@Controller
private class FacadeNotesController {
    @GetMapping("/notes")
    fun index() = Inertia.render(component = "Notes/Index") { put(key = "notes", value = listOf("one")) }

    @PostMapping("/notes")
    fun add(): String {
        Inertia.flash(key = "message", value = "Saved")
        return "redirect:/notes"
    }

    @PostMapping("/notes/back")
    fun back(): ResponseEntity<Void> = Inertia.back()

    @GetMapping("/notes/away")
    fun away(): ResponseEntity<Void> = Inertia.location("https://example.com")

    @GetMapping("/notes/shared")
    fun shared(): ResponseEntity<ByteArray> {
        Inertia.share { put(key = "appName", value = "Notes") }
        return Inertia.render(component = "Notes/Index")
    }
}
