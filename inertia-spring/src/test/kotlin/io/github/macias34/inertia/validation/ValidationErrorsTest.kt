package io.github.macias34.inertia.validation

import io.github.macias34.inertia.Inertia
import io.github.macias34.inertia.InertiaConfig
import io.github.macias34.inertia.Visitor
import io.github.macias34.inertia.bodyOnlyRootView
import io.github.macias34.inertia.inertiaApp
import io.github.macias34.inertia.inertiaVisit
import io.github.macias34.inertia.json
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import org.springframework.context.MessageSource
import org.springframework.context.support.StaticMessageSource
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.validation.Errors
import org.springframework.validation.Validator
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean
import org.springframework.web.ErrorResponse
import org.springframework.web.bind.WebDataBinder
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.InitBinder
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.bind.annotation.RestControllerAdvice
import tools.jackson.databind.JsonNode
import java.util.Locale
import java.util.function.Supplier

data class Item(@field:Size(min = 3, message = "Too short.") val name: String)

data class NoteForm(
    @field:NotBlank(message = "The title field is required.") val title: String,
    @field:Valid val items: List<Item> = emptyList(),
)

private const val BLANK_TITLE = """{"title":""}"""

private val formPage = mapOf(HttpHeaders.REFERER to "http://localhost/notes/new") + inertiaVisit

private val validator = LocalValidatorFactoryBean().apply { afterPropertiesSet() }

private val config = InertiaConfig(rootView = bodyOnlyRootView, validator = validator)

private fun rootCauseOf(failure: Throwable): Throwable = generateSequence(failure) { it.cause }.last()

private data class WentBack(val status: HttpStatusCode, val location: String?, val errorsOnTheForm: JsonNode)

private fun Visitor.postThenOpenTheForm(path: String, json: String? = null): WentBack {
    val answer = post(path = path, headers = formPage, json = json)
    val errorsOnTheForm = get(path = "/notes/new", headers = inertiaVisit).page.at("/props/errors")

    return WentBack(
        status = answer.status,
        location = answer.header(HttpHeaders.LOCATION),
        errorsOnTheForm = errorsOnTheForm,
    )
}

private fun <T> validating(visit: Visitor.() -> T): T = inertiaApp(
    config = config,
    controllers = listOf(
        NotesFormController(),
        NotesApiController(),
        UniqueTitlesController(),
        PagesController(),
    ),
    resolvers = listOf(InertiaValidationExceptionResolver()),
    keepsASession = true,
    beans = { registerBean("messageSource", MessageSource::class.java, Supplier { messagesOfTheApp }) },
    visit = visit,
)

class ValidationErrorsTest :
    BehaviorSpec({
        Given("a form controller and a JSON API controller taking the same @Valid form") {
            When("an Inertia form post has a blank title") {
                val wentBack = validating { postThenOpenTheForm(path = "/notes", json = BLANK_TITLE) }

                Then("it goes back to the Referer with the error") {
                    wentBack.status shouldBe HttpStatus.SEE_OTHER
                    wentBack.location shouldBe "http://localhost/notes/new"
                    wentBack.errorsOnTheForm shouldBe json("""{"title":"The title field is required."}""")
                }
            }

            When("a list item is too short") {
                val errors = validating {
                    post(path = "/notes", headers = formPage, json = """{"title":"ok","items":[{"name":"ab"}]}""")
                    get(path = "/notes/new", headers = inertiaVisit).page.at("/props/errors")
                }

                Then("the error is keyed with dots") {
                    errors shouldBe json("""{"items.0.name":"Too short."}""")
                }
            }

            When("the visit names an error bag") {
                val errors = validating {
                    val headers = formPage + ("X-Inertia-Error-Bag" to "createNote")
                    post(path = "/notes", headers = headers, json = BLANK_TITLE)
                    get(path = "/notes/new", headers = headers).page.at("/props/errors")
                }

                Then("the errors sit in that bag") {
                    errors shouldBe json("""{"createNote":{"title":"The title field is required."}}""")
                }
            }

            When("a JSON API request without X-Inertia fails validation") {
                val answer = validating { post(path = "/api/notes", json = BLANK_TITLE) }

                Then("Spring's 400 stays and nothing redirects") {
                    answer.status shouldBe HttpStatus.BAD_REQUEST
                    answer.header(HttpHeaders.LOCATION) shouldBe null
                }
            }

            When("a handler calls Inertia.validate on an invalid form and does not catch") {
                val wentBack = validating { postThenOpenTheForm(path = "/notes/validate") }

                Then("an Inertia visit goes back with the errors") {
                    wentBack.status shouldBe HttpStatus.SEE_OTHER
                    wentBack.location shouldBe "http://localhost/notes/new"
                    wentBack.errorsOnTheForm shouldBe json("""{"title":"The title field is required."}""")
                }
            }

            When("the same handler runs for a request without X-Inertia") {
                val answer = validating { post(path = "/notes/validate") }

                Then("Spring's 400 stays and nothing redirects") {
                    answer.status shouldBe HttpStatus.BAD_REQUEST
                    answer.header(HttpHeaders.LOCATION) shouldBe null
                }
            }

            When("an app's exception handler answers the exception of Inertia.validate as an ErrorResponse") {
                val answer = inertiaApp(
                    config = config,
                    controllers = listOf(NotesFormController(), AnswersErrorResponses()),
                    resolvers = listOf(InertiaValidationExceptionResolver()),
                    visit = { post(path = "/notes/validate") },
                )

                Then("the problem detail is a 400 that carries the errors") {
                    answer.status shouldBe HttpStatus.BAD_REQUEST
                    json(answer.body).at("/errors") shouldBe json("""{"title":["The title field is required."]}""")
                }
            }

            When("a Spring Validator rejects a field with a code that messages.properties holds") {
                val errors = validating {
                    post(path = "/notes/unique", headers = formPage, json = """{"title":"Taken"}""")
                    get(path = "/notes/new", headers = inertiaVisit).page.at("/props/errors")
                }

                Then("the page gets the message of that code") {
                    errors shouldBe json("""{"title":"There is a note called Taken already."}""")
                }
            }

            When("the visitor speaks Polish and the code has a Polish message") {
                val errors = validating {
                    val inPolish = formPage + (HttpHeaders.ACCEPT_LANGUAGE to "pl")
                    post(path = "/notes/unique", headers = inPolish, json = """{"title":"Taken"}""")
                    get(path = "/notes/new", headers = inertiaVisit).page.at("/props/errors")
                }

                Then("the page gets the Polish message") {
                    errors shouldBe json("""{"title":"Notatka Taken już istnieje."}""")
                }
            }

            When("a Spring Validator rejects a field with a code that no message exists for") {
                val errors = validating {
                    post(path = "/notes/unique", headers = formPage, json = """{"title":"Reserved"}""")
                    get(path = "/notes/new", headers = inertiaVisit).page.at("/props/errors")
                }

                Then("the page gets the code, not an empty message") {
                    errors shouldBe json("""{"title":"title.reserved"}""")
                }
            }

            When("Inertia.validate runs without a configured validator") {
                val refusal = inertiaApp(
                    controllers = listOf(NotesFormController()),
                    visit = { runCatching { post(path = "/notes/validate") }.exceptionOrNull()?.let(::rootCauseOf) },
                )

                Then("it says what is missing") {
                    refusal.shouldBeInstanceOf<IllegalStateException>().message shouldBe
                        "Inertia.validate needs InertiaConfig.validator"
                }
            }
        }

        Given("a controller with constraints on its parameters") {
            When("a query parameter, a header and a path variable with names of their own fail") {
                val errors = validating {
                    get(path = "/notes/7/pages?per_page=500&page=0", headers = formPage + ("X-Sort-By" to "colour"))
                    get(path = "/notes/new", headers = inertiaVisit).page.at("/props/errors")
                }

                Then("each error has the name the request used, or the parameter's own when it has no other") {
                    errors shouldBe json(
                        """
                        {
                            "note-id":"No such note.",
                            "per_page":"A page can't hold more than 100 notes.",
                            "page":"Pages start at 1.",
                            "X-Sort-By":"Sort by title or date."
                        }
                        """,
                    )
                }
            }
        }
    })

@Controller
private class NotesFormController {
    @GetMapping("/notes/new")
    fun form() = Inertia.render(component = "Notes/New")

    @PostMapping("/notes")
    fun create(@Valid @RequestBody @Suppress("UnusedParameter") form: NoteForm): ResponseEntity<Void> = Inertia.back()

    @PostMapping("/notes/validate")
    fun validate(): ResponseEntity<Void> {
        Inertia.validate(NoteForm(title = ""))
        return Inertia.back()
    }
}

@Controller
private class UniqueTitlesController {
    @InitBinder
    fun titlesAreUnique(binder: WebDataBinder) {
        binder.addValidators(TitlesAreUnique)
    }

    @PostMapping("/notes/unique")
    fun create(@Valid @RequestBody @Suppress("UnusedParameter") form: NoteForm): ResponseEntity<Void> = Inertia.back()
}

private object TitlesAreUnique : Validator {
    override fun supports(type: Class<*>): Boolean = type == NoteForm::class.java

    override fun validate(target: Any, errors: Errors) {
        when (val title = (target as NoteForm).title) {
            "Taken" -> errors.rejectValue("title", "title.taken", arrayOf(title), null)
            "Reserved" -> errors.rejectValue("title", "title.reserved")
        }
    }
}

private val messagesOfTheApp = StaticMessageSource().apply {
    addMessage("title.taken", Locale.ENGLISH, "There is a note called {0} already.")
    addMessage("title.taken", Locale.forLanguageTag("pl"), "Notatka {0} już istnieje.")
}

@Controller
private class PagesController {
    @GetMapping("/notes/{note-id}/pages")
    fun pages(
        @PathVariable("note-id") @Max(value = 5, message = "No such note.") noteId: Int,
        @RequestParam("per_page") @Max(value = 100, message = "A page can't hold more than 100 notes.") perPage: Int,
        @RequestParam @Min(value = 1, message = "Pages start at 1.") page: Int,
        @RequestHeader(name = "X-Sort-By")
        @Pattern(regexp = "title|date", message = "Sort by title or date.")
        sortBy: String,
    ): ResponseEntity<String> = ResponseEntity.ok("$noteId $perPage $page $sortBy")
}

@RestController
private class NotesApiController {
    @PostMapping("/api/notes")
    fun create(@Valid @RequestBody form: NoteForm): NoteForm = form
}

@RestControllerAdvice
private class AnswersErrorResponses {
    @ExceptionHandler
    fun answer(invalid: InertiaValidationException): ErrorResponse = invalid
}
