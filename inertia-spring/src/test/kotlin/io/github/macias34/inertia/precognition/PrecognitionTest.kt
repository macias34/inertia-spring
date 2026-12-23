package io.github.macias34.inertia.precognition

import io.github.macias34.inertia.Inertia
import io.github.macias34.inertia.InertiaConfig
import io.github.macias34.inertia.ReceivedResponse
import io.github.macias34.inertia.Visitor
import io.github.macias34.inertia.bodyOnlyRootView
import io.github.macias34.inertia.inertiaApp
import io.github.macias34.inertia.inertiaVisit
import io.github.macias34.inertia.json
import io.github.macias34.inertia.validation.InertiaValidationException
import io.github.macias34.inertia.validation.InertiaValidationExceptionResolver
import io.github.macias34.inertia.validation.NoteForm
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import jakarta.servlet.Filter
import jakarta.servlet.FilterChain
import jakarta.servlet.ServletRequest
import jakarta.servlet.ServletResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import jakarta.validation.groups.Default
import org.springframework.aop.framework.autoproxy.InfrastructureAdvisorAutoProxyCreator
import org.springframework.context.annotation.AnnotatedBeanDefinitionReader
import org.springframework.core.Ordered
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.validation.annotation.Validated
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.context.support.GenericWebApplicationContext
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.servlet.HandlerExceptionResolver
import org.springframework.web.servlet.HandlerInterceptor
import org.springframework.web.servlet.ModelAndView
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody
import tools.jackson.databind.JsonNode
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.function.Supplier
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTimedValue

class PrecognitionTest :
    BehaviorSpec({
        Given("a controller method marked @Precognitive that takes a @Valid form") {
            When("a precognitive post sends a valid note") {
                val steps = Steps()
                val answer = precognitionApp(controllers = listOf(PrecognitiveController(steps))) {
                    post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                }

                Then("it answers 204 with Precognition-Success") {
                    answer.status shouldBe HttpStatus.NO_CONTENT
                    answer.header("Precognition-Success") shouldBe "true"
                }

                Then("the answer says it is precognitive and varies on Precognition") {
                    answer.header("Precognition") shouldBe "true"
                    answer.varyTokens shouldContain "Precognition"
                }

                Then("the handler never runs") {
                    steps.taken() shouldBe emptyList()
                }
            }

            When("a precognitive post sends a note with a blank title") {
                val steps = Steps()
                val answer = precognitionApp(controllers = listOf(PrecognitiveController(steps))) {
                    post(path = ROUTE, headers = precognitive, json = BLANK_TITLE)
                }

                Then("it answers 422 with the errors, and the handler never runs") {
                    answer.status shouldBe HttpStatus.UNPROCESSABLE_CONTENT
                    answer.header("Precognition-Success") shouldBe null
                    json(answer.body).at("/errors/title") shouldBe json("""["The title field is required."]""")
                    steps.taken() shouldBe emptyList()
                }
            }

            When("a precognitive post validates only the title, and only an item is invalid") {
                val steps = Steps()
                val answer = precognitionApp(controllers = listOf(PrecognitiveController(steps))) {
                    post(
                        path = ROUTE,
                        headers = precognitiveValidating("title"),
                        json = """{"title":"A title","items":[{"name":"ab"}]}""",
                    )
                }

                Then("validate-only leaves out the other fields: it answers 204 with Precognition-Success") {
                    answer.status shouldBe HttpStatus.NO_CONTENT
                    answer.header("Precognition-Success") shouldBe "true"
                    answer.header("Precognition") shouldBe "true"
                    steps.taken() shouldBe emptyList()
                }
            }

            When("a post without the Precognition header sends a valid note") {
                val steps = Steps()
                val answer = precognitionApp(controllers = listOf(PrecognitiveController(steps))) {
                    post(path = ROUTE, json = VALID_NOTE)
                }

                Then("the handler runs once and its answer goes out without Precognition headers") {
                    steps.taken() shouldBe listOf("handler")
                    answer.body shouldBe "the handler ran for A title"
                    answer.header("Precognition") shouldBe null
                    answer.header("Precognition-Success") shouldBe null
                    answer.varyTokens shouldContain "Precognition"
                }
            }

            When("a precognitive Inertia visit from a form sends a note with a blank title") {
                val answer = precognitionApp(controllers = listOf(PrecognitiveController(Steps()))) {
                    post(path = ROUTE, headers = precognitive + formPage, json = BLANK_TITLE)
                }

                Then("Precognition answers 422 before the Inertia resolver can redirect back") {
                    answer.status shouldBe HttpStatus.UNPROCESSABLE_CONTENT
                    answer.header(HttpHeaders.LOCATION) shouldBe null
                    json(answer.body).at("/errors/title") shouldBe json("""["The title field is required."]""")
                }
            }
        }

        Given("a controller class marked @Precognitive, with a @ModelAttribute method") {
            When("a precognitive post sends a valid note") {
                val steps = Steps()
                val answer = precognitionApp(controllers = listOf(PrecognitiveClassController(steps))) {
                    post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                }

                Then("it answers 204: the model attribute is loaded, but the request-mapping method never runs") {
                    answer.status shouldBe HttpStatus.NO_CONTENT
                    answer.header("Precognition-Success") shouldBe "true"
                    steps.taken() shouldBe listOf("model attribute")
                }
            }

            When("a precognitive post sends a note with a blank title") {
                val steps = Steps()
                val answer = precognitionApp(controllers = listOf(PrecognitiveClassController(steps))) {
                    post(path = ROUTE, headers = precognitive, json = BLANK_TITLE)
                }

                Then("the model attribute method is not stopped, so validation runs and answers 422") {
                    answer.status shouldBe HttpStatus.UNPROCESSABLE_CONTENT
                    json(answer.body).at("/errors/title") shouldBe json("""["The title field is required."]""")
                    steps.taken() shouldBe listOf("model attribute")
                }
            }

            When("a precognitive post sends a valid note in an app without PrecognitionAdvisor, so nothing stops it") {
                val steps = Steps()
                val answer =
                    precognitionApp(controllers = listOf(PrecognitiveClassController(steps)), advised = false) {
                        post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                    }

                Then("the request-mapping method's body runs, so it fails with 500 and tells how to get it stopped") {
                    steps.taken() shouldBe listOf("model attribute", "handler")
                    answer.status shouldBe HttpStatus.INTERNAL_SERVER_ERROR
                    answer.body shouldBe WENT_PAST_ITS_INPUT
                    answer.header("Precognition") shouldBe "true"
                }
            }
        }

        Given("a controller that resolves what it needs, then validates with Inertia.validate, then runs its handler") {
            When("a precognitive post sends a valid note") {
                val steps = Steps()
                val answer = precognitionApp(controllers = listOf(ValidatesInsideController(steps))) {
                    post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                }

                Then("it answers 204 with Precognition-Success, marked precognitive and varying on Precognition") {
                    answer.status shouldBe HttpStatus.NO_CONTENT
                    answer.header("Precognition-Success") shouldBe "true"
                    answer.header("Precognition") shouldBe "true"
                    answer.varyTokens shouldContain "Precognition"
                }

                Then("Inertia.validate stops the request: what comes after it never runs") {
                    steps.taken() shouldBe listOf("resolved")
                }
            }

            When("a precognitive post sends a note with a blank title") {
                val steps = Steps()
                val answer = precognitionApp(controllers = listOf(ValidatesInsideController(steps))) {
                    post(path = ROUTE, headers = precognitive, json = BLANK_TITLE)
                }

                Then("it answers 422 with the errors, and what comes after Inertia.validate never runs") {
                    answer.status shouldBe HttpStatus.UNPROCESSABLE_CONTENT
                    json(answer.body).at("/errors/title") shouldBe json("""["The title field is required."]""")
                    steps.taken() shouldBe listOf("resolved")
                }
            }

            When("a post without the Precognition header sends a valid note") {
                val steps = Steps()
                val answer = precognitionApp(controllers = listOf(ValidatesInsideController(steps))) {
                    post(path = ROUTE, json = VALID_NOTE)
                }

                Then("the whole handler runs") {
                    answer.body shouldBe "the handler ran"
                    steps.taken() shouldBe listOf("resolved", "handler")
                }
            }
        }

        Given("a controller method that takes a @Valid form but is not marked @Precognitive") {
            When("a precognitive post sends a note with a blank title") {
                val answer = precognitionApp(controllers = listOf(ValidatesWithoutStoppingController())) {
                    post(path = ROUTE, headers = precognitive, json = BLANK_TITLE)
                }

                Then("Spring's validation fails before the method, so Precognition answers 422 with the errors") {
                    answer.status shouldBe HttpStatus.UNPROCESSABLE_CONTENT
                    json(answer.body).at("/errors/title") shouldBe json("""["The title field is required."]""")
                }
            }

            When("a precognitive post sends a valid note") {
                val answer = precognitionApp(controllers = listOf(ValidatesWithoutStoppingController())) {
                    post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                }

                Then("the method runs and its own answer goes out, marked precognitive, as for any route") {
                    answer.status shouldBe HttpStatus.OK
                    answer.body shouldBe "the handler ran for A title"
                    answer.header("Precognition") shouldBe "true"
                    answer.header("Precognition-Success") shouldBe null
                }
            }
        }

        Given("a @Precognitive controller that is @Validated, so Spring would check its parameters after the stop") {
            When("the app starts") {
                val refusal = runCatching {
                    precognitionApp(controllers = listOf(ValidatedPrecognitiveController())) { get(path = ROUTE) }
                }.exceptionOrNull()

                Then("it refuses to start and says what to remove, instead of answering 204 for invalid input") {
                    refusal.shouldBeInstanceOf<IllegalStateException>().message shouldBe
                        "@Validated on ValidatedPrecognitiveController makes Spring check its parameters after " +
                        "@Precognitive has stopped the request, so invalid input would get a 204. Remove " +
                        "@Validated from the class: Spring MVC checks the constraints of a controller's " +
                        "parameters without it"
                }
            }
        }

        Given("a @Precognitive controller method in an app without PrecognitionAdvisor, so nothing stops it") {
            When("a precognitive post sends a valid note") {
                val steps = Steps()
                val answer = precognitionApp(controllers = listOf(PrecognitiveController(steps)), advised = false) {
                    post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                }

                Then("the method's body runs, so it fails with 500 and tells the developer how to get it stopped") {
                    steps.taken() shouldBe listOf("handler")
                    answer.status shouldBe HttpStatus.INTERNAL_SERVER_ERROR
                    answer.body shouldBe WENT_PAST_ITS_INPUT
                    answer.header("Precognition") shouldBe "true"
                    answer.header("Precognition-Success") shouldBe null
                }
            }
        }

        Given("a router function that swallows the stop of Inertia.validate and answers itself") {
            When("a precognitive post sends a valid note") {
                val answer = precognitionApp<ReceivedResponse>(routes = routeThatSwallowsTheStop) {
                    post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                }

                Then("no guard covers a handler without @Precognitive: its own answer goes out, marked precognitive") {
                    answer.status shouldBe HttpStatus.OK
                    answer.body shouldBe "the route went on"
                    answer.header("Precognition") shouldBe "true"
                }
            }
        }

        Given("a controller that notes whether its call is precognitive, then validates") {
            When("a request arrives without the Precognition header") {
                val steps = Steps()
                precognitionApp(controllers = listOf(NotesWhetherPrecognitiveController(steps))) {
                    get(path = ROUTE)
                }

                Then("the call is not precognitive") {
                    steps.taken() shouldBe listOf("precognitive: false")
                }
            }

            When("a request arrives with Precognition: true") {
                val steps = Steps()
                precognitionApp(controllers = listOf(NotesWhetherPrecognitiveController(steps))) {
                    get(path = ROUTE, headers = precognitive)
                }

                Then("the call is precognitive") {
                    steps.taken() shouldBe listOf("precognitive: true")
                }
            }

            When("the Precognition filter is not installed and a request arrives with Precognition: true") {
                val steps = Steps()
                val answer = precognitionApp(
                    controllers = listOf(NotesWhetherPrecognitiveController(steps)),
                    precognitionFilter = null,
                ) {
                    get(path = ROUTE, headers = precognitive)
                }

                Then("the call is not precognitive, and the handler answers as for any request") {
                    steps.taken() shouldBe listOf("precognitive: false")
                    answer.body shouldBe "the handler ran"
                }
            }
        }

        Given("an app exception resolver that answers 418 for a teapot") {
            When("a controller throws the teapot") {
                val answer = precognitionApp(
                    controllers = listOf(ThrowsATeapotController()),
                    resolvers = listOf(AnswersTeapotsWith418()),
                ) {
                    post(path = ROUTE)
                }

                Then("the app's resolver sees it and answers 418") {
                    answer.status shouldBe teapotStatus
                }
            }
        }

        precognitionFilters.forEach { (where, precognitionFilter) ->
            Given("a controller that answers without validating its input, $where") {
                When("a precognitive request arrives") {
                    val answer = precognitionApp(
                        controllers = listOf(AnswersWithoutValidatingController()),
                        precognitionFilter = precognitionFilter(),
                    ) {
                        get(path = ROUTE, headers = precognitive)
                    }

                    Then("it is not @Precognitive, so its answer goes out, marked precognitive but not successful") {
                        answer.status shouldBe HttpStatus.OK
                        answer.body shouldBe """{"expected":"response"}"""
                        answer.header("Precognition") shouldBe "true"
                        answer.header("Precognition-Success") shouldBe null
                    }
                }

                When("a request without the Precognition header arrives") {
                    val answer = precognitionApp(
                        controllers = listOf(AnswersWithoutValidatingController()),
                        precognitionFilter = precognitionFilter(),
                    ) {
                        get(path = ROUTE)
                    }

                    Then("the controller's answer goes out without Precognition headers") {
                        answer.body shouldBe """{"expected":"response"}"""
                        answer.header("Precognition") shouldBe null
                        answer.header("Precognition-Success") shouldBe null
                    }
                }
            }
        }

        Given("a router function whose rules differ for precognitive requests") {
            When("a precognitive post sends a valid required integer") {
                val steps = Steps()
                val answer = precognitionApp(routes = routeWithRulesByRequest(steps)) {
                    post(path = ROUTE, headers = precognitive, json = """{"requiredInteger":"1"}""")
                }

                Then("Inertia.validate stops the route: it answers 204 with Precognition-Success") {
                    answer.status shouldBe HttpStatus.NO_CONTENT
                    answer.header("Precognition-Success") shouldBe "true"
                    answer.header("Precognition") shouldBe "true"
                    steps.taken() shouldBe listOf("precognitive: true")
                }
            }

            When("a precognitive post sends a required integer that is not an integer") {
                val steps = Steps()
                val answer = precognitionApp(routes = routeWithRulesByRequest(steps)) {
                    post(path = ROUTE, headers = precognitive, json = """{"requiredInteger":"foo"}""")
                }

                Then("it answers 422 with the error, and the route stops at Inertia.validate") {
                    answer.status shouldBe HttpStatus.UNPROCESSABLE_CONTENT
                    answer.errors() shouldBe
                        json("""{"requiredInteger":["The required integer field must be an integer."]}""")
                    steps.taken() shouldBe listOf("precognitive: true")
                }
            }

            When("a post without the Precognition header sends both integers") {
                val steps = Steps()
                val answer = precognitionApp(routes = routeWithRulesByRequest(steps)) {
                    post(
                        path = ROUTE,
                        json = """{"requiredInteger":"1","requiredIntegerWhenNotPrecognitive":"2"}""",
                    )
                }

                Then("every rule runs and the whole route runs") {
                    answer.body shouldBe "the route ran"
                    steps.taken() shouldBe listOf("precognitive: false", "route")
                }
            }
        }

        Given("a controller whose rules differ for precognitive requests") {
            val notIntegers = """{"requiredInteger":"foo","requiredIntegerWhenNotPrecognitive":"foo"}"""

            When("a precognitive request sends two values that are not integers") {
                val answer = precognitionApp(controllers = listOf(RulesByRequestController())) {
                    post(path = ROUTE, headers = precognitive, json = notIntegers)
                }

                Then("it answers 422 with the error of the rule that applies to precognitive requests only") {
                    answer.status shouldBe HttpStatus.UNPROCESSABLE_CONTENT
                    answer.header("Precognition-Success") shouldBe null
                    answer.errors() shouldBe
                        json("""{"requiredInteger":["The required integer field must be an integer."]}""")
                }
            }

            When("an Inertia form post without the Precognition header sends the same values") {
                val errorsOnThePage = precognitionApp(
                    controllers = listOf(RulesByRequestController()),
                    keepsASession = true,
                ) {
                    post(path = ROUTE, headers = formPage, json = notIntegers)
                    get(path = "/form", headers = inertiaVisit).page.at("/props/errors")
                }

                Then("every rule runs and both errors come back to the form") {
                    errorsOnThePage shouldBe json(
                        """{"requiredInteger":"The required integer field must be an integer.",""" +
                            """"requiredIntegerWhenNotPrecognitive":""" +
                            """"The required integer when not precognitive field must be an integer."}""",
                    )
                }
            }
        }

        Given("a @Precognitive controller method that validates required and optional integers") {
            When("the client asks to validate only the two optional integers, which are not integers") {
                val steps = Steps()
                val answer = precognitionApp(controllers = listOf(IntegersController(steps))) {
                    post(
                        path = ROUTE,
                        headers = precognitiveValidating("optionalInteger1,optionalInteger2"),
                        json = """{"optionalInteger1":"foo","optionalInteger2":"foo"}""",
                    )
                }

                Then("it answers 422 with their errors only, not the missing required integer") {
                    answer.status shouldBe HttpStatus.UNPROCESSABLE_CONTENT
                    answer.header("Precognition-Success") shouldBe null
                    answer.errors() shouldBe json(
                        """{"optionalInteger1":["The optional integer1 field must be an integer."],""" +
                            """"optionalInteger2":["The optional integer2 field must be an integer."]}""",
                    )
                }

                Then("the handler never runs") {
                    steps.taken() shouldBe emptyList()
                }
            }

            When("the client asks to validate no field at all") {
                val answer = precognitionApp(controllers = listOf(IntegersController(Steps()))) {
                    post(
                        path = ROUTE,
                        headers = precognitiveValidating(""),
                        json = """{"optionalInteger1":"foo"}""",
                    )
                }

                Then("it answers 204 with Precognition-Success") {
                    answer.status shouldBe HttpStatus.NO_CONTENT
                    answer.header("Precognition-Success") shouldBe "true"
                }
            }

            When("the client asks to validate only a valid integer while another one is not an integer") {
                val steps = Steps()
                val answer = precognitionApp(controllers = listOf(IntegersController(steps))) {
                    post(
                        path = ROUTE,
                        headers = precognitiveValidating("optionalInteger1"),
                        json = """{"requiredInteger":"1","optionalInteger1":"1","optionalInteger2":"foo"}""",
                    )
                }

                Then("it answers 204 with Precognition and Precognition-Success") {
                    answer.status shouldBe HttpStatus.NO_CONTENT
                    answer.header("Precognition") shouldBe "true"
                    answer.header("Precognition-Success") shouldBe "true"
                }

                Then("the handler never runs") {
                    steps.taken() shouldBe emptyList()
                }
            }
        }

        Given("a controller that throws its own InertiaValidationException") {
            When("the client asks to validate a field whose name has spaces around it") {
                val answer = precognitionApp(controllers = listOf(ThrowsItsOwnErrorsController())) {
                    post(path = ROUTE, headers = precognitiveValidating(" input with spaces "))
                }

                Then("the spaces are part of the name, and that field's error comes back") {
                    answer.status shouldBe HttpStatus.UNPROCESSABLE_CONTENT
                    answer.errors() shouldBe
                        json("""{" input with spaces ":["The input with spaces field must be an integer."]}""")
                }
            }

            When("a precognitive request asks for every field") {
                val answer = precognitionApp(controllers = listOf(ThrowsItsOwnErrorsController())) {
                    post(path = ROUTE, headers = precognitive)
                }

                Then("the message is the first error, counting the others") {
                    json(answer.body).at("/message") shouldBe
                        json("\"The input with spaces field must be an integer. (and 2 more errors)\"")
                }
            }

            When("a precognitive request asks for the title, which has two errors") {
                val answer = precognitionApp(controllers = listOf(ThrowsItsOwnErrorsController())) {
                    post(path = ROUTE, headers = precognitiveValidating("title"))
                }

                Then("the message counts the one other error in the singular") {
                    json(answer.body).at("/message") shouldBe json("\"The title is too short. (and 1 more error)\"")
                }
            }
        }

        precognitionFilters.forEach { (where, precognitionFilter) ->
            Given("a controller that throws a not-found error before it validates, $where") {
                When("a precognitive request arrives") {
                    val answer = precognitionApp(
                        controllers = listOf(NotFoundController()),
                        precognitionFilter = precognitionFilter(),
                    ) {
                        get(path = ROUTE, headers = precognitive)
                    }

                    Then("it answers 404, marked precognitive but not successful") {
                        answer.status shouldBe HttpStatus.NOT_FOUND
                        answer.header("Precognition") shouldBe "true"
                        answer.varyTokens shouldContain "Precognition"
                        answer.header("Precognition-Success") shouldBe null
                    }
                }
            }
        }

        Given("a servlet filter ordered before the Precognition filter that denies every request with 403") {
            When("a precognitive request arrives") {
                val answer = precognitionApp(
                    controllers = listOf(PrecognitiveController(Steps())),
                    filtersBefore = listOf(deniesEveryRequest),
                ) {
                    post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                }

                Then("it answers 403 before the Precognition filter sees the request, so without its headers") {
                    answer.status shouldBe HttpStatus.FORBIDDEN
                    answer.header("Precognition") shouldBe null
                    answer.varyTokens shouldBe emptyList()
                }
            }
        }

        Given("a servlet filter ordered after the Precognition filter that denies every request with 403") {
            When("a precognitive request arrives") {
                val answer = precognitionApp(
                    controllers = listOf(PrecognitiveController(Steps())),
                    filtersAfter = listOf(deniesEveryRequest),
                ) {
                    post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                }

                Then("it answers 403, marked precognitive but not successful") {
                    answer.status shouldBe HttpStatus.FORBIDDEN
                    answer.header("Precognition") shouldBe "true"
                    answer.varyTokens shouldContain "Precognition"
                    answer.header("Precognition-Success") shouldBe null
                }
            }
        }

        Given("a @Precognitive controller method that validates nested lists and objects") {
            mapOf(
                "a nested list whose second name is blank, asking for nestedArray.*.name" to FieldsToValidate(
                    fields = "nestedArray.*.name",
                    json = """{"nestedArray":[{"name":"someString"},{"name":""}]}""",
                    errors = """{"nestedArray.1.name":["$NAME_IS_REQUIRED"]}""",
                ),
                "a profile with a blank username and a bad email, asking for profile.*" to FieldsToValidate(
                    fields = "profile.*",
                    json = """{"profile":{"username":" ","email":"invalid"}}""",
                    errors = """{"profile.username":["$USERNAME_IS_REQUIRED"],"profile.email":["$EMAIL_IS_INVALID"]}""",
                ),
                "a user, an email and a name that are all invalid, asking for user.*" to FieldsToValidate(
                    fields = "user.*",
                    json = """{"user":{"name":""},"email":"not-an-email","name":""}""",
                    errors = """{"user.name":["$NAME_IS_REQUIRED"]}""",
                ),
                "an invalid user, asking for users and users.*.*" to FieldsToValidate(
                    fields = "users,users.*.*",
                    json = """{"users":[{"name":"","email":"invalid"}]}""",
                    errors = """{"users.0.name":["$NAME_IS_REQUIRED"],"users.0.email":["$EMAIL_IS_INVALID"]}""",
                ),
                "two invalid users, asking for the email of the second one only" to FieldsToValidate(
                    fields = "users.1.email",
                    json = """{"users":[{"name":"","email":"invalid"},{"name":"","email":"also-invalid"}]}""",
                    errors = """{"users.1.email":["$EMAIL_IS_INVALID"]}""",
                ),
                "a list without the required name, asking for nested and nested.0.name" to FieldsToValidate(
                    fields = "nested,nested.0.name",
                    json = """{"nested":[{"namsse":"sdsd"}]}""",
                    errors = """{"nested.0.name":["$NAME_IS_REQUIRED"]}""",
                ),
            ).forEach { (sending, validating) ->
                When("a precognitive request sends $sending") {
                    val answer = precognitionApp(controllers = listOf(NestedController())) {
                        post(path = ROUTE, headers = precognitiveValidating(validating.fields), json = validating.json)
                    }

                    Then("it answers 422 with the errors of the matching fields only") {
                        answer.status shouldBe HttpStatus.UNPROCESSABLE_CONTENT
                        answer.header("Precognition-Success") shouldBe null
                        answer.errors() shouldBe json(validating.errors)
                    }
                }
            }

            When("a precognitive request sends an invalid user, asking for users.*, which matches no nested field") {
                val answer = precognitionApp(controllers = listOf(NestedController())) {
                    post(
                        path = ROUTE,
                        headers = precognitiveValidating("users.*"),
                        json = """{"users":[{"name":"","email":"invalid"}]}""",
                    )
                }

                Then("a wildcard does not cross a dot, so it answers 204 with Precognition-Success") {
                    answer.status shouldBe HttpStatus.NO_CONTENT
                    answer.header("Precognition-Success") shouldBe "true"
                }
            }

            When("a precognitive request leaves out a required nested name") {
                val answer = precognitionApp(controllers = listOf(NestedController())) {
                    post(
                        path = ROUTE,
                        headers = precognitiveValidating("nested,nested.0.name"),
                        json = """{"nested":[{"namsse":"sdsd"}]}""",
                    )
                }

                Then("the body has the first message as a summary and the errors by field, as JSON") {
                    answer.header(HttpHeaders.CONTENT_TYPE) shouldBe MediaType.APPLICATION_JSON_VALUE
                    json(answer.body) shouldBe json(
                        """{"message":"$NAME_IS_REQUIRED","errors":{"nested.0.name":["$NAME_IS_REQUIRED"]}}""",
                    )
                    answer.header("Precognition") shouldBe "true"
                }
            }
        }

        Given("a controller that sets its own Vary header, then validates") {
            When("a precognitive request arrives") {
                val answer = precognitionApp(controllers = listOf(SetsItsOwnVaryController())) {
                    get(path = ROUTE, headers = precognitive)
                }

                Then("Precognition is added to Vary instead of replacing it") {
                    answer.varyTokens.toSet() shouldBe setOf("Foo", "X-Inertia", "Precognition")
                    answer.header("Precognition-Success") shouldBe "true"
                }
            }
        }

        Given("a controller that refuses with 404 and a Vary header of its own before it validates") {
            When("a precognitive request arrives") {
                val answer = precognitionApp(controllers = listOf(RefusesWithItsOwnVaryController())) {
                    get(path = ROUTE, headers = precognitive)
                }

                Then("Precognition is added to Vary instead of replacing it") {
                    answer.status shouldBe HttpStatus.NOT_FOUND
                    answer.varyTokens.toSet() shouldBe setOf("Foo", "X-Inertia", "Precognition")
                }
            }
        }

        Given("a controller that answers ok with a Vary header of its own") {
            When("a request without the Precognition header arrives") {
                val answer = precognitionApp(controllers = listOf(AnswersOkWithItsOwnVaryController())) {
                    get(path = ROUTE)
                }

                Then("Precognition is added to Vary instead of replacing it") {
                    answer.body shouldBe "ok"
                    answer.varyTokens.toSet() shouldBe setOf("Foo", "X-Inertia", "Precognition")
                }
            }
        }

        Given("a controller that answers ok") {
            When("a request without the Precognition header arrives") {
                val answer = precognitionApp(controllers = listOf(AnswersOkController())) { get(path = ROUTE) }

                Then("the answer still varies on Precognition") {
                    answer.status shouldBe HttpStatus.OK
                    answer.body shouldBe "ok"
                    answer.varyTokens shouldContain "Precognition"
                    answer.header("Precognition-Success") shouldBe null
                }
            }
        }

        Given("a controller that streams its answer with a header of its own") {
            When("a request without the Precognition header arrives") {
                val answer = precognitionApp(controllers = listOf(StreamsWithAHeaderController())) { get(path = ROUTE) }

                Then("the streamed answer keeps its header and varies on Precognition") {
                    answer.status shouldBe HttpStatus.OK
                    answer.body shouldBe "foo"
                    answer.header("Expected") shouldBe "Header"
                    answer.varyTokens shouldContain "Precognition"
                    answer.header("Precognition-Success") shouldBe null
                }
            }
        }

        Given("a controller that refuses with 404 asynchronously, before it validates") {
            When("a precognitive request arrives") {
                val answer = precognitionApp(controllers = listOf(AnswersLaterController(ResponseEntity.notFound()))) {
                    get(path = ROUTE, headers = precognitive)
                }

                Then("the refusal of the asynchronous dispatch goes out, marked precognitive") {
                    answer.status shouldBe HttpStatus.NOT_FOUND
                    answer.header("Precognition") shouldBe "true"
                    answer.varyTokens shouldContain "Precognition"
                }
            }

            When("a request without the Precognition header arrives") {
                val answer = precognitionApp(controllers = listOf(AnswersLaterController(ResponseEntity.notFound()))) {
                    get(path = ROUTE)
                }

                Then("the refusal of the asynchronous dispatch varies on Precognition") {
                    answer.status shouldBe HttpStatus.NOT_FOUND
                    answer.varyTokens shouldContain "Precognition"
                }
            }
        }

        Given("a controller that answers 204 asynchronously, without validating") {
            When("a precognitive request arrives") {
                val answer = precognitionApp(
                    controllers = listOf(AnswersLaterController(ResponseEntity.noContent())),
                ) {
                    get(path = ROUTE, headers = precognitive)
                }

                Then("it is not @Precognitive, so its 204 goes out, marked precognitive but not successful") {
                    answer.status shouldBe HttpStatus.NO_CONTENT
                    answer.header("Precognition") shouldBe "true"
                    answer.header("Precognition-Success") shouldBe null
                }
            }
        }

        Given("a @Precognitive controller method that answers 204 asynchronously, in an app without the advisor") {
            When("a precognitive request arrives") {
                val answer =
                    precognitionApp(controllers = listOf(PrecognitiveAnswersLaterController()), advised = false) {
                        get(path = ROUTE, headers = precognitive)
                    }

                Then("the asynchronous answer is replaced by a 500 that tells the developer how to get it stopped") {
                    answer.status shouldBe HttpStatus.INTERNAL_SERVER_ERROR
                    answer.body shouldBe WENT_PAST_ITS_INPUT
                    answer.header("Precognition") shouldBe "true"
                }
            }
        }

        Given("a servlet filter after the Precognition filter that streams every answer itself") {
            When("a precognitive request arrives") {
                val answer = precognitionApp(
                    controllers = listOf(PrecognitiveController(Steps())),
                    filtersAfter = listOf(streamsEveryAnswer),
                ) {
                    post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                }

                Then("the streamed answer is marked precognitive") {
                    answer.status shouldBe HttpStatus.OK
                    answer.header("Expected") shouldBe "Header"
                    answer.header("Precognition") shouldBe "true"
                }
            }
        }

        Given("a controller that writes its answer as text without validating") {
            When("a precognitive request arrives") {
                val answer = precognitionApp(controllers = listOf(WritesOkAsTextController())) {
                    get(path = ROUTE, headers = precognitive)
                }

                Then("it is not @Precognitive, so its text goes out, marked precognitive") {
                    answer.status shouldBe HttpStatus.OK
                    answer.body shouldBe "ok"
                    answer.header("Precognition") shouldBe "true"
                }
            }

            When("a request without the Precognition header arrives") {
                val answer = precognitionApp(controllers = listOf(WritesOkAsTextController())) { get(path = ROUTE) }

                Then("the controller's text goes out, varying on Precognition") {
                    answer.body shouldBe "ok"
                    answer.varyTokens shouldContain "Precognition"
                }
            }
        }

        Given("a servlet filter after the Precognition filter that resets the answer and refuses with 403") {
            When("a request without the Precognition header arrives") {
                val answer = precognitionApp(
                    controllers = listOf(WritesOkAsTextController()),
                    filtersAfter = listOf(resetsTheAnswerAndRefuses),
                ) {
                    get(path = ROUTE)
                }

                Then("the refusal that replaces the controller's answer still varies on Precognition") {
                    answer.status shouldBe HttpStatus.FORBIDDEN
                    answer.varyTokens shouldContain "Precognition"
                }
            }
        }

        Given("a servlet filter after the Precognition filter that answers every request with 204 itself") {
            When("a precognitive request arrives") {
                val answer = precognitionApp(
                    controllers = listOf(PrecognitiveController(Steps())),
                    filtersAfter = listOf(answersNoContent),
                ) {
                    post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                }

                Then("its 204 is marked precognitive, but not successful") {
                    answer.status shouldBe HttpStatus.NO_CONTENT
                    answer.header("Precognition") shouldBe "true"
                    answer.header("Precognition-Success") shouldBe null
                }
            }
        }

        listOf(
            "first, at the highest precedence an app can give" to Ordered.HIGHEST_PRECEDENCE,
            "last, at the lowest precedence" to Ordered.LOWEST_PRECEDENCE,
        ).forEach { (place, order) ->
            Given("an app exception resolver ordered $place, turning every exception into a 500") {
                When("a precognitive post sends a valid note to a @Precognitive method") {
                    val answer = precognitionApp(
                        controllers = listOf(PrecognitiveController(Steps())),
                        resolvers = listOf(EveryExceptionIsA500(order)),
                    ) {
                        post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                    }

                    Then("Precognition's 204 goes out, not a 500") {
                        answer.status shouldBe HttpStatus.NO_CONTENT
                        answer.header("Precognition-Success") shouldBe "true"
                    }
                }
            }
        }

        precognitionFilters.forEach { (where, precognitionFilter) ->
            Given(
                "a @Precognitive controller that swallows every exception around Inertia.validate, unadvised, $where",
            ) {
                When("a precognitive post sends a valid note") {
                    val steps = Steps()
                    val answer = precognitionApp(
                        controllers = listOf(SwallowsEveryExceptionController(steps)),
                        precognitionFilter = precognitionFilter(),
                        advised = false,
                    ) {
                        post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                    }

                    Then("it fails with 500 instead of the 204, and tells the developer not to wrap Inertia.validate") {
                        answer.status shouldBe HttpStatus.INTERNAL_SERVER_ERROR
                        answer.body shouldBe WENT_PAST_ITS_INPUT
                        answer.header("Precognition-Success") shouldBe null
                    }
                }
            }
        }

        Given("a @Precognitive controller, unadvised, that swallows every exception and ends without an answer") {
            When("a precognitive post sends a valid note") {
                val answer = precognitionApp(
                    controllers = listOf(SwallowsEveryExceptionAndEndsWithoutAnAnswerController()),
                    advised = false,
                ) {
                    post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                }

                Then("it fails with 500 instead of the 204, and tells the developer not to wrap Inertia.validate") {
                    answer.status shouldBe HttpStatus.INTERNAL_SERVER_ERROR
                    answer.body shouldBe WENT_PAST_ITS_INPUT
                    answer.header("Precognition") shouldBe "true"
                    answer.header("Precognition-Success") shouldBe null
                }
            }
        }

        precognitionFilters.forEach { (where, precognitionFilter) ->
            Given("a @Precognitive controller, unadvised, that swallows the stop and answers itself, $where") {
                When("a precognitive post sends a valid note") {
                    val answer = precognitionApp(
                        controllers = listOf(SwallowsTheStopController()),
                        precognitionFilter = precognitionFilter(),
                        advised = false,
                    ) {
                        post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                    }

                    Then("its answer is replaced by a 500 that tells the developer not to wrap Inertia.validate") {
                        answer.status shouldBe HttpStatus.INTERNAL_SERVER_ERROR
                        answer.body shouldBe WENT_PAST_ITS_INPUT
                    }
                }
            }
        }

        Given("a @Precognitive controller, unadvised, that swallows the stop and streams its answer") {
            When("a precognitive post sends a valid note") {
                val answer =
                    precognitionApp(controllers = listOf(SwallowsTheStopAndStreamsController()), advised = false) {
                        post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                    }

                Then("the stream is replaced by a 500 that tells the developer not to wrap Inertia.validate") {
                    answer.status shouldBe HttpStatus.INTERNAL_SERVER_ERROR
                    answer.body shouldBe WENT_PAST_ITS_INPUT
                }
            }
        }

        Given(
            "a @Precognitive controller, unadvised, that swallows the errors of Inertia.validate and refuses itself",
        ) {
            When("a precognitive post sends a note with a blank title") {
                val answer =
                    precognitionApp(controllers = listOf(SwallowsTheErrorsAndRefusesController()), advised = false) {
                        post(path = ROUTE, headers = precognitive, json = BLANK_TITLE)
                    }

                Then("its refusal is replaced by a 500 as well, as the controller went past its input") {
                    answer.status shouldBe HttpStatus.INTERNAL_SERVER_ERROR
                    answer.body shouldBe WENT_PAST_ITS_INPUT
                }
            }
        }

        precognitionFilters.forEach { (where, precognitionFilter) ->
            Given("a controller that refuses with 404 before it validates, $where") {
                When("a precognitive request arrives") {
                    val answer = precognitionApp(
                        controllers = listOf(RefusesWithNotFoundController()),
                        precognitionFilter = precognitionFilter(),
                    ) {
                        post(path = ROUTE, headers = precognitive)
                    }

                    Then("the refusal goes out, marked precognitive, as when route binding fails in Laravel") {
                        answer.status shouldBe HttpStatus.NOT_FOUND
                        answer.header("Precognition") shouldBe "true"
                    }
                }
            }
        }

        Given("a field that fails, and a client that lists patterns made of stars") {
            When("a precognitive request asks for a hundred patterns of twelve stars and a #") {
                val stars = List(100) { "*".repeat(12) + "#" }.joinToString(",")
                val (answer, took) = precognitionApp(controllers = listOf(PostalCodeController())) {
                    post(path = ROUTE, headers = precognitiveValidating(stars), json = "{}")
                    measureTimedValue { post(path = ROUTE, headers = precognitiveValidating(stars), json = "{}") }
                }

                Then("the stars match no field, quickly: it answers 204 well under a second") {
                    answer.status shouldBe HttpStatus.NO_CONTENT
                    (took < 1.seconds) shouldBe true
                }
            }
        }

        precognitionFilters.forEach { (where, precognitionFilter) ->
            Given("a @Precognitive controller method that validates a note, $where") {
                When("a precognitive request sends a Precognition-Validate-Only header that lists 1001 fields") {
                    val validateOnly = List(1001) { "field$it" }.joinToString(",")
                    val answer = precognitionApp(
                        controllers = listOf(PrecognitiveController(Steps())),
                        precognitionFilter = precognitionFilter(),
                    ) {
                        post(path = ROUTE, headers = precognitiveValidating(validateOnly), json = BLANK_TITLE)
                    }

                    Then("it answers 400 Bad Request, marked precognitive") {
                        answer.status shouldBe HttpStatus.BAD_REQUEST
                        answer.header("Precognition") shouldBe "true"
                    }
                }

                When("a precognitive request sends text that is not JSON") {
                    val answer = precognitionApp(
                        controllers = listOf(PrecognitiveController(Steps())),
                        precognitionFilter = precognitionFilter(),
                    ) {
                        post(path = ROUTE, headers = precognitive, json = "{nope")
                    }

                    Then("it answers 400, marked precognitive and varying on Precognition") {
                        answer.status shouldBe HttpStatus.BAD_REQUEST
                        answer.header("Precognition") shouldBe "true"
                        answer.varyTokens shouldContain "Precognition"
                    }
                }
            }
        }

        Given("an app exception resolver for missing records, and the Precognition filter on the route's path only") {
            When("a precognitive request for a missing record arrives") {
                val answer = precognitionApp(
                    controllers = listOf(LoadsTheRecordFirstController()),
                    precognitionFilter = onTheRoutesPathOnly(PrecognitionFilter()),
                    resolvers = listOf(AnswersMissingRecordsWith404()),
                ) {
                    post(path = ROUTE, headers = precognitive + ("X-Missing" to "1"), json = VALID_NOTE)
                }

                Then("the app's resolver answers 404, still marked precognitive and varying on Precognition") {
                    answer.status shouldBe HttpStatus.NOT_FOUND
                    answer.header("Precognition") shouldBe "true"
                    answer.varyTokens shouldContain "Precognition"
                }
            }
        }

        precognitionFilters.forEach { (where, precognitionFilter) ->
            listOf(
                Authentication(
                    answers = "redirects to a login page",
                    filter = redirectsToTheLoginPage,
                    status = HttpStatus.FOUND,
                    header = HttpHeaders.LOCATION to "/login",
                ),
                Authentication(
                    answers = "answers 401 with a challenge",
                    filter = answersWithAChallenge,
                    status = HttpStatus.UNAUTHORIZED,
                    header = HttpHeaders.WWW_AUTHENTICATE to "Basic realm=\"inertia\"",
                ),
            ).forEach { authentication ->
                Given("an authentication filter after the Precognition filter that ${authentication.answers}, $where") {
                    When("a precognitive request without credentials arrives") {
                        val answer = precognitionApp(
                            controllers = listOf(PrecognitiveController(Steps())),
                            precognitionFilter = precognitionFilter(),
                            filtersAfter = listOf(authentication.filter),
                        ) {
                            post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                        }

                        Then("authentication answers as for any request, marked precognitive and varying on it") {
                            answer.status shouldBe authentication.status
                            answer.header(authentication.header.first) shouldBe authentication.header.second
                            answer.header("Precognition") shouldBe "true"
                            answer.varyTokens shouldContain "Precognition"
                            answer.body shouldNotContain WENT_PAST_ITS_INPUT
                        }
                    }
                }
            }
        }

        Given("an app interceptor that redirects to a login page before a @Precognitive controller method runs") {
            When("a precognitive request without credentials arrives") {
                val answer = precognitionApp(
                    controllers = listOf(PrecognitiveController(Steps())),
                    interceptors = listOf(RedirectsToTheLoginPage()),
                ) {
                    post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                }

                Then("the redirect goes out, marked precognitive and varying on it, as the controller never ran") {
                    answer.status shouldBe HttpStatus.FOUND
                    answer.header(HttpHeaders.LOCATION) shouldBe "/login"
                    answer.header("Precognition") shouldBe "true"
                    answer.varyTokens shouldContain "Precognition"
                    answer.body shouldNotContain WENT_PAST_ITS_INPUT
                }
            }
        }

        Given("the Precognition filter on one path only") {
            val onePathOnly = { OnlyOnPath(path = "/precognitive", filter = PrecognitionFilter()) }

            When("a precognitive request arrives at that path") {
                val steps = Steps()
                val answer = precognitionApp(
                    controllers = listOf(TwoPathsController(steps)),
                    precognitionFilter = onePathOnly(),
                ) {
                    post(path = "/precognitive", headers = precognitive, json = VALID_NOTE)
                }

                Then("it answers 204 and its handler never runs") {
                    answer.status shouldBe HttpStatus.NO_CONTENT
                    answer.header("Precognition") shouldBe "true"
                    steps.taken() shouldBe emptyList()
                }
            }

            When("a request with Precognition: true arrives at another path") {
                val steps = Steps()
                val answer = precognitionApp(
                    controllers = listOf(TwoPathsController(steps)),
                    precognitionFilter = onePathOnly(),
                ) {
                    post(path = ROUTE, headers = precognitive, json = VALID_NOTE)
                }

                Then("that handler runs as for any request, without Precognition headers") {
                    answer.body shouldBe "the handler ran"
                    steps.taken() shouldBe listOf("handler")
                    answer.header("Precognition") shouldBe null
                    answer.varyTokens shouldNotContain "Precognition"
                }
            }
        }
    })

private const val ROUTE = "/test-route"

private const val VALID_NOTE = """{"title":"A title"}"""

private const val BLANK_TITLE = """{"title":""}"""

private const val DIGITS = """\d+"""

private const val EMAIL = """\S+@\S+\.\S+"""

private const val NAME_IS_REQUIRED = "The name field is required."

private const val USERNAME_IS_REQUIRED = "The username field is required."

private const val EMAIL_IS_INVALID = "The email field format is invalid."

private const val WENT_PAST_ITS_INPUT =
    "A Precognition request reached the body of a @Precognitive handler: PrecognitionAdvisor did not stop it " +
        "before the body. Register PrecognitionAdvisor with an auto-proxy creator, let Spring create the controller, " +
        "keep its class and request-mapping methods open (Kotlin: plugin.spring), and do not catch the stop that " +
        "ends a Precognition request (runCatching, catch (e: Exception))"

private val precognitive = mapOf("Precognition" to "true")

private fun precognitiveValidating(fields: String): Map<String, String> =
    precognitive + ("Precognition-Validate-Only" to fields)

private val formPage = mapOf(HttpHeaders.REFERER to "http://localhost/form") + inertiaVisit

private val validator = LocalValidatorFactoryBean().apply { afterPropertiesSet() }

private fun <T> precognitionApp(
    controllers: List<Any> = emptyList(),
    routes: RouterFunction<ServerResponse>? = null,
    precognitionFilter: Filter? = PrecognitionFilter(),
    filtersBefore: List<Filter> = emptyList(),
    filtersAfter: List<Filter> = emptyList(),
    resolvers: List<HandlerExceptionResolver> = emptyList(),
    interceptors: List<HandlerInterceptor> = emptyList(),
    keepsASession: Boolean = false,
    advised: Boolean = true,
    visit: Visitor.() -> T,
): T = inertiaApp(
    config = InertiaConfig(rootView = bodyOnlyRootView, validator = validator),
    routes = routes,
    controllers = controllers,
    resolvers = resolvers + PrecognitionExceptionResolver() + InertiaValidationExceptionResolver(),
    filtersBefore = filtersBefore + listOfNotNull(precognitionFilter),
    filtersAfter = filtersAfter,
    keepsASession = keepsASession,
    beans = { registerPrecognition(interceptors = interceptors, advised = advised) },
    visit = visit,
)

private fun GenericWebApplicationContext.registerPrecognition(
    interceptors: List<HandlerInterceptor>,
    advised: Boolean,
) {
    val proxiesEveryAdvisedBeanByClass = Supplier {
        InfrastructureAdvisorAutoProxyCreator().apply { isProxyTargetClass = true }
    }
    registerBean(InfrastructureAdvisorAutoProxyCreator::class.java, proxiesEveryAdvisedBeanByClass)
    if (advised) AnnotatedBeanDefinitionReader(this).registerBean(PrecognitionAdvisor::class.java)
    registerBean(PrecognitionInterceptorConfigurer::class.java, Supplier { PrecognitionInterceptorConfigurer() })
    registerBean(InterceptorsOfTheApp::class.java, Supplier { InterceptorsOfTheApp(interceptors) })
    registerBean(
        PrecognitiveControllersCheck::class.java,
        Supplier { PrecognitiveControllersCheck(getBeanProvider(RequestMappingHandlerMapping::class.java)) },
    )
}

private val routeThatSwallowsTheStop: RouterFunction<ServerResponse> = router {
    POST(ROUTE) { request ->
        runCatching { Inertia.validate(request.body(NoteForm::class.java)) }
        ServerResponse.ok().body("the route went on")
    }
}

private fun routeWithRulesByRequest(steps: Steps): RouterFunction<ServerResponse> = router {
    POST(ROUTE) { request ->
        val requestIsPrecognitive = request.isPrecognitive
        steps.take("precognitive: $requestIsPrecognitive")
        val rules = if (requestIsPrecognitive) rulesWhileTyping else rulesOnSubmit
        Inertia.validate(target = request.body(IntegersForm::class.java), groups = rules)
        steps.take("route")
        ServerResponse.ok().body("the route ran")
    }
}

private val rulesWhileTyping = arrayOf<Class<*>>(Default::class.java)

private val rulesOnSubmit = arrayOf(Default::class.java, WhenSubmitted::class.java)

private val precognitionFilters: List<Pair<String, () -> Filter>> = listOf(
    "with the Precognition filter on every path" to { PrecognitionFilter() },
    "with the Precognition filter on the route's path only" to { onTheRoutesPathOnly(PrecognitionFilter()) },
)

private fun onTheRoutesPathOnly(filter: Filter): Filter = OnlyOnPath(path = ROUTE, filter = filter)

private fun ReceivedResponse.errors(): JsonNode = json(body).at("/errors")

private class OnlyOnPath(private val path: String, private val filter: Filter) : Filter {
    override fun doFilter(request: ServletRequest, response: ServletResponse, chain: FilterChain) {
        val requestIsForThePath = (request as HttpServletRequest).requestURI == path
        if (requestIsForThePath) filter.doFilter(request, response, chain) else chain.doFilter(request, response)
    }
}

private class InterceptorsOfTheApp(private val appInterceptors: List<HandlerInterceptor>) : WebMvcConfigurer {
    override fun addInterceptors(registry: InterceptorRegistry) {
        appInterceptors.forEach { registry.addInterceptor(it) }
    }
}

private class RedirectsToTheLoginPage : HandlerInterceptor {
    override fun preHandle(request: HttpServletRequest, response: HttpServletResponse, handler: Any): Boolean {
        response.sendRedirect("/login")
        return false
    }
}

class Steps {
    private val taken = mutableListOf<String>()

    fun take(step: String) {
        taken += step
    }

    fun taken(): List<String> = taken.toList()
}

private class FieldsToValidate(val fields: String, val json: String, val errors: String)

private class Authentication(
    val answers: String,
    val filter: Filter,
    val status: HttpStatus,
    val header: Pair<String, String>,
)

private class Teapot : RuntimeException("I'm a teapot")

private val teapotStatus = HttpStatusCode.valueOf(418)

private class RecordMissing : RuntimeException("The record does not exist")

private class AnswersTeapotsWith418 : HandlerExceptionResolver {
    override fun resolveException(
        request: HttpServletRequest,
        response: HttpServletResponse,
        handler: Any?,
        ex: Exception,
    ): ModelAndView? {
        if (ex !is Teapot) return null

        response.status = teapotStatus.value()
        return ModelAndView()
    }
}

private class AnswersMissingRecordsWith404 : HandlerExceptionResolver {
    override fun resolveException(
        request: HttpServletRequest,
        response: HttpServletResponse,
        handler: Any?,
        ex: Exception,
    ): ModelAndView? {
        if (ex !is RecordMissing) return null

        response.status = HttpStatus.NOT_FOUND.value()
        return ModelAndView()
    }
}

private class EveryExceptionIsA500(private val order: Int) :
    HandlerExceptionResolver,
    Ordered {
    override fun resolveException(
        request: HttpServletRequest,
        response: HttpServletResponse,
        handler: Any?,
        ex: Exception,
    ): ModelAndView {
        response.status = HttpStatus.INTERNAL_SERVER_ERROR.value()
        return ModelAndView()
    }

    override fun getOrder(): Int = order
}

private val deniesEveryRequest = Filter { _, response, _ ->
    (response as HttpServletResponse).sendError(HttpStatus.FORBIDDEN.value())
}

private val streamsEveryAnswer = Filter { _, response, _ ->
    (response as HttpServletResponse).setHeader("Expected", "Header")
    response.outputStream.flush()
}

private val answersNoContent = Filter { _, response, _ ->
    (response as HttpServletResponse).status = HttpStatus.NO_CONTENT.value()
}

private val resetsTheAnswerAndRefuses = Filter { request, response, chain ->
    chain.doFilter(request, response)
    (response as HttpServletResponse).reset()
    response.sendError(HttpStatus.FORBIDDEN.value())
}

private val redirectsToTheLoginPage = Filter { _, response, _ ->
    (response as HttpServletResponse).sendRedirect("/login")
}

private val answersWithAChallenge = Filter { _, response, _ ->
    (response as HttpServletResponse).setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"inertia\"")
    response.sendError(HttpStatus.UNAUTHORIZED.value())
}

interface WhenSubmitted

data class IntegersForm(
    @field:NotNull(message = "The required integer field is required.")
    @field:Pattern(regexp = DIGITS, message = "The required integer field must be an integer.")
    val requiredInteger: String? = null,
    @field:NotNull(groups = [WhenSubmitted::class], message = "The required integer when not precognitive is required.")
    @field:Pattern(
        regexp = DIGITS,
        groups = [WhenSubmitted::class],
        message = "The required integer when not precognitive field must be an integer.",
    )
    val requiredIntegerWhenNotPrecognitive: String? = null,
    @field:Pattern(regexp = DIGITS, message = "The optional integer1 field must be an integer.")
    val optionalInteger1: String? = null,
    @field:Pattern(regexp = DIGITS, message = "The optional integer2 field must be an integer.")
    val optionalInteger2: String? = null,
)

data class Named(@field:NotBlank(message = NAME_IS_REQUIRED) val name: String? = null)

data class Profile(
    @field:NotBlank(message = USERNAME_IS_REQUIRED) val username: String? = null,
    @field:Pattern(regexp = EMAIL, message = EMAIL_IS_INVALID) val email: String? = null,
)

data class Member(
    @field:NotBlank(message = NAME_IS_REQUIRED) val name: String? = null,
    @field:Pattern(regexp = EMAIL, message = EMAIL_IS_INVALID) val email: String? = null,
)

data class NestedForm(
    @field:Valid val nestedArray: List<Named>? = null,
    @field:Valid val profile: Profile? = null,
    @field:Valid val user: Named? = null,
    @field:Pattern(regexp = EMAIL, message = EMAIL_IS_INVALID) val email: String? = null,
    @field:NotBlank(message = NAME_IS_REQUIRED) val name: String? = null,
    @field:Valid val users: List<Member>? = null,
    @field:Valid @field:Size(min = 1) val nested: List<Named>? = null,
)

data class PostalCodeForm(@field:NotNull val billingAddressPostalCode: String? = null)

@Controller
open class PrecognitiveController(private val steps: Steps) {
    @Precognitive
    @PostMapping(ROUTE)
    open fun create(@Valid @RequestBody form: NoteForm): ResponseEntity<String> {
        steps.take("handler")
        return ResponseEntity.ok("the handler ran for ${form.title}")
    }
}

@Controller
@Precognitive
open class PrecognitiveClassController(private val steps: Steps) {
    @ModelAttribute
    open fun loadWhatEveryPageNeeds() {
        steps.take("model attribute")
    }

    @PostMapping(ROUTE)
    open fun create(@Valid @RequestBody form: NoteForm): ResponseEntity<String> {
        steps.take("handler")
        return ResponseEntity.ok("the handler ran for ${form.title}")
    }
}

@Controller
open class IntegersController(private val steps: Steps) {
    @Precognitive
    @PostMapping(ROUTE)
    open fun create(@Valid @RequestBody form: IntegersForm): ResponseEntity<String> {
        steps.take("handler")
        return ResponseEntity.ok("the handler ran for $form")
    }
}

@Controller
open class NestedController {
    @Precognitive
    @PostMapping(ROUTE)
    open fun create(@Valid @RequestBody form: NestedForm): ResponseEntity<Void> =
        error("This code should not be reached: $form")
}

@Controller
open class PostalCodeController {
    @Precognitive
    @PostMapping(ROUTE)
    open fun create(@Valid @RequestBody form: PostalCodeForm): ResponseEntity<Void> =
        error("This code should not be reached: $form")
}

@Controller
open class TwoPathsController(private val steps: Steps) {
    @Precognitive
    @PostMapping("/precognitive")
    open fun precognitive(@Valid @RequestBody form: NoteForm): ResponseEntity<String> {
        steps.take("precognitive handler")
        return ResponseEntity.ok("the precognitive handler ran for ${form.title}")
    }

    @Precognitive
    @PostMapping(ROUTE)
    open fun other(@Valid @RequestBody form: NoteForm): ResponseEntity<String> {
        steps.take("handler")
        return ResponseEntity.ok("the handler ran")
    }
}

@Controller
@Validated
open class ValidatedPrecognitiveController {
    @Precognitive
    @GetMapping(ROUTE)
    open fun show(@RequestParam @Max(100) perPage: Int): ResponseEntity<String> = ResponseEntity.ok("page of $perPage")
}

@Controller
private class ValidatesInsideController(private val steps: Steps) {
    @PostMapping(ROUTE)
    fun create(@RequestBody form: NoteForm): ResponseEntity<String> {
        steps.take("resolved")
        Inertia.validate(form)
        steps.take("handler")
        return ResponseEntity.ok("the handler ran")
    }
}

@Controller
private class ValidatesWithoutStoppingController {
    @PostMapping(ROUTE)
    fun create(@Valid @RequestBody form: NoteForm): ResponseEntity<String> =
        ResponseEntity.ok("the handler ran for ${form.title}")
}

@Controller
private class NotesWhetherPrecognitiveController(private val steps: Steps) {
    @GetMapping(ROUTE)
    fun show(request: HttpServletRequest): ResponseEntity<String> {
        steps.take("precognitive: ${request.isPrecognitive}")
        Inertia.validate(NoteForm(title = "A title"))
        return ResponseEntity.ok("the handler ran")
    }
}

@Controller
private class ThrowsATeapotController {
    @PostMapping(ROUTE)
    fun teapot(): ResponseEntity<String> = throw Teapot()
}

@Controller
private class AnswersWithoutValidatingController {
    @GetMapping(ROUTE)
    fun show(): ResponseEntity<String> =
        ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body("""{"expected":"response"}""")
}

@Controller
private class RulesByRequestController {
    @GetMapping("/form")
    fun form(): ResponseEntity<ByteArray> = Inertia.render(component = "Form")

    @PostMapping(ROUTE)
    fun create(@RequestBody form: IntegersForm, request: HttpServletRequest): ResponseEntity<Void> {
        val requestIsPrecognitive = request.isPrecognitive
        val rules = if (requestIsPrecognitive) rulesWhileTyping else rulesOnSubmit
        Inertia.validate(target = form, groups = rules)
        return Inertia.back()
    }
}

@Controller
private class ThrowsItsOwnErrorsController {
    @PostMapping(ROUTE)
    fun create(): ResponseEntity<Void> = throw InertiaValidationException(
        linkedMapOf(
            " input with spaces " to listOf("The input with spaces field must be an integer."),
            "title" to listOf("The title is too short.", "The title is taken."),
        ),
    )
}

@Controller
private class NotFoundController {
    @GetMapping(ROUTE)
    fun show(): ResponseEntity<Void> = throw ResponseStatusException(HttpStatus.NOT_FOUND)
}

@Controller
private class SetsItsOwnVaryController {
    @GetMapping(ROUTE)
    fun show(response: HttpServletResponse): ResponseEntity<String> {
        response.addHeader(HttpHeaders.VARY, "Foo")
        Inertia.validate(NoteForm(title = "A title"))
        return ResponseEntity.ok("expected")
    }
}

@Controller
private class RefusesWithItsOwnVaryController {
    @GetMapping(ROUTE)
    fun show(): ResponseEntity<Void> = ResponseEntity.notFound().varyBy("Foo").build()
}

@Controller
private class AnswersOkWithItsOwnVaryController {
    @GetMapping(ROUTE)
    fun show(): ResponseEntity<String> = ResponseEntity.ok().varyBy("Foo").body("ok")
}

@Controller
private class AnswersOkController {
    @GetMapping(ROUTE)
    fun show(): ResponseEntity<String> = ResponseEntity.ok("ok")
}

@Controller
private class StreamsWithAHeaderController {
    @GetMapping(ROUTE)
    fun show(): ResponseEntity<StreamingResponseBody> =
        ResponseEntity.ok().header("Expected", "Header").body(StreamingResponseBody { it.write("foo".toByteArray()) })
}

@Controller
private class AnswersLaterController(private val answer: ResponseEntity.HeadersBuilder<*>) {
    @GetMapping(ROUTE)
    fun show(): CompletableFuture<ResponseEntity<Void>> =
        CompletableFuture<ResponseEntity<Void>>().completeOnTimeout(answer.build(), 50, TimeUnit.MILLISECONDS)
}

@Controller
private class PrecognitiveAnswersLaterController {
    @Precognitive
    @GetMapping(ROUTE)
    fun show(): CompletableFuture<ResponseEntity<Void>> = CompletableFuture<ResponseEntity<Void>>().completeOnTimeout(
        ResponseEntity.noContent().build(),
        50,
        TimeUnit.MILLISECONDS,
    )
}

@Controller
private class WritesOkAsTextController {
    @GetMapping(ROUTE)
    fun show(response: HttpServletResponse) {
        response.writer.write("ok")
    }
}

@Controller
private class SwallowsEveryExceptionController(private val steps: Steps) {
    @Precognitive
    @PostMapping(ROUTE)
    fun create(@RequestBody form: NoteForm): ResponseEntity<Void> {
        runCatching { Inertia.validate(form) }
        steps.take("handler")
        return ResponseEntity.ok().build()
    }
}

@Controller
private class SwallowsEveryExceptionAndEndsWithoutAnAnswerController {
    @Precognitive
    @PostMapping(ROUTE)
    @ResponseStatus(HttpStatus.OK)
    fun create(@RequestBody form: NoteForm) {
        runCatching { Inertia.validate(form) }
    }
}

@Controller
private class SwallowsTheStopController {
    @Precognitive
    @PostMapping(ROUTE)
    fun create(@RequestBody form: NoteForm): ResponseEntity<String> = try {
        Inertia.validate(form)
        ResponseEntity.noContent().build()
    } catch (swallowed: Exception) {
        ResponseEntity.ok("saved after ${swallowed::class.simpleName}")
    }
}

@Controller
private class SwallowsTheStopAndStreamsController {
    @Precognitive
    @PostMapping(ROUTE)
    fun create(@RequestBody form: NoteForm): ResponseEntity<StreamingResponseBody> {
        runCatching { Inertia.validate(form) }
        return ResponseEntity.ok().body(StreamingResponseBody { it.write("streamed".toByteArray()) })
    }
}

@Controller
private class SwallowsTheErrorsAndRefusesController {
    @Precognitive
    @PostMapping(ROUTE)
    fun create(@RequestBody form: NoteForm): ResponseEntity<String> = try {
        Inertia.validate(form)
        ResponseEntity.noContent().build()
    } catch (swallowed: InertiaValidationException) {
        ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT).body("refused with ${swallowed.errors}")
    }
}

@Controller
private class RefusesWithNotFoundController {
    @PostMapping(ROUTE)
    fun create(): ResponseEntity<Void> = ResponseEntity.notFound().build()
}

@Controller
private class LoadsTheRecordFirstController {
    @PostMapping(ROUTE)
    fun update(
        @RequestHeader(name = "X-Missing", required = false) missing: String?,
        @RequestBody form: NoteForm,
    ): ResponseEntity<Void> {
        val recordIsMissing = missing != null
        if (recordIsMissing) throw RecordMissing()
        Inertia.validate(form)
        return ResponseEntity.noContent().build()
    }
}
