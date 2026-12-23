package io.github.macias34.inertia

import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import io.kotest.matchers.types.shouldBeInstanceOf
import jakarta.servlet.http.Cookie
import jakarta.servlet.http.HttpServletResponse
import org.springframework.core.io.FileSystemResource
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.servlet.function.EntityResponse
import org.springframework.web.servlet.function.RequestPredicates
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import org.springframework.web.servlet.view.RedirectView
import tools.jackson.databind.node.StringNode
import java.net.URI
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempFile

class InertiaFilterTest :
    BehaviorSpec({
        val editUserPage = router {
            "/users" { request ->
                request.inertia(component = "User/Edit") {
                    put(key = "user", value = User(name = "Jonathan"))
                }
            }
        }

        fun editUserOnVersion(version: String?, visit: Visitor.() -> ReceivedResponse) = inertiaApp(
            config = InertiaConfig(rootView = bodyOnlyRootView, version = { version.orEmpty() }),
            routes = editUserPage,
            visit = visit,
        )

        Given("an app without an asset version") {
            When("Inertia visits a page without a version") {
                val response = editUserOnVersion(version = null) {
                    get(path = "/users", headers = inertiaVisit)
                }

                Then("it answers the page") {
                    response.status shouldBe HttpStatus.OK
                    response.page.at("/component") shouldBe StringNode.valueOf("User/Edit")
                }
            }
        }

        listOf("1597347897973", "foo-version").forEach { version ->
            Given("an app on asset version $version") {
                When("Inertia visits a page with the same version") {
                    val response = editUserOnVersion(version = version) {
                        get(path = "/users", headers = inertiaVisit + ("X-Inertia-Version" to version))
                    }

                    Then("it answers the page") {
                        response.status shouldBe HttpStatus.OK
                        response.page.at("/component") shouldBe StringNode.valueOf("User/Edit")
                    }
                }
            }
        }

        Given("an app on asset version 1234") {
            When("Inertia visits a page with version 4321") {
                var routeRan = false
                val response = inertiaApp(
                    config = InertiaConfig(rootView = bodyOnlyRootView, version = { "1234" }),
                    routes = router {
                        GET("/users") { request ->
                            routeRan = true
                            request.inertia(component = "User/Edit")
                        }
                    },
                    visit = { get(path = "/users?page=2", headers = inertiaVisit + ("X-Inertia-Version" to "4321")) },
                )

                Then("it answers 409 with an empty body, so the client reloads the whole page") {
                    response.status shouldBe HttpStatus.CONFLICT
                    response.body shouldBe ""
                }

                Then("it tells the client to load the URL it visited") {
                    response.header("X-Inertia-Location") shouldBe "http://localhost/users?page=2"
                }

                Then("it tells the client the current asset version") {
                    response.header("X-Inertia-Version") shouldBe "1234"
                }

                Then("the answer still varies on X-Inertia") {
                    response.varyTokens shouldBe listOf("X-Inertia")
                }

                Then("the route does not run, since the client reloads the page anyway") {
                    routeRan shouldBe false
                }
            }

            When("Inertia posts to a page with version 4321") {
                val response = editUserOnVersion(version = "1234") {
                    post(path = "/users", headers = inertiaVisit + ("X-Inertia-Version" to "4321"))
                }

                Then("it answers the page, because only a GET reloads on a new version") {
                    response.status shouldBe HttpStatus.OK
                    response.page.at("/component") shouldBe StringNode.valueOf("User/Edit")
                }
            }

            When("a browser visits a page without a version") {
                val response = editUserOnVersion(version = "1234") { get(path = "/users") }

                Then("it answers the page, because only an Inertia visit reloads on a new version") {
                    response.status shouldBe HttpStatus.OK
                    response.pageInHtml.at("/component") shouldBe StringNode.valueOf("User/Edit")
                }
            }
        }

        Given("a page without errors of its own") {
            When("Inertia visits it") {
                val response = editUserOnVersion(version = null) {
                    get(path = "/users", headers = inertiaVisit)
                }

                Then("its errors are an empty object") {
                    response.page.at("/props/errors") shouldBe json("{}")
                }
            }
        }

        Given("a page that puts its own errors") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertia(component = "User/Edit") { put(key = "errors", value = "foo") }
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("the page keeps its own errors") {
                    response.page.at("/props/errors") shouldBe StringNode.valueOf("foo")
                }
            }
        }

        Given("a page") {
            When("a browser visits it") {
                val response = editUserOnVersion(version = null) { get(path = "/users") }

                Then("the answer varies on X-Inertia") {
                    response.headers.getValue("Vary") shouldBe listOf("X-Inertia")
                }
            }
        }

        mapOf(
            "Accept-Language" to listOf("Accept-Language", "X-Inertia"),
            "X-Inertia" to listOf("X-Inertia"),
        ).forEach { (vary, expectedVary) ->
            Given("a page that sets its own Vary: '$vary'") {
                When("a browser visits it") {
                    val response = inertiaApp(
                        routes = router {
                            GET("/") { request -> request.inertia(component = "User/Edit").withVary(vary) }
                        },
                        visit = { get(path = "/") },
                    )

                    Then("the answer varies on ${expectedVary.joinToString()}") {
                        response.headers.getValue("Vary") shouldBe listOf(expectedVary.joinToString())
                    }
                }
            }
        }

        Given("a page that sets an empty Vary") {
            When("a browser visits it") {
                val response = inertiaApp(
                    routes = router { GET("/") { request -> request.inertia(component = "User/Edit").withVary("") } },
                    visit = { get(path = "/") },
                )

                Then("the answer still varies on X-Inertia") {
                    response.headers.getValue("Vary") shouldBe listOf("X-Inertia")
                }
            }
        }

        listOf(HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE, HttpMethod.QUERY).forEach { method ->
            Given("a route that redirects with 302 after a ${method.value}") {
                val redirectAfterMethod = router {
                    (RequestPredicates.method(method) and "/users/1") { sendRedirectTo("/users") }
                }

                When("Inertia sends the ${method.value}") {
                    val response = inertiaApp(
                        routes = redirectAfterMethod,
                        visit = { send(Sent(method = method, path = "/users/1", headers = inertiaVisit)) },
                    )

                    Then("it answers 303, so the client follows with a GET") {
                        response.status shouldBe HttpStatus.SEE_OTHER
                        response.header(HttpHeaders.LOCATION) shouldBe "/users"
                    }
                }

                When("a browser sends the ${method.value}") {
                    val response = inertiaApp(
                        routes = redirectAfterMethod,
                        visit = { send(Sent(method = method, path = "/users/1")) },
                    )

                    Then("the 302 stays") {
                        response.status shouldBe HttpStatus.FOUND
                    }
                }
            }
        }

        Given("a controller that returns a RedirectView to /users after a PUT") {
            When("Inertia sends the PUT") {
                val response = inertiaApp(
                    controllers = listOf(RedirectsToTheUsersController()),
                    visit = { put(path = "/users/1", headers = inertiaVisit) },
                )

                Then("it answers 303, so the client follows with a GET") {
                    response.status shouldBe HttpStatus.SEE_OTHER
                    response.header(HttpHeaders.LOCATION) shouldBe "/users"
                }
            }

            When("a browser sends the PUT") {
                val response = inertiaApp(
                    controllers = listOf(RedirectsToTheUsersController()),
                    visit = { put(path = "/users/1", headers = emptyMap()) },
                )

                Then("the 302 stays") {
                    response.status shouldBe HttpStatus.FOUND
                }
            }
        }

        Given("a route that redirects with 302 after a POST") {
            When("Inertia sends the POST") {
                val response = inertiaApp(
                    routes = router { POST("/action") { redirectTo("/article") } },
                    visit = { post(path = "/action", headers = inertiaVisit) },
                )

                Then("the 302 stays, because the client follows a POST redirect with a GET anyway") {
                    response.status shouldBe HttpStatus.FOUND
                    response.header(HttpHeaders.LOCATION) shouldBe "/article"
                }
            }
        }

        Given("a route that redirects to a URL with a fragment") {
            val redirectToFragment = router {
                GET("/action") { sendRedirectTo("/article#section") }
                POST("/action") { sendRedirectTo("/article#section") }
            }

            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = redirectToFragment,
                    visit = { get(path = "/action", headers = inertiaVisit) },
                )

                Then("it answers 409 with an empty body and the target in X-Inertia-Redirect") {
                    response.status shouldBe HttpStatus.CONFLICT
                    response.header("X-Inertia-Redirect") shouldBe "/article#section"
                    response.body shouldBe ""
                }

                Then("the 409 carries no Location") {
                    response.header(HttpHeaders.LOCATION) shouldBe null
                }
            }

            When("Inertia posts to it") {
                val response = inertiaApp(
                    routes = redirectToFragment,
                    visit = { post(path = "/action", headers = inertiaVisit) },
                )

                Then("it answers 409 with the target in X-Inertia-Redirect") {
                    response.status shouldBe HttpStatus.CONFLICT
                    response.header("X-Inertia-Redirect") shouldBe "/article#section"
                }
            }

            When("a browser visits it") {
                val response = inertiaApp(routes = redirectToFragment, visit = { get(path = "/action") })

                Then("the redirect stays, because the browser keeps the fragment itself") {
                    response.status shouldBe HttpStatus.FOUND
                    response.header(HttpHeaders.LOCATION) shouldBe "/article#section"
                }
            }

            listOf(
                "Purpose" to "prefetch",
                "Sec-Purpose" to "prefetch",
                "Sec-Purpose" to "prefetch;prerender",
                "X-Moz" to "prefetch",
            ).forEach { (prefetchHeader, prefetchValue) ->
                When("Inertia prefetches it with $prefetchHeader: $prefetchValue") {
                    val response = inertiaApp(
                        routes = redirectToFragment,
                        visit = { get(path = "/action", headers = inertiaVisit + (prefetchHeader to prefetchValue)) },
                    )

                    Then("the redirect stays") {
                        response.status shouldBe HttpStatus.FOUND
                        response.header(HttpHeaders.LOCATION) shouldBe "/article#section"
                    }
                }
            }
        }

        Given("a route that sets a 302 on the response and then answers with a body of its own") {
            When("Inertia sends a PUT") {
                val response = inertiaApp(
                    routes = router {
                        PUT("/users/1") {
                            ServerResponse.status(HttpStatus.FOUND).location(URI.create("/users"))
                                .contentType(MediaType.TEXT_PLAIN).body("moved")
                        }
                    },
                    visit = { send(Sent(method = HttpMethod.PUT, path = "/users/1", headers = inertiaVisit)) },
                )

                Then("it answers 303, so the client follows with a GET") {
                    response.status shouldBe HttpStatus.SEE_OTHER
                    response.header(HttpHeaders.LOCATION) shouldBe "/users"
                }

                Then("the body stays") {
                    response.body shouldBe "moved"
                }
            }
        }

        Given("a route that answers 201 with a Location that has a fragment") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/action") { ServerResponse.created(URI.create("/article#section")).build() }
                    },
                    visit = { get(path = "/action", headers = inertiaVisit) },
                )

                Then("it answers 409 with the target in X-Inertia-Redirect") {
                    response.status shouldBe HttpStatus.CONFLICT
                    response.header("X-Inertia-Redirect") shouldBe "/article#section"
                }
            }
        }

        Given("a route that redirects to a URL with a fragment and answers with a body of its own") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/action") {
                            ServerResponse.status(HttpStatus.FOUND).location(URI.create("/article#section"))
                                .contentType(MediaType.TEXT_PLAIN).body("moved")
                        }
                    },
                    visit = { get(path = "/action", headers = inertiaVisit) },
                )

                Then("it answers 409 with the target in X-Inertia-Redirect and leaves out the route's body") {
                    response.status shouldBe HttpStatus.CONFLICT
                    response.header("X-Inertia-Redirect") shouldBe "/article#section"
                    response.body shouldBe ""
                }
            }
        }

        Given("a route that redirects to a URL with a fragment asynchronously") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router { GET("/action") { answeredLater(redirectTo("/article#section")) } },
                    visit = { get(path = "/action", headers = inertiaVisit) },
                )

                Then("the answer of the asynchronous dispatch is a 409 with the target in X-Inertia-Redirect") {
                    response.status shouldBe HttpStatus.CONFLICT
                    response.header("X-Inertia-Redirect") shouldBe "/article#section"
                    response.header(HttpHeaders.LOCATION) shouldBe null
                }
            }
        }

        Given("a route that redirects to a URL with a fragment and then sends an error") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/action") {
                            answeredBy { response ->
                                response.sendRedirect("/article#section")
                                response.sendError(HttpStatus.INTERNAL_SERVER_ERROR.value())
                            }
                        }
                    },
                    visit = { get(path = "/action", headers = inertiaVisit) },
                )

                Then("it still answers 409 with the target in X-Inertia-Redirect") {
                    response.status shouldBe HttpStatus.CONFLICT
                    response.header("X-Inertia-Redirect") shouldBe "/article#section"
                }
            }
        }

        Given("a route that redirects to a URL with a fragment and then redirects again") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/action") {
                            answeredBy { response ->
                                response.sendRedirect("/article#section")
                                response.sendRedirect("/elsewhere")
                            }
                        }
                    },
                    visit = { get(path = "/action", headers = inertiaVisit) },
                )

                Then("it still answers 409 with the first target in X-Inertia-Redirect") {
                    response.status shouldBe HttpStatus.CONFLICT
                    response.header("X-Inertia-Redirect") shouldBe "/article#section"
                }

                Then("the 409 carries no Location") {
                    response.header(HttpHeaders.LOCATION) shouldBe null
                }
            }
        }

        Given("a route that redirects and then writes a body") {
            When("a browser visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/action") {
                            answeredBy { response ->
                                response.sendRedirect("/article")
                                response.writer.write("too late")
                            }
                        }
                    },
                    visit = { get(path = "/action") },
                )

                Then("it answers the redirect") {
                    response.status shouldBe HttpStatus.FOUND
                    response.header(HttpHeaders.LOCATION) shouldBe "/article"
                }

                Then("the body written after the redirect is left out") {
                    response.body shouldBe ""
                }
            }
        }

        Given("a route that flushes its answer and then redirects") {
            When("Inertia visits it") {
                val failure = failedAnswerOf(
                    routes = router {
                        GET("/action") {
                            answeredBy { response ->
                                response.flushBuffer()
                                response.sendRedirect("/article")
                            }
                        }
                    },
                    sent = Sent(path = "/action", headers = inertiaVisit),
                )

                Then("the redirect fails, because the answer has already started") {
                    failure.exception.shouldBeInstanceOf<IllegalStateException>()
                    failure.status shouldBe HttpStatus.OK
                    failure.location shouldBe null
                }
            }
        }

        listOf(true to "", false to "moved").forEach { (clearBuffer, body) ->
            Given("a route that writes moved and then redirects with clearBuffer = $clearBuffer") {
                When("a browser visits it") {
                    val response = inertiaApp(
                        routes = router {
                            GET("/action") {
                                answeredBy { response ->
                                    response.writer.write("moved")
                                    response.sendRedirect("/article", clearBuffer)
                                }
                            }
                        },
                        visit = { get(path = "/action") },
                    )

                    Then("it answers the redirect") {
                        response.status shouldBe HttpStatus.FOUND
                        response.header(HttpHeaders.LOCATION) shouldBe "/article"
                    }

                    Then("the body is \"$body\"") {
                        response.body shouldBe body
                    }
                }
            }
        }

        listOf(
            WriteThenRedirect(call = "sendRedirect(\"/users\")", bodyLeft = "") { response ->
                response.sendRedirect("/users")
            },
            WriteThenRedirect(call = "sendRedirect(\"/users\", 302)", bodyLeft = "") { response ->
                response.sendRedirect("/users", HttpStatus.FOUND.value())
            },
            WriteThenRedirect(call = "sendRedirect(\"/users\", false)", bodyLeft = "moved") { response ->
                response.sendRedirect("/users", false)
            },
            WriteThenRedirect(call = "sendRedirect(\"/users\", 302, true)", bodyLeft = "") { response ->
                response.sendRedirect("/users", HttpStatus.FOUND.value(), true)
            },
        ).forEach { writeThenRedirect ->
            Given("a route that writes moved and then calls response.${writeThenRedirect.call} after a PUT") {
                When("Inertia sends the PUT") {
                    val response = inertiaApp(
                        routes = router {
                            PUT("/users/1") {
                                answeredBy { response ->
                                    response.writer.write("moved")
                                    writeThenRedirect.redirect(response)
                                }
                            }
                        },
                        visit = { put(path = "/users/1", headers = inertiaVisit) },
                    )

                    Then("it answers 303, so the client follows with a GET") {
                        response.status shouldBe HttpStatus.SEE_OTHER
                        response.header(HttpHeaders.LOCATION) shouldBe "/users"
                    }

                    Then("the body is \"${writeThenRedirect.bodyLeft}\"") {
                        response.body shouldBe writeThenRedirect.bodyLeft
                    }
                }
            }
        }

        Given("a route that writes moved and then redirects to a URL with a fragment") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/action") {
                            answeredBy { response ->
                                response.writer.write("moved")
                                response.sendRedirect("/article#section")
                            }
                        }
                    },
                    visit = { get(path = "/action", headers = inertiaVisit) },
                )

                Then("it answers 409 with an empty body and the target in X-Inertia-Redirect") {
                    response.status shouldBe HttpStatus.CONFLICT
                    response.header("X-Inertia-Redirect") shouldBe "/article#section"
                    response.body shouldBe ""
                }

                Then("the 409 carries no Location") {
                    response.header(HttpHeaders.LOCATION) shouldBe null
                }
            }
        }

        Given("a route that writes moved, flushes it and then redirects after a PUT") {
            When("Inertia sends the PUT") {
                val failure = failedAnswerOf(
                    routes = router {
                        PUT("/users/1") {
                            answeredBy { response ->
                                response.writer.write("moved")
                                response.flushBuffer()
                                response.sendRedirect("/users")
                            }
                        }
                    },
                    sent = Sent(method = HttpMethod.PUT, path = "/users/1", headers = inertiaVisit),
                )

                Then("the redirect fails and the answer stays a 200, because it has already started") {
                    failure.exception.shouldBeInstanceOf<IllegalStateException>()
                    failure.status shouldBe HttpStatus.OK
                    failure.location shouldBe null
                }
            }
        }

        Given("a route that answers plain text") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router { GET("/") { ServerResponse.ok().contentType(MediaType.TEXT_PLAIN).body("x") } },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("the answer passes through unchanged") {
                    response.status shouldBe HttpStatus.OK
                    response.body shouldBe "x"
                    response.contentType?.withoutParameters() shouldBe MediaType.TEXT_PLAIN
                    response.header("X-Inertia") shouldBe null
                }

                Then("the answer varies on X-Inertia") {
                    response.varyTokens shouldBe listOf("X-Inertia")
                }
            }
        }

        Given("a route that answers JSON of its own") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { ServerResponse.ok().contentType(MediaType.APPLICATION_JSON).body("""{"ok":true}""") }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("the answer passes through unchanged") {
                    response.status shouldBe HttpStatus.OK
                    response.body shouldBe """{"ok":true}"""
                    response.contentType?.withoutParameters() shouldBe MediaType.APPLICATION_JSON
                    response.header("X-Inertia") shouldBe null
                }
            }
        }

        Given("a route that answers a file download") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") {
                            ServerResponse.ok()
                                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"hello.txt\"")
                                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                                .body("hello".toByteArray())
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("the download passes through unchanged") {
                    response.status shouldBe HttpStatus.OK
                    response.body shouldBe "hello"
                    response.header(HttpHeaders.CONTENT_DISPOSITION) shouldBe "attachment; filename=\"hello.txt\""
                }
            }
        }

        Given("a route that fails with 500") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { ServerResponse.status(HttpStatus.INTERNAL_SERVER_ERROR).body("boom") }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("the failure passes through unchanged") {
                    response.status shouldBe HttpStatus.INTERNAL_SERVER_ERROR
                    response.body shouldBe "boom"
                }
            }
        }

        Given("an app that resolves the page url with its own function") {
            When("Inertia visits a page") {
                val page = inertiaApp(
                    config = InertiaConfig(
                        rootView = bodyOnlyRootView,
                        url = { request -> "/my-custom-url?from=${request.requestURI}" },
                    ),
                    routes = router { GET("/") { request -> request.inertia(component = "User/Edit") } },
                    visit = { get(path = "/", headers = inertiaVisit) },
                ).page

                Then("the page names its component") {
                    page.at("/component") shouldBe StringNode.valueOf("User/Edit")
                }

                Then("the page url is what the function made of the call") {
                    page.at("/url") shouldBe StringNode.valueOf("/my-custom-url?from=/")
                }
            }
        }

        Given("a browser that keeps its session, and a route that runs but answers an empty 200 to a PUT") {
            When("Inertia sends the PUT from /foo") {
                var routeRan = false
                val response = inertiaApp(
                    routes = router {
                        PUT("/") {
                            routeRan = true
                            ServerResponse.ok().build()
                        }
                    },
                    keepsASession = true,
                ) { put(path = "/", headers = inertiaVisit + (HttpHeaders.REFERER to "http://localhost/foo")) }

                Then("it sends the client back to /foo with a 303") {
                    response.status shouldBe HttpStatus.SEE_OTHER
                    response.header(HttpHeaders.LOCATION) shouldBe "http://localhost/foo"
                }

                Then("the route ran") {
                    routeRan shouldBe true
                }
            }

            When("Inertia sends the PUT from another site") {
                val response = inertiaApp(
                    routes = router {
                        GET("/users") { request -> request.inertia(component = "Users/Index") }
                        PUT("/") { ServerResponse.ok().build() }
                    },
                    keepsASession = true,
                ) {
                    get(path = "/users")
                    put(path = "/", headers = inertiaVisit + (HttpHeaders.REFERER to "http://evil.example/foo"))
                }

                Then("it sends the client back to /users, the last page it loaded on this site") {
                    response.status shouldBe HttpStatus.SEE_OTHER
                    response.header(HttpHeaders.LOCATION) shouldBe "http://localhost/users"
                }
            }

            When("a browser sends the PUT from /foo") {
                var routeRan = false
                val response = inertiaApp(
                    routes = router {
                        PUT("/") {
                            routeRan = true
                            ServerResponse.ok().build()
                        }
                    },
                    keepsASession = true,
                ) { put(path = "/", headers = mapOf(HttpHeaders.REFERER to "http://localhost/foo")) }

                Then("the empty 200 stays") {
                    response.status shouldBe HttpStatus.OK
                    response.body shouldBe ""
                }

                Then("the route ran") {
                    routeRan shouldBe true
                }
            }
        }

        Given("a controller that answers an empty 200 to a PUT, in a browser that keeps its session") {
            When("Inertia sends the PUT from /foo") {
                val response = inertiaApp(controllers = listOf(AnswersAnEmptyOkController()), keepsASession = true) {
                    put(path = "/", headers = inertiaVisit + (HttpHeaders.REFERER to "http://localhost/foo"))
                }

                Then("it sends the client back to /foo with a 303") {
                    response.status shouldBe HttpStatus.SEE_OTHER
                    response.header(HttpHeaders.LOCATION) shouldBe "http://localhost/foo"
                }
            }
        }

        Given("a browser that keeps its session, and a route that answers an empty 200 to a POST") {
            When("Inertia sends the POST from /foo") {
                val response = inertiaApp(
                    routes = router { POST("/") { ServerResponse.ok().build() } },
                    keepsASession = true,
                ) { post(path = "/", headers = inertiaVisit + (HttpHeaders.REFERER to "http://localhost/foo")) }

                Then("it sends the client back to /foo with a 302: the client follows it with a GET anyway") {
                    response.status shouldBe HttpStatus.FOUND
                    response.header(HttpHeaders.LOCATION) shouldBe "http://localhost/foo"
                }
            }
        }

        Given("a browser without a session, and a route that answers an empty 200 to a PUT") {
            When("Inertia sends the PUT from /foo") {
                val response = inertiaApp(routes = router { PUT("/") { ServerResponse.ok().build() } }) {
                    put(path = "/", headers = inertiaVisit + (HttpHeaders.REFERER to "http://localhost/foo"))
                }

                Then("the empty 200 stays") {
                    response.status shouldBe HttpStatus.OK
                    response.body shouldBe ""
                }
            }
        }

        Given("a browser that keeps its session, and a route that answers 0") {
            When("Inertia visits it from /foo") {
                val response = inertiaApp(
                    routes = router { GET("/") { ServerResponse.ok().contentType(MediaType.TEXT_PLAIN).body("0") } },
                    keepsASession = true,
                ) { get(path = "/", headers = inertiaVisit + (HttpHeaders.REFERER to "http://localhost/foo")) }

                Then("the 0 passes through, because it is not an empty answer") {
                    response.status shouldBe HttpStatus.OK
                    response.body shouldBe "0"
                }
            }
        }

        Given("a browser that keeps its session, and a route that streams hello.txt") {
            When("Inertia visits it from /foo") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") {
                            ServerResponse.ok()
                                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"hello.txt\"")
                                .build { _, response ->
                                    response.outputStream.write("hello".toByteArray())
                                    null
                                }
                        }
                    },
                    keepsASession = true,
                ) { get(path = "/", headers = inertiaVisit + (HttpHeaders.REFERER to "http://localhost/foo")) }

                Then("the stream passes through, because it is not an empty answer") {
                    response.status shouldBe HttpStatus.OK
                    response.body shouldBe "hello"
                    response.header(HttpHeaders.CONTENT_DISPOSITION) shouldBe "attachment; filename=\"hello.txt\""
                }
            }
        }

        Given("a browser that keeps its session, and a route that answers a file download") {
            When("Inertia visits it from /foo") {
                val file = createTempFile(suffix = ".vue").toFile().apply {
                    writeText("<template></template>")
                    deleteOnExit()
                }
                val response = inertiaApp(
                    routes = router {
                        GET("/") {
                            ServerResponse.ok()
                                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"example.vue\"")
                                .body(FileSystemResource(file))
                        }
                    },
                    keepsASession = true,
                ) { get(path = "/", headers = inertiaVisit + (HttpHeaders.REFERER to "http://localhost/foo")) }

                Then("the file passes through, because it is not an empty answer") {
                    response.status shouldBe HttpStatus.OK
                    response.body shouldBe "<template></template>"
                    response.header(HttpHeaders.CONTENT_DISPOSITION) shouldBe "attachment; filename=\"example.vue\""
                }
            }
        }

        Given("an app without the Inertia filter") {
            When("a route renders a page") {
                val failure = shouldThrowAny {
                    inertiaApp(registersInertiaFilter = false, routes = editUserPage) {
                        get(path = "/users", headers = inertiaVisit)
                    }
                }

                Then("it fails, naming InertiaFilter") {
                    generateSequence(failure) { it.cause }.last().message shouldBe
                        "Register InertiaFilter to render Inertia pages: FilterRegistrationBean(InertiaFilter(config))"
                }
            }
        }

        Given("a route that fails with an exception no resolver handles") {
            When("Inertia sends a PUT to it") {
                val failure = failedAnswerOf(
                    routes = router { PUT("/users/1") { throw IllegalStateException("The database is down") } },
                    sent = Sent(method = HttpMethod.PUT, path = "/users/1", headers = inertiaVisit),
                )

                Then("the exception reaches the container, and the answer is neither a redirect nor a 409") {
                    failure.exception.shouldBeInstanceOf<IllegalStateException>()
                    failure.status shouldBe HttpStatus.OK
                    failure.location shouldBe null
                }
            }
        }

        Given("a page whose props hold 64 KiB of Polish text") {
            val note = "Zażółć gęślą jaźń. ".repeat(3500)

            When("Inertia visits it") {
                val response = testComponentPage(headers = inertiaVisit) { put(key = "note", value = note) }

                Then("the answer still varies on X-Inertia") {
                    response.headers.getValue("Vary") shouldBe listOf("X-Inertia")
                }

                Then("the note arrives with its Polish letters") {
                    response.page.at("/props/note") shouldBe StringNode.valueOf(note)
                }
            }

            When("a browser visits it") {
                val response = testComponentPage { put(key = "note", value = note) }

                Then("the answer still varies on X-Inertia") {
                    response.headers.getValue("Vary") shouldBe listOf("X-Inertia")
                }

                Then("the answer is HTML declared as UTF-8") {
                    response.header(HttpHeaders.CONTENT_TYPE) shouldBe "text/html;charset=UTF-8"
                }

                Then("the note arrives with its Polish letters") {
                    response.pageInHtml.at("/props/note") shouldBe StringNode.valueOf(note)
                }
            }
        }

        Given("a route that sets a cookie and redirects to a URL with a fragment") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/action") {
                            ServerResponse.status(HttpStatus.FOUND).location(URI.create("/article#section"))
                                .cookie(Cookie("remembered", "yes")).build()
                        }
                    },
                ) { get(path = "/action", headers = inertiaVisit) }

                Then("it answers 409 with the target in X-Inertia-Redirect and keeps the cookie") {
                    response.status shouldBe HttpStatus.CONFLICT
                    response.header("X-Inertia-Redirect") shouldBe "/article#section"
                    response.headers.getValue("Set-Cookie").single() shouldStartWith "remembered=yes"
                    response.header("Location") shouldBe null
                }
            }
        }
    })

private val HttpMethod.value: String get() = name()

private class WriteThenRedirect(val call: String, val bodyLeft: String, val redirect: (HttpServletResponse) -> Unit)

private fun Visitor.put(path: String, headers: Map<String, String>): ReceivedResponse =
    send(Sent(method = HttpMethod.PUT, path = path, headers = headers))

@Controller
private class RedirectsToTheUsersController {
    @PutMapping("/users/1")
    fun update(): RedirectView = RedirectView("/users")
}

@Controller
private class AnswersAnEmptyOkController {
    @PutMapping("/")
    fun update(): ResponseEntity<Void> = ResponseEntity.ok().build()
}

private fun sendRedirectTo(location: String): ServerResponse = answeredBy { response ->
    response.sendRedirect(location)
}

private fun answeredBy(write: (HttpServletResponse) -> Unit): ServerResponse =
    ServerResponse.ok().build { _, response ->
        write(response)
        null
    }

private fun answeredLater(answer: ServerResponse): ServerResponse {
    val later = CompletableFuture<ServerResponse>().completeOnTimeout(answer, 50, TimeUnit.MILLISECONDS)

    return ServerResponse.async(later)
}

private fun ServerResponse.withVary(vary: String): ServerResponse {
    val page = this as EntityResponse<*>
    return ServerResponse.from(page).header(HttpHeaders.VARY, vary).body(checkNotNull(page.entity()))
}
