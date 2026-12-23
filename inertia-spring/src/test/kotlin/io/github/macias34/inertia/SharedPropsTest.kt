package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.web.servlet.function.router
import tools.jackson.databind.node.StringNode
import kotlin.time.Duration.Companion.seconds

class SharedPropsTest :
    BehaviorSpec({
        Given("a route that shares foo") {
            When("Inertia visits its page") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertiaShare { put(key = "foo", value = "bar") }
                            request.inertia(component = "User/Edit")
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("the page has foo among its props") {
                    response.page.at("/props/foo") shouldBe StringNode.valueOf("bar")
                }
            }
        }

        Given("a route that shares a user it loads with a function") {
            When("Inertia visits its page") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertiaShare { put(key = "user", value = loadSharedUser()) }
                            request.inertia(component = "User/Edit")
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("the page has the loaded user among its props") {
                    response.page.at("/props/user") shouldBe json("""{"name":"Ada"}""")
                }
            }
        }

        Given("a route that shares a user under auth.user, and a page prop under auth.user.can.create_group") {
            When("Inertia visits the page") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertiaShare { put(key = "auth.user", value = mapOf("name" to "Jonathan")) }
                            request.inertia(component = "User/Edit") {
                                put(key = "auth.user.can.create_group", value = false)
                            }
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("the page prop is merged into the shared user") {
                    response.page.at("/props/auth") shouldBe
                        json("""{"user":{"name":"Jonathan","can":{"create_group":false}}}""")
                }
            }
        }

        Given("an app that shares the query of each request") {
            When("Inertia visits a page with ?foo=bar") {
                val response = inertiaApp(
                    config = InertiaConfig(
                        rootView = bodyOnlyRootView,
                        share = { request -> put(key = "query", value = mapOf("foo" to request.getParameter("foo"))) },
                    ),
                    routes = router { GET("/") { request -> request.inertia(component = "User/Edit") } },
                    visit = { get(path = "/?foo=bar", headers = inertiaVisit) },
                )

                Then("the page has the query among its props") {
                    response.page.at("/props/query") shouldBe json("""{"foo":"bar"}""")
                }
            }
        }

        Given(
            "an app that shares a lazily loaded user under auth.user, and a page prop under auth.user.can.create_group",
        ) {
            When("Inertia visits the page") {
                val response = inertiaApp(
                    config = InertiaConfig(
                        rootView = bodyOnlyRootView,
                        share = { put(key = "auth.user", value = lazy { mapOf("name" to "Jonathan") }) },
                    ),
                    routes = router {
                        GET("/") { request ->
                            request.inertia(component = "User/Edit") {
                                put(key = "auth.user.can.create_group", value = false)
                            }
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("the page prop is merged into the loaded user") {
                    response.page.at("/props/auth") shouldBe
                        json("""{"user":{"name":"Jonathan","can":{"create_group":false}}}""")
                }
            }
        }

        Given("a route that shares a lazily loaded prop") {
            When("Inertia visits the page") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertiaShare { put(key = "permissions", value = lazy { mapOf("admin" to true) }) }
                            request.inertia(component = "User/Edit")
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("the page has the loaded prop") {
                    response.page.at("/props/permissions") shouldBe json("""{"admin":true}""")
                }
            }
        }

        Given("an app that shares foo and title, a route that shares bar and title, and a page with foo") {
            When("Inertia visits the page") {
                val response = inertiaApp(
                    config = InertiaConfig(
                        rootView = bodyOnlyRootView,
                        share = {
                            put(key = "foo", value = "from the app")
                            put(key = "title", value = "from the app")
                        },
                    ),
                    routes = router {
                        GET("/") { request ->
                            request.inertiaShare { put(key = "bar", value = "from the route") }
                            request.inertiaShare { put(key = "title", value = "from the route") }
                            request.inertia(component = "User/Edit") { put(key = "foo", value = "from the page") }
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("the page wins over what is shared, and the route wins over the app") {
                    response.page.at("/props") shouldBe
                        json("""{"errors":{},"foo":"from the page","title":"from the route","bar":"from the route"}""")
                }
            }
        }

        Given("a route that shares app_name") {
            When("Inertia visits its page") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertiaShare { put(key = "app_name", value = "My App") }
                            request.inertia(component = "User/Edit")
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("app_name is listed as shared") {
                    response.page.at("/sharedProps") shouldBe json("""["errors","app_name"]""")
                }
            }
        }

        Given("a route that shares auth.user") {
            When("Inertia visits its page") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertiaShare { put(key = "auth.user", value = mapOf("name" to "Jonathan")) }
                            request.inertia(component = "User/Edit")
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("its top-level key auth is listed as shared") {
                    response.page.at("/sharedProps") shouldBe json("""["errors","auth"]""")
                }
            }
        }

        Given("a route that shares auth, and a page with an auth of its own") {
            When("Inertia visits the page") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertiaShare { put(key = "auth", value = mapOf("user" to null as User?)) }
                            request.inertia(component = "User/Edit") {
                                put(key = "auth", value = mapOf("user" to User(name = "Jonathan")))
                            }
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("the page's auth wins, and auth is still listed as shared") {
                    response.page.at("/props/auth") shouldBe json("""{"user":{"name":"Jonathan"}}""")
                    response.page.at("/sharedProps") shouldBe json("""["errors","auth"]""")
                }
            }
        }

        Given("a route that shares app_name and locale") {
            When("Inertia visits its page") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertiaShare { put(key = "app_name", value = "My App") }
                            request.inertiaShare { put(key = "locale", value = "en") }
                            request.inertia(component = "User/Edit")
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("both are listed as shared, in the order they were shared") {
                    response.page.at("/sharedProps") shouldBe json("""["errors","app_name","locale"]""")
                }
            }
        }

        Given("an app that shares flash and auth lazily") {
            When("Inertia visits a page") {
                val response = inertiaApp(
                    config = InertiaConfig(
                        rootView = bodyOnlyRootView,
                        share = {
                            put(key = "flash", value = lazy { mapOf("message" to "Hello") })
                            put(key = "auth", value = lazy { mapOf("user" to User(name = "Jonathan")) })
                        },
                    ),
                    routes = router { GET("/") { request -> request.inertia(component = "User/Edit") } },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("both are listed as shared") {
                    response.page.at("/sharedProps") shouldBe json("""["errors","flash","auth"]""")
                }
            }
        }

        Given("a route that shares settings that are loaded once") {
            When("Inertia visits its page") {
                val page = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertiaShare { put(key = "settings", value = once { mapOf("theme" to "dark") }) }
                            request.inertia(component = "User/Edit")
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                ).page

                Then("the page holds the settings") {
                    page.at("/props/settings") shouldBe json("""{"theme":"dark"}""")
                }

                Then("the settings are listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"settings":{"prop":"settings","expiresAt":null}}""")
                }
            }
        }

        Given("a route that shares settings loaded once, kept as app-settings and expiring in 60 seconds, at noon") {
            When("Inertia visits its page") {
                val page = inertiaApp(
                    config = InertiaConfig(rootView = bodyOnlyRootView, clock = clockStoppedAt(noon)),
                    routes = router {
                        GET("/") { request ->
                            request.inertiaShare {
                                put(
                                    key = "settings",
                                    value = once {
                                        mapOf("theme" to "dark")
                                    }.onceKey("app-settings").expiresIn(60.seconds),
                                )
                            }
                            request.inertia(component = "User/Edit")
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                ).page

                Then("the settings are listed under app-settings, expiring a minute after noon") {
                    page.at("/onceProps") shouldBe
                        json("""{"app-settings":{"prop":"settings","expiresAt":1796558460000}}""")
                }
            }
        }

        Given("a route that shares permissions loaded once") {
            fun permissionsPage(headers: Map<String, String>) = inertiaApp(
                routes = router {
                    GET("/") { request ->
                        request.inertiaShare { put(key = "permissions", value = once { mapOf("admin" to true) }) }
                        request.inertia(component = "User/Edit")
                    }
                },
                visit = { get(path = "/", headers = headers) },
            ).page

            When("Inertia visits its page") {
                val page = permissionsPage(inertiaVisit)

                Then("the page holds the permissions") {
                    page.at("/props/permissions") shouldBe json("""{"admin":true}""")
                }

                Then("the permissions are listed as shared") {
                    page.at("/sharedProps") shouldBe json("""["errors","permissions"]""")
                }
            }

            When("Inertia visits its page and the client already holds the permissions") {
                val page = permissionsPage(inertiaVisit + holdingOnceProps("permissions"))

                Then("the page does not send the permissions again") {
                    page.at("/props") shouldNotContainKey "permissions"
                }

                Then("the permissions are still listed as shared") {
                    page.at("/sharedProps") shouldBe json("""["errors","permissions"]""")
                }

                Then("the permissions are still listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"permissions":{"prop":"permissions","expiresAt":null}}""")
                }
            }
        }

        Given(
            "an app that shares permissions and settings loaded once, the settings kept as app-settings for 60 seconds",
        ) {
            When("Inertia visits a page at noon") {
                val page = inertiaApp(
                    config = InertiaConfig(
                        rootView = bodyOnlyRootView,
                        clock = clockStoppedAt(noon),
                        share = {
                            put(key = "permissions", value = once { mapOf("admin" to true) })
                            put(
                                key = "settings",
                                value = once { mapOf("theme" to "dark") }.onceKey("app-settings").expiresIn(60.seconds),
                            )
                        },
                    ),
                    routes = router { GET("/") { request -> request.inertia(component = "User/Edit") } },
                    visit = { get(path = "/", headers = inertiaVisit) },
                ).page

                Then("the page holds the permissions and the settings") {
                    page.at("/props") shouldBe json(
                        """{"errors":{},"permissions":{"admin":true},"settings":{"theme":"dark"}}""",
                    )
                }

                Then("both are listed as loaded once, the settings under app-settings until a minute after noon") {
                    page.at("/onceProps") shouldBe json(
                        """{"permissions":{"prop":"permissions","expiresAt":null},""" +
                            """"app-settings":{"prop":"settings","expiresAt":1796558460000}}""",
                    )
                }
            }
        }

        Given("an app that shares flash lazily and permissions loaded once") {
            When("Inertia visits a page") {
                val page = inertiaApp(
                    config = InertiaConfig(
                        rootView = bodyOnlyRootView,
                        share = {
                            put(key = "flash", value = lazy { mapOf("message" to "Hello") })
                            put(key = "permissions", value = once { mapOf("admin" to true) })
                        },
                    ),
                    routes = router { GET("/") { request -> request.inertia(component = "User/Edit") } },
                    visit = { get(path = "/", headers = inertiaVisit) },
                ).page

                Then("the page holds both") {
                    page.at("/props") shouldBe json(
                        """{"errors":{},"flash":{"message":"Hello"},"permissions":{"admin":true}}""",
                    )
                }

                Then("only the permissions are listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"permissions":{"prop":"permissions","expiresAt":null}}""")
                }
            }
        }
    })

private fun loadSharedUser(): User = User(name = "Ada")
