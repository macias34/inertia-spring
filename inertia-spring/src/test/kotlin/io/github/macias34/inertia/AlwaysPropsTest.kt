package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.web.servlet.function.router
import tools.jackson.databind.node.StringNode

class AlwaysPropsTest :
    BehaviorSpec({
        Given("a page with a value that is always sent and loaded lazily") {
            When("a partial reload asks for another prop") {
                val page = pageOnPartialReload(only = "other") {
                    put(key = "always", value = always { "An always value" })
                }

                Then("the value is loaded") {
                    page.at("/props/always") shouldBe StringNode.valueOf("An always value")
                }
            }
        }

        Given("a page with a plain value that is always sent") {
            When("a partial reload asks for another prop") {
                val page = pageOnPartialReload(only = "other") {
                    put(key = "always", value = always("An always value"))
                }

                Then("the value is sent") {
                    page.at("/props/always") shouldBe StringNode.valueOf("An always value")
                }
            }
        }

        Given("a page with a value that is always sent and loaded by a function") {
            When("a partial reload asks for another prop") {
                val page = pageOnPartialReload(only = "other") {
                    put(key = "always", value = always(::loadAnAlwaysValue))
                }

                Then("the value is loaded by the function") {
                    page.at("/props/always") shouldBe StringNode.valueOf("An always value")
                }
            }
        }

        Given("a page whose auth, with a user and optional permissions, is always sent") {
            val alwaysAuth: PropsBuilder.() -> Unit = {
                put(
                    key = "auth",
                    value = always(
                        props {
                            put(key = "user", value = "Jonathan")
                            put(key = "permissions", value = optional { listOf("admin") })
                        },
                    ),
                )
            }

            When("a browser visits it") {
                val page = pageOnFirstVisit(alwaysAuth)

                Then("auth holds the user without the optional permissions") {
                    page.at("/props/auth") shouldBe json("""{"user":"Jonathan"}""")
                }
            }

            When("a partial reload asks for another prop") {
                val page = pageOnPartialReload(only = "other", props = alwaysAuth)

                Then("auth is sent whole, with the permissions loaded") {
                    page.at("/props/auth") shouldBe json("""{"user":"Jonathan","permissions":["admin"]}""")
                }
            }
        }

        Given("a page with a lazily loaded value that is marked as always sent") {
            When("a partial reload asks for another prop") {
                val page = pageOnPartialReload(only = "other") {
                    put(key = "always", value = always(lazy { "An always value" }))
                }

                Then("the value is loaded") {
                    page.at("/props/always") shouldBe StringNode.valueOf("An always value")
                }
            }
        }

        Given("a page that puts an always prop whose lambda returns nested props") {
            When("a browser visits it") {
                val refusal = refusalWhenPutting {
                    put(key = "auth", value = always { props { put(key = "user", value = "Jonathan") } })
                }

                Then("putting the prop fails with a message that names its key") {
                    refusal shouldBe StringNode.valueOf(
                        "The Inertia prop auth cannot be put: the lambda of always { } returns a Prop. " +
                            "Return a serializable value from it, or put the Prop itself.",
                    )
                }
            }
        }

        Given("a page with an optional user, data and errors that are always sent") {
            When("a partial reload asks for the data") {
                val response = inertiaApp(
                    routes = router {
                        GET("/user/123") { request ->
                            request.inertia(component = "User/Edit") {
                                put(
                                    key = "user",
                                    value = optional {
                                        mapOf("name" to "Jonathan Reinink", "email" to "jonathan@example.com")
                                    },
                                )
                                put(key = "data", value = mapOf("name" to "Taylor Otwell"))
                                put(key = "errors", value = always { mapOf("name" to "The email field is required.") })
                            }
                        }
                    },
                    visit = {
                        get(path = "/user/123", headers = partialReload(component = "User/Edit", only = "data"))
                    },
                )

                Then("the page holds the data and the errors, but not the user") {
                    response.page.at("/props") shouldBe json(
                        """{"errors":{"name":"The email field is required."},"data":{"name":"Taylor Otwell"}}""",
                    )
                }
            }
        }
    })

private fun loadAnAlwaysValue(): String = "An always value"
