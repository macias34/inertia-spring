package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.router
import tools.jackson.databind.node.BooleanNode
import tools.jackson.databind.node.ObjectNode
import tools.jackson.databind.node.StringNode

class HistoryTest :
    BehaviorSpec({
        fun editUserPage(
            config: InertiaConfig = InertiaConfig(rootView = bodyOnlyRootView),
            beforeRendering: ServerRequest.() -> Unit = {},
        ): ObjectNode = inertiaApp(
            config = config,
            routes = router {
                GET("/") { request ->
                    request.beforeRendering()
                    request.inertia(component = "User/Edit")
                }
            },
            visit = { get(path = "/", headers = inertiaVisit) },
        ).page

        Given("a page that says nothing about the history") {
            When("Inertia visits it") {
                val page = editUserPage()

                Then("the page neither encrypts nor clears the history") {
                    page shouldNotContainKey "encryptHistory"
                    page shouldNotContainKey "clearHistory"
                }

                Then("the page does not preserve the fragment") {
                    page shouldNotContainKey "preserveFragment"
                }
            }
        }

        Given("a page that encrypts its history") {
            When("Inertia visits it") {
                val page = editUserPage(beforeRendering = { inertiaEncryptHistory() })

                Then("the page asks the client to encrypt its history") {
                    page.at("/component") shouldBe StringNode.valueOf("User/Edit")
                    page.at("/encryptHistory") shouldBe BooleanNode.TRUE
                }
            }
        }

        Given("routes behind a router filter that encrypts their history") {
            When("Inertia visits a page behind it") {
                val page = inertiaApp(
                    routes = router {
                        before { request -> request.also { it.inertiaEncryptHistory() } }
                        GET("/") { request -> request.inertia(component = "User/Edit") }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                ).page

                Then("the page asks the client to encrypt its history") {
                    page.at("/encryptHistory") shouldBe BooleanNode.TRUE
                }
            }
        }

        Given("an app that encrypts the history of every page") {
            val encryptsEveryPage = InertiaConfig(rootView = bodyOnlyRootView, encryptHistory = true)

            When("Inertia visits a page") {
                val page = editUserPage(config = encryptsEveryPage)

                Then("the page asks the client to encrypt its history") {
                    page.at("/encryptHistory") shouldBe BooleanNode.TRUE
                }
            }

            When("Inertia visits a page that turns the encryption off") {
                val page = editUserPage(
                    config = encryptsEveryPage,
                    beforeRendering = { inertiaEncryptHistory(enabled = false) },
                )

                Then("the page does not encrypt its history") {
                    page shouldNotContainKey "encryptHistory"
                }
            }
        }

        Given("a page that clears the history") {
            When("Inertia visits it") {
                val page = editUserPage(beforeRendering = { inertiaClearHistory() })

                Then("the page asks the client to clear its history") {
                    page.at("/component") shouldBe StringNode.valueOf("User/Edit")
                    page.at("/clearHistory") shouldBe BooleanNode.TRUE
                }
            }
        }

        Given("a page that preserves the fragment") {
            When("Inertia visits it") {
                val page = editUserPage(beforeRendering = { inertiaPreserveFragment() })

                Then("the page asks the client to keep the URL fragment") {
                    page.at("/preserveFragment") shouldBe BooleanNode.TRUE
                }
            }
        }

        Given("a browser that keeps its session, and a page that clears the history") {
            When("Inertia visits it") {
                val page = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertiaClearHistory()
                            request.inertia(component = "User/Edit")
                        }
                    },
                    keepsASession = true,
                    visit = { get(path = "/", headers = inertiaVisit) },
                ).page

                Then("the page asks the client to clear its history") {
                    page.at("/component") shouldBe StringNode.valueOf("User/Edit")
                    page.at("/clearHistory") shouldBe BooleanNode.TRUE
                }
            }
        }

        Given("a browser that keeps its session, and a route that clears the history and redirects to /users") {
            val clearsAndRedirects = router {
                GET("/") { request ->
                    request.inertiaClearHistory()
                    redirectTo("/users")
                }
                GET("/users") { request -> request.inertia(component = "User/Edit") }
            }

            When("Inertia visits it, and the browser follows to /users") {
                val response = inertiaApp(routes = clearsAndRedirects, keepsASession = true) {
                    get(path = "/", headers = inertiaVisit)
                    get(path = "/users")
                }

                Then("the page at /users asks the client to clear its history") {
                    response.body shouldBe """<script data-page="app" type="application/json">""" +
                        """{"component":"User\/Edit","props":{"errors":{}},"url":"\/users","version":"",""" +
                        """"sharedProps":["errors"],"clearHistory":true}</script><div id="app"></div>"""
                }
            }

            When("Inertia visits it, follows to /users, and visits /users again") {
                val page = inertiaApp(routes = clearsAndRedirects, keepsASession = true) {
                    get(path = "/", headers = inertiaVisit)
                    get(path = "/users", headers = inertiaVisit)
                    get(path = "/users", headers = inertiaVisit)
                }.page

                Then("the second visit does not clear the history again") {
                    page shouldNotContainKey "clearHistory"
                }
            }
        }

        Given("a browser that keeps its session, and a route that preserves the fragment and redirects to /users") {
            When("a browser visits it, then Inertia visits /users") {
                val page = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertiaPreserveFragment()
                            redirectTo("/users")
                        }
                        GET("/users") { request -> request.inertia(component = "User/Edit") }
                    },
                    keepsASession = true,
                ) {
                    get(path = "/")
                    get(path = "/users", headers = inertiaVisit)
                }.page

                Then("the page at /users asks the client to keep the URL fragment") {
                    page.at("/preserveFragment") shouldBe BooleanNode.TRUE
                }
            }
        }
    })
