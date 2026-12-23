package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import tools.jackson.databind.node.StringNode
import java.math.BigDecimal

class FlashTest :
    BehaviorSpec({
        Given("a route that flashes a message on its own page") {
            val flashesAMessage: ServerRequest.() -> Unit = { inertiaFlash(key = "message", value = "Saved") }

            When("a browser visits it") {
                val page = pageWithFlash(headers = emptyMap(), beforeRendering = flashesAMessage).pageInHtml

                Then("the page in the HTML holds the message as flash data") {
                    page.at("/flash") shouldBe json("""{"message":"Saved"}""")
                }
            }

            When("a partial reload asks for another prop") {
                val page = pageWithFlash(
                    headers = partialReload(component = COMPONENT, only = "user"),
                    beforeRendering = flashesAMessage,
                ).page

                Then("the page still holds the flash data") {
                    page.at("/flash") shouldBe json("""{"message":"Saved"}""")
                }
            }

            When("Inertia visits it") {
                val page = pageWithFlash(beforeRendering = flashesAMessage).page

                Then("the message is not a prop") {
                    page.at("/props") shouldBe json("""{"errors":{},"user":"Jonathan"}""")
                }

                Then("the message is not listed as shared") {
                    page.at("/sharedProps") shouldBe json("""["errors"]""")
                }
            }
        }

        Given("a route that flashes the user it saved") {
            When("Inertia visits its page") {
                val page = pageWithFlash(
                    beforeRendering = { inertiaFlash(key = "saved", value = User(name = "Ada")) },
                ).page

                Then("the flash data holds the user as JSON") {
                    page.at("/flash") shouldBe json("""{"saved":{"name":"Ada"}}""")
                }
            }
        }

        Given("a route that flashes the note it saved, typed by its interface, whose class adds a body") {
            When("Inertia visits its page") {
                val page = pageWithFlash(beforeRendering = { inertiaFlash(key = "saved", value = aTitled()) }).page

                Then("the flash data holds every property of the note's class") {
                    page.at("/flash") shouldBe json("""{"saved":{"title":"A","body":"B"}}""")
                }
            }
        }

        Given("a route that flashes the shapes it saved, a sealed type whose subtypes are named by a kind") {
            When("Inertia visits its page") {
                val page = pageWithFlash(
                    beforeRendering = { inertiaFlash(key = "saved", value = listOf<Shape>(Circle(radius = 1))) },
                ).page

                Then("each flashed shape keeps its kind") {
                    page.at("/flash") shouldBe json("""{"saved":[{"kind":"circle","radius":1}]}""")
                }
            }
        }

        Given("a route that flashes a total of 19.90, a price beyond the digits of a double, then a message") {
            When("Inertia visits its page") {
                val response = pageWithFlash(
                    beforeRendering = {
                        inertiaFlash(key = "total", value = BigDecimal("19.90"))
                        inertiaFlash(key = "price", value = BigDecimal("123456789012345678.99"))
                        inertiaFlash(key = "message", value = "Paid")
                    },
                )

                Then("the flash data holds every digit of both amounts") {
                    response.body shouldContain
                        """"flash":{"total":19.90,"price":123456789012345678.99,"message":"Paid"}"""
                }
            }
        }

        Given("a route that flashes a toast, then a message, then a new toast") {
            When("Inertia visits its page") {
                val page = pageWithFlash(
                    beforeRendering = {
                        inertiaFlash(key = "toast", value = "Saving")
                        inertiaFlash(key = "message", value = "User updated!")
                        inertiaFlash(key = "toast", value = "Saved")
                    },
                ).page

                Then("the last toast wins, in the place where the first one was flashed") {
                    page.at("/flash") shouldBe json("""{"toast":"Saved","message":"User updated!"}""")
                }
            }
        }

        Given("a route that flashes under the dotted key user.name, and flashes nothing as a value") {
            When("Inertia visits its page") {
                val page = pageWithFlash(
                    beforeRendering = {
                        inertiaFlash(key = "user.name", value = "Jonathan")
                        inertiaFlash<String?>(key = "nothing", value = null)
                    },
                ).page

                Then("the dotted key stays one key, and nothing is sent as null") {
                    page.at("/flash") shouldBe json("""{"user.name":"Jonathan","nothing":null}""")
                }
            }
        }

        Given("a route that flashes nothing") {
            When("Inertia visits its page") {
                val page = pageWithFlash(beforeRendering = {}).page

                Then("the page has no flash data") {
                    page shouldNotContainKey "flash"
                }
            }
        }

        Given("a route that flashes a message, a toast and a user") {
            fun pageAfter(forgetting: ServerRequest.() -> Unit) = pageWithFlash(
                beforeRendering = {
                    inertiaFlash(key = "message", value = "User updated!")
                    inertiaFlash(key = "toast", value = "Saved")
                    inertiaFlash(key = "user", value = json("""{"id":1,"name":"Jonathan"}"""))
                    forgetting()
                },
            ).page

            When("it forgets the toast and the name of the user") {
                val page = pageAfter { inertiaForgetFlashed("toast", "user.name") }

                Then("the page holds the message and the id of the user") {
                    page.at("/flash") shouldBe json("""{"message":"User updated!","user":{"id":1}}""")
                }
            }

            When("it forgets the toast, then flashes a new toast") {
                val page = pageAfter {
                    inertiaForgetFlashed("toast")
                    inertiaFlash(key = "toast", value = "Saved again")
                }

                Then("the page holds the new toast, after the user") {
                    page.at("/flash") shouldBe json(
                        """{"message":"User updated!","user":{"id":1,"name":"Jonathan"},"toast":"Saved again"}""",
                    )
                    page.at("/flash").propertyNames().toList() shouldBe listOf("message", "user", "toast")
                }
            }

            When("it forgets all of them") {
                val page = pageAfter { inertiaForgetFlashed("message", "toast", "user") }

                Then("the page has no flash data") {
                    page shouldNotContainKey "flash"
                }
            }
        }

        Given("a route that flashes its type, and a message, on a page with a user") {
            When("Inertia posts to it") {
                val page = inertiaApp(
                    routes = router {
                        POST("/flash-test") { request ->
                            request.inertiaFlash(key = "type", value = "success")
                            request.inertiaFlash(key = "message", value = "User updated!")
                            request.inertia(component = "User/Edit") { put(key = "user", value = "Jonathan") }
                        }
                    },
                    visit = { post(path = "/flash-test", headers = inertiaVisit) },
                ).page

                Then("the page holds the user") {
                    page.at("/props/user") shouldBe StringNode.valueOf("Jonathan")
                }

                Then("the page holds both as flash data") {
                    page.at("/flash") shouldBe json("""{"type":"success","message":"User updated!"}""")
                }
            }
        }

        Given("a page with a user that flashes nothing") {
            When("Inertia visits it") {
                val page = inertiaApp(
                    routes = router {
                        GET("/no-flash") { request ->
                            request.inertia(component = "User/Edit") { put(key = "user", value = "Jonathan") }
                        }
                    },
                    visit = { get(path = "/no-flash", headers = inertiaVisit) },
                ).page

                Then("the page names its component") {
                    page.at("/component") shouldBe StringNode.valueOf("User/Edit")
                }

                Then("the page has no flash data") {
                    page shouldNotContainKey "flash"
                }
            }
        }

        Given("a route that flashes foo, then bar") {
            When("Inertia posts to it") {
                val page = inertiaApp(
                    routes = router {
                        POST("/create") { request ->
                            request.inertiaFlash(key = "foo", value = "value1")
                            request.inertiaFlash(key = "bar", value = "value2")
                            request.inertia(component = "User/Show")
                        }
                    },
                    visit = { post(path = "/create", headers = inertiaVisit) },
                ).page

                Then("the page holds both as flash data") {
                    page.at("/flash") shouldBe json("""{"foo":"value1","bar":"value2"}""")
                }
            }
        }

        Given("a browser that keeps its session, and a route that flashes Success! and sends the visitor back") {
            When("Inertia posts to it") {
                val (response, nextVisit) = inertiaApp(
                    routes = router {
                        POST("/flash-test") { request ->
                            request.inertiaFlash(key = "message", value = "Success!")
                            request.redirectBack()
                        }
                        GET("/") { request -> request.inertia(component = "Home") }
                    },
                    keepsASession = true,
                ) {
                    val back = post(path = "/flash-test", headers = inertiaVisit)
                    back to get(path = checkNotNull(back.header(HttpHeaders.LOCATION)), headers = inertiaVisit)
                }

                Then("it redirects") {
                    response.status shouldBe HttpStatus.SEE_OTHER
                }

                Then("the next visit holds Success! as flash data") {
                    nextVisit.page.at("/flash") shouldBe json("""{"message":"Success!"}""")
                }
            }
        }

        Given(
            "a browser that keeps its session, and a route that flashes its type, and a message, on a page with a user",
        ) {
            When("Inertia posts to it") {
                val (page, secondVisit) = inertiaApp(
                    routes = router {
                        POST("/flash-test") { request ->
                            request.inertiaFlash(key = "type", value = "success")
                            request.inertiaFlash(key = "message", value = "User updated!")
                            request.inertia(component = "User/Edit") { put(key = "user", value = "Jonathan") }
                        }
                        GET("/flash-test") { request -> request.inertia(component = "User/Edit") }
                    },
                    keepsASession = true,
                ) {
                    post(path = "/flash-test", headers = inertiaVisit).page to
                        get(path = "/flash-test", headers = inertiaVisit).page
                }

                Then("the page holds the user") {
                    page.at("/props/user") shouldBe StringNode.valueOf("Jonathan")
                }

                Then("the page holds both as flash data") {
                    page.at("/flash") shouldBe json("""{"type":"success","message":"User updated!"}""")
                }

                Then("a second visit holds no flash data, because the page took them") {
                    secondVisit shouldNotContainKey "flash"
                }
            }
        }

        Given("a browser that keeps its session, and a page with a user that flashes nothing") {
            When("Inertia visits it") {
                val page = inertiaApp(
                    routes = router {
                        GET("/no-flash") { request ->
                            request.inertia(component = "User/Edit") { put(key = "user", value = "Jonathan") }
                        }
                    },
                    keepsASession = true,
                    visit = { get(path = "/no-flash", headers = inertiaVisit) },
                ).page

                Then("the page has no flash data") {
                    page shouldNotContainKey "flash"
                }
            }
        }

        Given("a browser that keeps its session, and a route that flashes foo, then bar") {
            When("Inertia posts to it") {
                val page = inertiaApp(
                    routes = router {
                        POST("/create") { request ->
                            request.inertiaFlash(key = "foo", value = "value1")
                            request.inertiaFlash(key = "bar", value = "value2")
                            request.inertia(component = "User/Show")
                        }
                    },
                    keepsASession = true,
                    visit = { post(path = "/create", headers = inertiaVisit) },
                ).page

                Then("the page holds both as flash data") {
                    page.at("/flash") shouldBe json("""{"foo":"value1","bar":"value2"}""")
                }
            }
        }

        Given(
            "a browser that keeps its session, " +
                "and a route that flashes a message, a toast and a user, then forgets some",
        ) {
            fun pageAfterForgetting(vararg keys: String) = inertiaApp(
                routes = router {
                    POST("/flash-test") { request ->
                        request.inertiaFlash(key = "message", value = "User updated!")
                        request.inertiaFlash(key = "toast", value = "Saved")
                        request.inertiaFlash(key = "user", value = json("""{"id":1,"name":"Jonathan"}"""))
                        request.inertiaForgetFlashed(*keys)
                        request.inertia(component = "User/Edit")
                    }
                },
                keepsASession = true,
                visit = { post(path = "/flash-test", headers = inertiaVisit) },
            ).page

            When("it forgets the toast and the name of the user") {
                val page = pageAfterForgetting("toast", "user.name")

                Then("the page holds the message and the id of the user") {
                    page.at("/flash") shouldBe json("""{"message":"User updated!","user":{"id":1}}""")
                }
            }

            When("it forgets all of them") {
                val page = pageAfterForgetting("message", "toast", "user")

                Then("the page has no flash data") {
                    page shouldNotContainKey "flash"
                }
            }
        }

        Given(
            "a browser that keeps its session, and a route that flashes under the dotted key user.name, and a message",
        ) {
            When("it forgets user.name") {
                val page = inertiaApp(
                    routes = router {
                        POST("/flash-test") { request ->
                            request.inertiaFlash(key = "user.name", value = "Jonathan")
                            request.inertiaFlash(key = "message", value = "User updated!")
                            request.inertiaForgetFlashed("user.name")
                            request.inertia(component = "User/Edit")
                        }
                    },
                    keepsASession = true,
                    visit = { post(path = "/flash-test", headers = inertiaVisit) },
                ).page

                Then("the page holds only the message") {
                    page.at("/flash") shouldBe json("""{"message":"User updated!"}""")
                }
            }
        }

        Given("a browser that keeps its session, where a post flashes User created! and a toast, and redirects") {
            val postThatFlashes: RouterFunctionDsl.(String) -> Unit = { target ->
                POST("/users") { request ->
                    request.inertiaFlash(key = "message", value = "User created!")
                    request.inertiaFlash(key = "toast", value = "Saved")
                    redirectTo(target)
                }
            }

            When("Inertia follows to the users, which forget the toast") {
                val page = inertiaApp(
                    routes = router {
                        postThatFlashes("/users")
                        GET("/users") { request ->
                            request.inertiaForgetFlashed("toast")
                            request.inertia(component = "User/Index")
                        }
                    },
                    keepsASession = true,
                ) {
                    post(path = "/users", headers = inertiaVisit)
                    get(path = "/users", headers = inertiaVisit)
                }.page

                Then("the users hold only the message") {
                    page.at("/flash") shouldBe json("""{"message":"User created!"}""")
                }
            }

            When("the browser follows to an export, which forgets the toast, and Inertia then visits the users") {
                val page = inertiaApp(
                    routes = router {
                        postThatFlashes("/users/export")
                        GET("/users/export") { request ->
                            request.inertiaForgetFlashed("toast")
                            ServerResponse.ok().contentType(MediaType.TEXT_PLAIN).body("users.csv")
                        }
                        GET("/users") { request -> request.inertia(component = "User/Index") }
                    },
                    keepsASession = true,
                ) {
                    post(path = "/users", headers = inertiaVisit)
                    get(path = "/users/export")
                    get(path = "/users", headers = inertiaVisit)
                }.page

                Then("the users hold no flash data, because forgetting did not keep the message longer") {
                    page shouldNotContainKey "flash"
                }
            }

            When("Inertia follows to a page that forgets the toast and redirects to the users") {
                val page = inertiaApp(
                    routes = router {
                        postThatFlashes("/users/created")
                        GET("/users/created") { request ->
                            request.inertiaForgetFlashed("toast")
                            redirectTo("/users")
                        }
                        GET("/users") { request -> request.inertia(component = "User/Index") }
                    },
                    keepsASession = true,
                ) {
                    post(path = "/users", headers = inertiaVisit)
                    get(path = "/users/created", headers = inertiaVisit)
                    get(path = "/users", headers = inertiaVisit)
                }.page

                Then("the users hold the message, because the redirect kept it") {
                    page.at("/flash") shouldBe json("""{"message":"User created!"}""")
                }
            }
        }
    })

private fun pageWithFlash(
    headers: Map<String, String> = inertiaVisit,
    beforeRendering: ServerRequest.() -> Unit,
): ReceivedResponse = inertiaApp(
    routes = router {
        GET("/") { request ->
            request.beforeRendering()
            request.inertia(component = COMPONENT) { put(key = "user", value = "Jonathan") }
        }
    },
    visit = { get(path = "/", headers = headers) },
)
