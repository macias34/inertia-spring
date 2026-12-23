package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.servlet.function.router
import tools.jackson.databind.node.ObjectNode
import tools.jackson.databind.node.StringNode

class ErrorsAcrossRedirectsTest :
    BehaviorSpec({
        val signUpErrors = mapOf(
            "email" to listOf("The email field must be a valid email address."),
            "password" to listOf("The password field must be at least 8 characters."),
        )

        val signUp = router {
            GET("/sign-up") { request -> request.inertia(component = "SignUp") }
            POST("/sign-up") { request -> request.redirectBackWithErrors(signUpErrors) }
            POST("/login") { request ->
                request.redirectBackWithErrors(errors = mapOf("email" to listOf("Unknown.")), bag = "login")
            }
            POST("/back") { request -> request.redirectBack() }
        }

        fun <T> visitSignUp(keepsASession: Boolean = true, visit: Visitor.() -> T): T = inertiaApp(
            config = InertiaConfig(rootView = bodyOnlyRootView, allErrors = true),
            routes = signUp,
            keepsASession = keepsASession,
            visit = visit,
        )

        Given("a visitor who came to the sign-up form from its page") {
            When("they post it with an invalid email and a short password") {
                val (posted, nextPage, pageAfter) = visitSignUp {
                    Triple(
                        first = post(
                            path = "/sign-up",
                            headers = mapOf(HttpHeaders.REFERER to "http://localhost/sign-up"),
                            json = """{"email":"taylor@"}""",
                        ),
                        second = get(path = "/sign-up"),
                        third = get(path = "/sign-up"),
                    )
                }

                Then("they are sent back to the page they came from with See Other") {
                    posted.status shouldBe HttpStatus.SEE_OTHER
                    posted.header(HttpHeaders.LOCATION) shouldBe "http://localhost/sign-up"
                }

                Then("the next page sees the errors in the default bag, in the order they were given") {
                    nextPage.pageInHtml.at("/props/errors").toString() shouldBe
                        """{"email":["The email field must be a valid email address."],""" +
                        """"password":["The password field must be at least 8 characters."]}"""
                }

                Then("the page after that no longer sees them") {
                    pageAfter.pageInHtml.at("/props/errors").toString() shouldBe "{}"
                }
            }
        }

        Given("a controller that redirects back with errors") {
            When("a visitor posts the sign-up form from its page with an invalid email and a short password") {
                val (posted, nextPage, pageAfter) = inertiaApp(
                    config = InertiaConfig(rootView = bodyOnlyRootView, allErrors = true),
                    controllers = listOf(SignUpController(signUpErrors)),
                    keepsASession = true,
                ) {
                    Triple(
                        first = post(
                            path = "/sign-up",
                            headers = mapOf(HttpHeaders.REFERER to "http://localhost/sign-up"),
                            json = """{"email":"taylor@"}""",
                        ),
                        second = get(path = "/sign-up"),
                        third = get(path = "/sign-up"),
                    )
                }

                Then("they are sent back to the page they came from with See Other") {
                    posted.status shouldBe HttpStatus.SEE_OTHER
                    posted.header(HttpHeaders.LOCATION) shouldBe "http://localhost/sign-up"
                }

                Then("the next page sees the errors in the default bag, in the order they were given") {
                    nextPage.pageInHtml.at("/props/errors").toString() shouldBe
                        """{"email":["The email field must be a valid email address."],""" +
                        """"password":["The password field must be at least 8 characters."]}"""
                }

                Then("the page after that no longer sees them") {
                    pageAfter.pageInHtml.at("/props/errors").toString() shouldBe "{}"
                }
            }
        }

        Given("a visitor who loaded the sign-up form and whose browser sends no Referer") {
            When("they post it") {
                val location = visitSignUp {
                    get(path = "/sign-up")
                    post(path = "/sign-up").header(HttpHeaders.LOCATION)
                }

                Then("they are sent back to the last page they loaded") {
                    location shouldBe "http://localhost/sign-up"
                }
            }
        }

        Given("a visitor who loaded the sign-up form and whose browser sends a Referer from somewhere else") {
            listOf(
                "another site" to "http://evil.example/sign-up",
                "another port" to "http://localhost:8080/sign-up",
                "another scheme" to "https://localhost/sign-up",
                "another site behind this host as user info" to "http://localhost@evil.example/sign-up",
                "another site whose name starts with this host" to "http://localhost.evil.example/sign-up",
            ).forEach { (elsewhere, referer) ->
                When("they post it with a Referer from $elsewhere") {
                    val location = visitSignUp {
                        get(path = "/sign-up")
                        post(path = "/sign-up", headers = mapOf(HttpHeaders.REFERER to referer))
                            .header(HttpHeaders.LOCATION)
                    }

                    Then("they are sent back to the last page they loaded on this site") {
                        location shouldBe "http://localhost/sign-up"
                    }
                }
            }
        }

        Given("a visitor who loaded no page before and whose browser sends no Referer") {
            When("they post a form") {
                val location = visitSignUp { post(path = "/sign-up").header(HttpHeaders.LOCATION) }

                Then("they are sent to the start page") {
                    location shouldBe "/"
                }
            }
        }

        Given("a page with a sign-up form and a login form that posts its errors to its own bag") {
            When("the login form fails") {
                val bags = visitSignUp {
                    post(path = "/login", headers = mapOf(HttpHeaders.REFERER to "http://localhost/sign-up"))
                    get(path = "/sign-up").pageInHtml.at("/props/errors").toString()
                }

                Then("only the login form's bag has errors") {
                    bags shouldBe """{"login":{"email":["Unknown."]}}"""
                }
            }
        }

        Given("a browser without a session") {
            When("a form redirects back without a Referer") {
                val back = visitSignUp(keepsASession = false) { post(path = "/back") }

                Then("the visitor is sent to the start page") {
                    back.header(HttpHeaders.LOCATION) shouldBe "/"
                }

                Then("no session is started") {
                    back.sessionWasStarted shouldBe false
                }
            }

            When("a form redirects back with a Referer from another site") {
                val location = visitSignUp(keepsASession = false) {
                    post(path = "/back", headers = mapOf(HttpHeaders.REFERER to "http://evil.example/notes"))
                        .header(HttpHeaders.LOCATION)
                }

                Then("the visitor is sent to the start page") {
                    location shouldBe "/"
                }
            }

            When("a form redirects back with a Referer from this site") {
                val location = visitSignUp(keepsASession = false) {
                    post(path = "/back", headers = mapOf(HttpHeaders.REFERER to "http://localhost/notes"))
                        .header(HttpHeaders.LOCATION)
                }

                Then("the visitor is sent to the page they came from") {
                    location shouldBe "http://localhost/notes"
                }
            }
        }

        Given("a visitor whose browser writes the name of this site in capitals in the Referer") {
            When("they post the sign-up form") {
                val location = visitSignUp {
                    post(path = "/sign-up", headers = mapOf(HttpHeaders.REFERER to "http://LOCALHOST/sign-up"))
                        .header(HttpHeaders.LOCATION)
                }

                Then("they are sent back to the page they came from") {
                    location shouldBe "http://LOCALHOST/sign-up"
                }
            }
        }

        Given("a form that posts its errors to a bag without a name") {
            When("it fails") {
                val bags = inertiaApp(
                    config = InertiaConfig(rootView = bodyOnlyRootView, allErrors = true),
                    routes = router {
                        GET("/sign-up") { request -> request.inertia(component = "SignUp") }
                        POST("/sign-up") { request ->
                            request.redirectBackWithErrors(errors = mapOf("email" to listOf("Unknown.")), bag = "")
                        }
                    },
                    keepsASession = true,
                ) {
                    post(path = "/sign-up", headers = mapOf(HttpHeaders.REFERER to "http://localhost/sign-up"))
                    get(path = "/sign-up").pageInHtml.at("/props/errors").toString()
                }

                Then("the next page sees them in the default bag") {
                    bags shouldBe """{"email":["Unknown."]}"""
                }
            }
        }

        Given("a route that refuses the login form and the sign-up form at once") {
            When("it is posted") {
                val bags = inertiaApp(
                    config = InertiaConfig(rootView = bodyOnlyRootView, allErrors = true),
                    routes = router {
                        GET("/sign-up") { request -> request.inertia(component = "SignUp") }
                        POST("/sign-up") { request ->
                            request.redirectBackWithErrors(errors = mapOf("email" to listOf("Unknown.")), bag = "login")
                            request.redirectBackWithErrors(errors = mapOf("email" to listOf("Taken.")), bag = "signUp")
                        }
                    },
                    keepsASession = true,
                ) {
                    post(path = "/sign-up", headers = mapOf(HttpHeaders.REFERER to "http://localhost/sign-up"))
                    get(path = "/sign-up").pageInHtml.at("/props/errors").toString()
                }

                Then("the next page sees the errors of both bags") {
                    bags shouldBe """{"login":{"email":["Unknown."]},"signUp":{"email":["Taken."]}}"""
                }
            }
        }

        Given("a visitor without a session who loads the sign-up form") {
            When("the page answers") {
                val page = visitSignUp(keepsASession = false) { get(path = "/sign-up") }

                Then("no session is started") {
                    page.sessionWasStarted shouldBe false
                }
            }
        }

        val editUserPage = router {
            "/users" { request ->
                request.inertia(component = "User/Edit") {
                    put(key = "user", value = User(name = "Jonathan"))
                }
            }
        }

        Given("a session without validation errors") {
            When("Inertia visits a page") {
                val page = inertiaApp(routes = editUserPage, keepsASession = true) {
                    get(path = "/users", headers = inertiaVisit)
                }.page

                Then("its errors are an empty object") {
                    page.at("/props/errors") shouldBe json("{}")
                }
            }
        }

        Given("a session whose previous request flashed errors for the name and, twice, the email") {
            val nameAndTwiceTheEmail = mapOf(
                "name" to listOf("The name field is required."),
                "email" to listOf("Not a valid email address.", "Another email error."),
            )

            When("Inertia visits a page") {
                val page = editUserPageAfterARefusal(errors = nameAndTwiceTheEmail)

                Then("the errors hold the first message of each field") {
                    page.at("/props/errors") shouldBe json(
                        """{"name":"The name field is required.","email":"Not a valid email address."}""",
                    )
                }
            }

            When("Inertia visits a page of an app that sends all errors") {
                val page = editUserPageAfterARefusal(
                    errors = nameAndTwiceTheEmail,
                    config = InertiaConfig(rootView = bodyOnlyRootView, allErrors = true),
                )

                Then("the errors hold every message of each field") {
                    page.at("/props/errors") shouldBe json(
                        """{"name":["The name field is required."],""" +
                            """"email":["Not a valid email address.","Another email error."]}""",
                    )
                }
            }

            When("Inertia reloads only the user") {
                val page = editUserPageAfterARefusal(
                    errors = nameAndTwiceTheEmail,
                    headers = partialReload(component = "User/Edit", only = "user"),
                )

                Then("the errors are sent anyway, because they are always sent") {
                    page.at("/props/errors/name") shouldBe StringNode.valueOf("The name field is required.")
                }
            }

            When("Inertia visits a page for the form of the error bag example") {
                val page = editUserPageAfterARefusal(
                    errors = nameAndTwiceTheEmail,
                    headers = inertiaVisit + ("X-Inertia-Error-Bag" to "example"),
                )

                Then("the errors sit under example") {
                    page.at("/props/errors") shouldBe json(
                        """{"example":{"name":"The name field is required.","email":"Not a valid email address."}}""",
                    )
                }
            }
        }

        Given("a session whose previous request flashed errors in the bag example") {
            val nameAndEmail = mapOf(
                "name" to listOf("The name field is required."),
                "email" to listOf("Not a valid email address."),
            )

            When("Inertia visits a page") {
                val page = editUserPageAfterARefusal(errors = nameAndEmail, bag = "example")

                Then("the errors sit under example") {
                    page.at("/props/errors") shouldBe json(
                        """{"example":{"name":"The name field is required.","email":"Not a valid email address."}}""",
                    )
                }
            }

            When("Inertia visits a page that puts its own errors") {
                val page = inertiaApp(
                    routes = router {
                        POST("/") { request -> request.redirectBackWithErrors(errors = nameAndEmail, bag = "example") }
                        GET("/") { request ->
                            request.inertia(component = "User/Edit") { put(key = "errors", value = "foo") }
                        }
                    },
                    keepsASession = true,
                ) {
                    post(path = "/", headers = inertiaVisit + (HttpHeaders.REFERER to "http://localhost/"))
                    get(path = "/", headers = inertiaVisit)
                }.page

                Then("the page keeps its own errors") {
                    page.at("/props/errors") shouldBe StringNode.valueOf("foo")
                }
            }
        }

        Given("an app on asset version 1 with a session whose previous request flashed an error for the name") {
            When("Inertia visits a page on an outdated version, then the browser loads it twice") {
                val (reloadedPosts, postsAgain) = inertiaApp(
                    config = InertiaConfig(rootView = bodyOnlyRootView, version = { "1" }),
                    routes = router {
                        POST("/posts") { request ->
                            request.redirectBackWithErrors(mapOf("name" to listOf("The name field is required.")))
                        }
                        GET("/posts") { request -> request.inertia(component = "Posts") }
                    },
                    keepsASession = true,
                ) {
                    post(path = "/posts", headers = inertiaVisit + (HttpHeaders.REFERER to "http://localhost/posts"))
                    get(path = "/posts", headers = inertiaVisit + ("X-Inertia-Version" to "outdated"))
                    get(path = "/posts") to get(path = "/posts")
                }

                Then("the reloaded page still holds the error, because the reload keeps all flash data") {
                    reloadedPosts.pageInHtml.at("/props/errors") shouldBe
                        json("""{"name":"The name field is required."}""")
                }

                Then("the next load holds no errors, because errors are shown once") {
                    postsAgain.pageInHtml.at("/props/errors") shouldBe json("{}")
                }
            }
        }
    })

@Controller
private class SignUpController(private val errors: Map<String, List<String>>) {
    @GetMapping("/sign-up")
    fun form(request: HttpServletRequest): ResponseEntity<ByteArray> = request.inertia(component = "SignUp")

    @PostMapping("/sign-up")
    fun signUp(request: HttpServletRequest): ResponseEntity<Void> = request.redirectBackWithErrors(errors)
}

private fun editUserPageAfterARefusal(
    errors: Map<String, List<String>>,
    bag: String = "default",
    config: InertiaConfig = InertiaConfig(rootView = bodyOnlyRootView),
    headers: Map<String, String> = inertiaVisit,
): ObjectNode = inertiaApp(
    config = config,
    routes = router {
        POST("/users") { request -> request.redirectBackWithErrors(errors = errors, bag = bag) }
        GET("/users") { request ->
            request.inertia(component = "User/Edit") { put(key = "user", value = User(name = "Jonathan")) }
        }
    },
    keepsASession = true,
) {
    post(path = "/users", headers = inertiaVisit + (HttpHeaders.REFERER to "http://localhost/users"))
    get(path = "/users", headers = headers)
}.page
