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
    })
