package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.servlet.function.router
import tools.jackson.databind.node.StringNode

class RenderTest :
    BehaviorSpec({
        Given("a page with a user, on asset version 123") {
            fun editUser(visit: Visitor.() -> ReceivedResponse) = inertiaApp(
                config = InertiaConfig(rootView = bodyOnlyRootView, version = { "123" }),
                routes = router {
                    GET("/user/123") { request ->
                        request.inertia(component = "User/Edit") {
                            put(key = "user", value = User(name = "Jonathan"))
                        }
                    }
                },
                visit = visit,
            )

            When("a browser visits it for the first time") {
                val response = editUser { get("/user/123") }

                Then("it answers HTML from the root view") {
                    response.status shouldBe HttpStatus.OK
                    response.contentType?.withoutParameters() shouldBe MediaType.TEXT_HTML
                }

                Then("the HTML holds the page object the way Laravel's @inertia directive writes it") {
                    response.body shouldBe
                        """<script data-page="app" type="application/json">""" +
                        """{"component":"User\/Edit","props":{"errors":{},"user":{"name":"Jonathan"}},""" +
                        """"url":"\/user\/123","version":"123","sharedProps":["errors"]}""" +
                        """</script><div id="app"></div>"""
                }

                Then("the page neither clears nor encrypts the history") {
                    response.pageInHtml shouldNotContainKey "clearHistory"
                    response.pageInHtml shouldNotContainKey "encryptHistory"
                }
            }

            When("Inertia visits it") {
                val response = editUser {
                    get(path = "/user/123", headers = inertiaVisit + ("X-Inertia-Version" to "123"))
                }

                Then("it answers the page object as JSON, marked as an Inertia response") {
                    response.status shouldBe HttpStatus.OK
                    response.contentType?.withoutParameters() shouldBe MediaType.APPLICATION_JSON
                    response.header("X-Inertia") shouldBe "true"
                }

                Then("the page object names the component, its props, the url and the asset version") {
                    response.page.at("/component") shouldBe StringNode.valueOf("User/Edit")
                    response.page.at("/props/user/name") shouldBe StringNode.valueOf("Jonathan")
                    response.page.at("/url") shouldBe StringNode.valueOf("/user/123")
                    response.page.at("/version") shouldBe StringNode.valueOf("123")
                }
            }
        }

        Given("a controller that renders User/Edit") {
            fun editUser(visit: Visitor.() -> ReceivedResponse) = inertiaApp(
                config = InertiaConfig(rootView = bodyOnlyRootView, version = { "123" }),
                controllers = listOf(EditsUserController()),
                visit = visit,
            )

            When("a browser visits it") {
                val response = editUser { get("/user/123") }

                Then("it answers HTML from the root view") {
                    response.status shouldBe HttpStatus.OK
                    response.contentType?.withoutParameters() shouldBe MediaType.TEXT_HTML
                }

                Then("the HTML holds the page object the way Laravel's @inertia directive writes it") {
                    response.body shouldBe
                        """<script data-page="app" type="application/json">""" +
                        """{"component":"User\/Edit","props":{"errors":{},"user":{"name":"Jonathan"},""" +
                        """"pangram":"Za\u017c\u00f3\u0142\u0107 g\u0119\u015bl\u0105 ja\u017a\u0144"},""" +
                        """"url":"\/user\/123","version":"123","sharedProps":["errors"]}""" +
                        """</script><div id="app"></div>"""
                }

                Then("the page neither clears nor encrypts the history") {
                    response.pageInHtml shouldNotContainKey "clearHistory"
                    response.pageInHtml shouldNotContainKey "encryptHistory"
                }

                Then("the props keep their Polish letters") {
                    response.pageInHtml.at("/props/pangram") shouldBe StringNode.valueOf(POLISH_PANGRAM)
                }
            }

            When("Inertia visits it") {
                val response = editUser {
                    get(path = "/user/123", headers = inertiaVisit + ("X-Inertia-Version" to "123"))
                }

                Then("it answers the page object as JSON, marked as an Inertia response") {
                    response.status shouldBe HttpStatus.OK
                    response.contentType?.withoutParameters() shouldBe MediaType.APPLICATION_JSON
                    response.header("X-Inertia") shouldBe "true"
                }

                Then("the page object names the component, its props, the url and the asset version") {
                    response.page.at("/component") shouldBe StringNode.valueOf("User/Edit")
                    response.page.at("/props/user/name") shouldBe StringNode.valueOf("Jonathan")
                    response.page.at("/url") shouldBe StringNode.valueOf("/user/123")
                    response.page.at("/version") shouldBe StringNode.valueOf("123")
                }

                Then("the props keep their Polish letters") {
                    response.page.at("/props/pangram") shouldBe StringNode.valueOf(POLISH_PANGRAM)
                }
            }
        }

        Given("a route that renders its page with status 500") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertia(component = "Errors/Server", status = HttpStatus.INTERNAL_SERVER_ERROR)
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("it answers 500 with the page") {
                    response.status shouldBe HttpStatus.INTERNAL_SERVER_ERROR
                    response.page.at("/component") shouldBe StringNode.valueOf("Errors/Server")
                }
            }
        }

        listOf(
            "/users/",
            "/users/?page=1&sort=name",
            "/users",
            "/users?page=1&sort=name",
            "/users?page=2&sort=name",
            "/users?sort=name&page=2",
        ).forEach { url ->
            Given("a page at $url") {
                When("Inertia visits it") {
                    val response = inertiaApp(
                        routes = router { GET("/**") { request -> request.inertia(component = "User/Index") } },
                        visit = { get(path = url, headers = inertiaVisit) },
                    )

                    Then("the page url is the path and query exactly as the client sent them") {
                        response.page.at("/url") shouldBe StringNode.valueOf(url)
                    }
                }
            }
        }

        Given("a page with a note summary whose tags and archive time keep their default values") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertia(component = "Notes/Show") { put(key = "note", value = NoteSummary()) }
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then(
                    "the note reaches the client with every field, the empty tags and the null archive time included",
                ) {
                    response.page.at("/props/note") shouldBe json("""{"tags":[],"archivedAt":null}""")
                }
            }
        }

        Given("a page whose props come from functions") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertia(component = "Notes/Index") {
                                put(key = "notes", value = loadNoteTitles())
                                put(key = "auth", value = props { put(key = "user", value = loadUser()) })
                            }
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("the page holds what the functions loaded, also inside nested props") {
                    response.page.at("/props/notes") shouldBe json("""["Groceries"]""")
                    response.page.at("/props/auth") shouldBe json("""{"user":{"name":"Ada"}}""")
                }
            }
        }

        Given("a page that puts a lambda as the value of a prop") {
            When("a browser visits it") {
                val refusal = refusalWhenPutting { put(key = "users", value = { listOf(User(name = "Ada")) }) }

                Then("putting the prop fails with a message that names its key") {
                    refusal shouldBe StringNode.valueOf(
                        "The Inertia prop users cannot be put: its value is a function, which is never serialized. " +
                            "Put lazy { } to load it with the page, or put the value it returns.",
                    )
                }
            }
        }

        Given("a page that puts a lambda in a variable as the value of a prop") {
            When("a browser visits it") {
                val loadUsers: () -> List<User> = { listOf(loadUser()) }
                val refusal = refusalWhenPutting { put(key = "users", value = loadUsers) }

                Then("putting the prop fails with a message that names its key") {
                    refusal shouldBe StringNode.valueOf(
                        "The Inertia prop users cannot be put: its value is a function, which is never serialized. " +
                            "Put lazy { } to load it with the page, or put the value it returns.",
                    )
                }
            }
        }

        Given("a page whose auth holds a lazily loaded user and a token") {
            When("a browser visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/user/123") { request ->
                            request.inertia(component = "User/Edit") {
                                put(
                                    key = "auth",
                                    value = props {
                                        put(key = "user", value = lazy { User(name = "Jonathan") })
                                        put(key = "token", value = "value")
                                    },
                                )
                            }
                        }
                    },
                    visit = { get("/user/123") },
                )

                Then("the user is loaded inside auth, next to the token") {
                    response.pageInHtml.at("/props/auth") shouldBe
                        json("""{"user":{"name":"Jonathan"},"token":"value"}""")
                }
            }
        }

        Given("a page that puts nested props with named arguments") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertia(component = "User/Edit") {
                                put(key = "auth", value = props { put(key = "user", value = "Ada") })
                            }
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("it answers the page with the nested props") {
                    response.status shouldBe HttpStatus.OK
                    response.page.at("/props/auth") shouldBe json("""{"user":"Ada"}""")
                }
            }
        }

        Given("a page that puts a lazy prop whose lambda returns nested props") {
            When("a browser visits it") {
                val refusal = refusalWhenPutting {
                    put(key = "auth", value = lazy { props { put(key = "user", value = "Ada") } })
                }

                Then("putting the prop fails with a message that names its key") {
                    refusal shouldBe StringNode.valueOf(
                        "The Inertia prop auth cannot be put: the lambda of lazy { } returns a Prop. " +
                            "Return a serializable value from it, or put the Prop itself.",
                    )
                }
            }
        }

        Given("a page with auth, a prop for auth.user.can and a product") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/products/123") { request ->
                            request.inertia(component = "User/Edit") {
                                put(key = "auth", value = mapOf("user" to mapOf("name" to "Jonathan Reinink")))
                                put(key = "auth.user.can", value = mapOf("do.stuff" to true))
                                put(key = "product", value = mapOf("name" to "My example product"))
                            }
                        }
                    },
                    visit = { get(path = "/products/123", headers = inertiaVisit) },
                )

                Then("the dotted prop is unpacked into auth.user, and its own dotted keys stay as they are") {
                    response.page.at("/props/auth") shouldBe
                        json("""{"user":{"name":"Jonathan Reinink","can":{"do.stuff":true}}}""")
                }

                Then("the dotted key is not sent as a prop of its own") {
                    response.page.at("/props") shouldNotContainKey "auth.user.can"
                }
            }
        }

        Given("a page whose nested auth holds a dotted key user.can next to user") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/products/123") { request ->
                            request.inertia(component = "User/Edit") {
                                put(
                                    key = "auth",
                                    value = props {
                                        put(key = "user.can", value = mapOf("do.stuff" to true))
                                        put(key = "user", value = mapOf("name" to "Jonathan Reinink"))
                                    },
                                )
                            }
                        }
                    },
                    visit = { get(path = "/products/123", headers = inertiaVisit) },
                )

                Then("only top-level dotted keys are unpacked, so user.can stays a key of auth") {
                    response.page.at("/props/auth") shouldBe
                        json("""{"user.can":{"do.stuff":true},"user":{"name":"Jonathan Reinink"}}""")
                }
            }
        }

        Given(
            "a page that preserves big integers, clears and encrypts the history, flashes and preserves the fragment",
        ) {
            When("a browser visits it for the first time") {
                val response = userEditPage(
                    beforeRendering = {
                        inertiaPreserveBigIntegers()
                        inertiaClearHistory()
                        inertiaEncryptHistory()
                        inertiaFlash(key = "message", value = "Saved")
                        inertiaPreserveFragment()
                    },
                ) { put(key = "foo", value = once { "bar" }) }

                Then("the HTML holds every flag after the metadata, in Laravel's order") {
                    response.body shouldBe
                        """<script data-page="app" type="application/json">""" +
                        """{"component":"User\/Edit","props":{"errors":{},"foo":"bar"},""" +
                        """"url":"\/user\/123","version":"123","sharedProps":["errors"],""" +
                        """"onceProps":{"foo":{"prop":"foo","expiresAt":null}},""" +
                        """"preserveBigIntegers":true,"clearHistory":true,"encryptHistory":true,""" +
                        """"flash":{"message":"Saved"},"preserveFragment":true}""" +
                        """</script><div id="app"></div>"""
                }
            }
        }

        Given("an app whose asset version comes from a function") {
            When("Inertia visits a page with that version") {
                val version = "f445bd0a2c393a5af14fc677f59980a9"
                val response = inertiaApp(
                    config = InertiaConfig(rootView = bodyOnlyRootView, version = { version }),
                    routes = router { GET("/") { request -> request.inertia(component = "User/Edit") } },
                    visit = { get(path = "/", headers = inertiaVisit + ("X-Inertia-Version" to version)) },
                )

                Then("it answers the page") {
                    response.status shouldBe HttpStatus.OK
                    response.page.at("/component") shouldBe StringNode.valueOf("User/Edit")
                }
            }
        }

        Given("a page with props of its own and nothing shared") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertia(component = "User/Edit") {
                                put(key = "user", value = User(name = "Jonathan"))
                            }
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("only errors is listed as shared") {
                    response.page.at("/props/user") shouldBe json("""{"name":"Jonathan"}""")
                    response.page.at("/sharedProps") shouldBe json("""["errors"]""")
                }
            }
        }
    })

private const val POLISH_PANGRAM = "Zażółć gęślą jaźń"

@Controller
private class EditsUserController {
    @GetMapping("/user/123")
    fun edit(request: HttpServletRequest): ResponseEntity<ByteArray> = request.inertia(component = "User/Edit") {
        put(key = "user", value = User(name = "Jonathan"))
        put(key = "pangram", value = POLISH_PANGRAM)
    }
}

class NoteSummary(val tags: List<String> = emptyList(), val archivedAt: String? = null)

private fun loadNoteTitles(): List<String> = listOf("Groceries")

private fun loadUser(): User = User(name = "Ada")
