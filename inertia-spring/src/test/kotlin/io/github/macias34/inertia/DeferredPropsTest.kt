package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.web.servlet.function.router
import tools.jackson.databind.node.StringNode
import kotlin.time.Duration.Companion.seconds

class DeferredPropsTest :
    BehaviorSpec({
        Given("a page with a deferred value in the default group") {
            val deferredValue: PropsBuilder.() -> Unit = {
                put(key = "foo", value = deferred { "A deferred value" })
            }

            When("a browser visits it") {
                val page = pageOnFirstVisit(deferredValue)

                Then("the value is not sent") {
                    page.at("/props") shouldNotContainKey "foo"
                }

                Then("the value is listed in the default group") {
                    page.at("/deferredProps") shouldBe json("""{"default":["foo"]}""")
                }
            }

            When("a partial reload asks for it") {
                val page = pageOnPartialReload(only = "foo", props = deferredValue)

                Then("the value is loaded") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("A deferred value")
                }
            }
        }

        Given("a page with a deferred value that is merged") {
            When("a partial reload asks for it") {
                val page = pageOnPartialReload(only = "foo") {
                    put(key = "foo", value = deferred { "A deferred value" }.merge())
                }

                Then("the value is loaded") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("A deferred value")
                }

                Then("the value is appended") {
                    page.at("/mergeProps") shouldBe json("""["foo"]""")
                }
            }
        }

        Given("a page with a deferred value in the foo group") {
            When("a browser visits it") {
                val page = pageOnFirstVisit { put(key = "bar", value = deferred(group = "foo") { "A deferred value" }) }

                Then("the value is listed in the foo group") {
                    page.at("/deferredProps") shouldBe json("""{"foo":["bar"]}""")
                }
            }
        }

        Given("a page with rescued deferred stats that fail to load") {
            When("a partial reload asks for the stats") {
                val page = pageOnPartialReload(only = "stats") {
                    put(key = "stats", value = deferred<Int> { error("Failed to resolve stats") }.rescue())
                }

                Then("the page is sent without the stats") {
                    page.at("/props") shouldBe json("""{"errors":{}}""")
                }

                Then("the stats are listed as rescued") {
                    page.at("/rescuedProps") shouldBe json("""["stats"]""")
                }
            }
        }

        Given("a page with deferred stats that fail to load and are not rescued") {
            When("a partial reload asks for the stats") {
                val failure = runCatching {
                    testComponentPage(headers = partialReload(component = COMPONENT, only = "stats")) {
                        put(key = "stats", value = deferred<Int> { error("Failed to resolve stats") })
                    }
                }.exceptionOrNull()

                Then("the request fails with 500") {
                    failure?.cause?.message shouldBe "Failed to resolve stats"
                }
            }
        }

        Given("a page that puts a deferred prop whose lambda returns nested props") {
            When("a browser visits it") {
                val refusal = refusalWhenPutting {
                    put(key = "stats", value = deferred { props { put(key = "total", value = 3) } })
                }

                Then("putting the prop fails with a message that names its key") {
                    refusal shouldBe StringNode.valueOf(
                        "The Inertia prop stats cannot be put: the lambda of deferred { } returns a Prop. " +
                            "Return a serializable value from it, or put the Prop itself.",
                    )
                }
            }
        }

        Given("a deferred value kept as custom-key and expiring in 60 seconds, at noon") {
            When("a browser visits it") {
                val page = pageOnFirstVisitAtNoon {
                    put(key = "foo", value = deferred { "value" }.onceKey("custom-key").expiresIn(60.seconds))
                }

                Then("the value is listed in the default group") {
                    page.at("/deferredProps") shouldBe json("""{"default":["foo"]}""")
                }

                Then("the value is listed as loaded once under custom-key, expiring a minute after noon") {
                    page.at("/onceProps") shouldBe json("""{"custom-key":{"prop":"foo","expiresAt":1796558460000}}""")
                }
            }
        }

        Given("a page with a user and a deferred foo, on asset version 123") {
            When("a browser visits it for the first time") {
                val response = inertiaApp(
                    config = InertiaConfig(rootView = bodyOnlyRootView, version = { "123" }),
                    routes = router {
                        GET("/user/123") { request ->
                            request.inertia(component = "User/Edit") {
                                put(key = "user", value = User(name = "Jonathan"))
                                put(key = "foo", value = deferred(group = "default") { "bar" })
                            }
                        }
                    },
                    visit = { get("/user/123") },
                )

                Then("the HTML holds the page without foo, and foo listed in the default group") {
                    response.body shouldBe
                        """<script data-page="app" type="application/json">""" +
                        """{"component":"User\/Edit","props":{"errors":{},"user":{"name":"Jonathan"}},""" +
                        """"url":"\/user\/123","version":"123","sharedProps":["errors"],""" +
                        """"deferredProps":{"default":["foo"]}}""" +
                        """</script><div id="app"></div>"""
                }
            }
        }

        Given("a page with a user, deferred foo and bar in the default group and a deferred baz in the custom group") {
            When("a browser visits it for the first time") {
                val response = inertiaApp(
                    config = InertiaConfig(rootView = bodyOnlyRootView, version = { "123" }),
                    routes = router {
                        GET("/user/123") { request ->
                            request.inertia(component = "User/Edit") {
                                put(key = "user", value = User(name = "Jonathan"))
                                put(key = "foo", value = deferred(group = "default") { "foo value" })
                                put(key = "bar", value = deferred(group = "default") { "bar value" })
                                put(key = "baz", value = deferred(group = "custom") { "baz value" })
                            }
                        }
                    },
                    visit = { get("/user/123") },
                )

                Then("the HTML holds the page with the deferred props listed by group, in order") {
                    response.body shouldBe
                        """<script data-page="app" type="application/json">""" +
                        """{"component":"User\/Edit","props":{"errors":{},"user":{"name":"Jonathan"}},""" +
                        """"url":"\/user\/123","version":"123","sharedProps":["errors"],""" +
                        """"deferredProps":{"default":["foo","bar"],"custom":["baz"]}}""" +
                        """</script><div id="app"></div>"""
                }
            }
        }

        Given("a page with a user and deferred results") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/user/123") { request ->
                            request.inertia(component = "User/Edit") {
                                put(key = "user", value = User(name = "Jonathan"))
                                put(key = "results", value = deferred { mapOf("data" to listOf("item1", "item2")) })
                            }
                        }
                    },
                    visit = { get(path = "/user/123", headers = inertiaVisit) },
                )

                Then("the page holds the user but not the results") {
                    response.page.at("/props") shouldBe json("""{"errors":{},"user":{"name":"Jonathan"}}""")
                }

                Then("the results are listed in the default group") {
                    response.page.at("/deferredProps") shouldBe json("""{"default":["results"]}""")
                }
            }
        }

        Given("a page with no users and a deferred value that loads a serializable class") {
            When("a partial reload asks for the deferred value") {
                val response = inertiaApp(
                    routes = router {
                        GET("/users") { request ->
                            request.inertia(component = "Users") {
                                put(key = "users", value = emptyList<User>())
                                put(key = "defer", value = deferred { Foo(foo = "bar") })
                            }
                        }
                    },
                    visit = { get(path = "/users", headers = partialReload(component = "Users", only = "defer")) },
                )

                Then("the page holds the loaded value but not the users") {
                    response.page.at("/props") shouldBe json("""{"errors":{},"defer":{"foo":"bar"}}""")
                }
            }
        }
    })

class Foo(val foo: String)
