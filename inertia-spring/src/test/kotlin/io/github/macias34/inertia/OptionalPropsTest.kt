package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.web.servlet.function.router
import tools.jackson.databind.node.StringNode
import kotlin.time.Duration.Companion.seconds

class OptionalPropsTest :
    BehaviorSpec({
        Given("a page with an optional value") {
            When("a partial reload asks for it") {
                val page = pageOnPartialReload(only = "optional") {
                    put(key = "optional", value = optional { "An optional value" })
                }

                Then("the value is loaded") {
                    page.at("/props/optional") shouldBe StringNode.valueOf("An optional value")
                }
            }
        }

        Given("a page that puts an optional prop whose lambda returns nested props") {
            When("a browser visits it") {
                val refusal = refusalWhenPutting {
                    put(key = "permissions", value = optional { props { put(key = "admin", value = true) } })
                }

                Then("putting the prop fails with a message that names its key") {
                    refusal shouldBe StringNode.valueOf(
                        "The Inertia prop permissions cannot be put: the lambda of optional { } returns a Prop. " +
                            "Return a serializable value from it, or put the Prop itself.",
                    )
                }
            }
        }

        Given("an optional value that is loaded once, kept as custom-key and expiring in 60 seconds, at noon") {
            When("a browser visits it") {
                val page = pageOnFirstVisitAtNoon {
                    put(key = "foo", value = optional { "value" }.once().onceKey("custom-key").expiresIn(60.seconds))
                }

                Then("the value is not sent") {
                    page.at("/props") shouldNotContainKey "foo"
                }

                Then("the value is listed as loaded once under custom-key, expiring a minute after noon") {
                    page.at("/onceProps") shouldBe json("""{"custom-key":{"prop":"foo","expiresAt":1796558460000}}""")
                }
            }
        }

        Given("a page whose auth holds an optional user, a refresh token and a token, next to shared flash") {
            fun authAndShared(headers: Map<String, String>) = inertiaApp(
                routes = router {
                    GET("/user/123") { request ->
                        request.inertia(component = "User/Edit") {
                            put(
                                key = "auth",
                                value = props {
                                    put(
                                        key = "user",
                                        value = optional {
                                            mapOf("name" to "Jonathan Reinink", "email" to "jonathan@example.com")
                                        },
                                    )
                                    put(key = "refresh_token", value = "value")
                                    put(key = "token", value = "value")
                                },
                            )
                            put(key = "shared", value = props { put(key = "flash", value = "value") })
                        }
                    }
                },
                visit = { get(path = "/user/123", headers = headers) },
            )

            When("a partial reload asks for auth.user and auth.refresh_token") {
                val response = authAndShared(
                    partialReload(component = "User/Edit", only = "auth.user,auth.refresh_token"),
                )

                Then("auth holds the loaded user and the refresh token, without the token") {
                    response.page.at("/props/auth") shouldBe json(
                        """{"user":{"name":"Jonathan Reinink","email":"jonathan@example.com"},""" +
                            """"refresh_token":"value"}""",
                    )
                }

                Then("shared is left out") {
                    response.page.at("/props") shouldNotContainKey "shared"
                }
            }

            When("a partial reload asks for auth except auth.user") {
                val response = authAndShared(
                    partialReload(component = "User/Edit", only = "auth", except = "auth.user"),
                )

                Then("auth holds the refresh token and the token, without the user") {
                    response.page.at("/props/auth") shouldBe json("""{"refresh_token":"value","token":"value"}""")
                }

                Then("shared is left out") {
                    response.page.at("/props") shouldNotContainKey "shared"
                }
            }
        }

        Given("a page with no users and an optional value") {
            fun usersAndOptional(headers: Map<String, String>) = inertiaApp(
                routes = router {
                    GET("/users") { request ->
                        request.inertia(component = "Users") {
                            put(key = "users", value = emptyList<User>())
                            put(key = "optional", value = optional { "An optional value" })
                        }
                    }
                },
                visit = { get(path = "/users", headers = headers) },
            )

            When("Inertia visits it") {
                val response = usersAndOptional(inertiaVisit)

                Then("the page holds the users but not the optional value") {
                    response.page.at("/props") shouldBe json("""{"errors":{},"users":[]}""")
                }
            }

            When("a partial reload asks for the optional value") {
                val response = usersAndOptional(partialReload(component = "Users", only = "optional"))

                Then("the page holds the loaded optional value but not the users") {
                    response.page.at("/props") shouldBe json("""{"errors":{},"optional":"An optional value"}""")
                }
            }
        }
    })
