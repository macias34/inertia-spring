package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.web.servlet.function.router
import tools.jackson.databind.node.StringNode

class PartialReloadTest :
    BehaviorSpec({
        Given("a page with users and organizations, both loaded lazily") {
            fun usersAndOrganizations(headers: Map<String, String>) = inertiaApp(
                routes = router {
                    GET("/users") { request ->
                        request.inertia(component = "User/Index") {
                            put(key = "users", value = lazy { listOf(User(name = "Jonathan")) })
                            put(key = "organizations", value = lazy { listOf(User(name = "Inertia")) })
                        }
                    }
                },
                visit = { get(path = "/users", headers = headers) },
            )

            When("Inertia visits it") {
                val response = usersAndOrganizations(inertiaVisit)

                Then("the page holds both") {
                    response.page.at("/props/users") shouldBe json("""[{"name":"Jonathan"}]""")
                    response.page.at("/props/organizations") shouldBe json("""[{"name":"Inertia"}]""")
                }
            }

            When("a partial reload asks for the users") {
                val response = usersAndOrganizations(partialReload(component = "User/Index", only = "users"))

                Then("the page holds the users but not the organizations") {
                    response.page.at("/props") shouldBe json("""{"errors":{},"users":[{"name":"Jonathan"}]}""")
                }
            }
        }

        Given("a page with a user and a partial") {
            fun userAndPartial(headers: Map<String, String>) = inertiaApp(
                routes = router {
                    GET("/user/123") { request ->
                        request.inertia(component = "User/Edit") {
                            put(key = "user", value = User(name = "Jonathan"))
                            put(key = "partial", value = "partial-data")
                        }
                    }
                },
                visit = { get(path = "/user/123", headers = headers) },
            )

            When("a partial reload asks for the partial") {
                val response = userAndPartial(partialReload(component = "User/Edit", only = "partial"))

                Then("the page holds the partial and the errors that are always sent") {
                    response.page.at("/props") shouldBe json("""{"errors":{},"partial":"partial-data"}""")
                }

                Then("the page still names the component, the url and the asset version") {
                    response.page.at("/component") shouldBe StringNode.valueOf("User/Edit")
                    response.page.at("/url") shouldBe StringNode.valueOf("/user/123")
                    response.page.at("/version") shouldBe StringNode.valueOf("")
                }
            }

            When("a partial reload asks for everything except the user") {
                val response = userAndPartial(partialReload(component = "User/Edit", except = "user"))

                Then("the page holds the partial and the errors, but not the user") {
                    response.page.at("/props") shouldBe json("""{"errors":{},"partial":"partial-data"}""")
                }
            }
        }
    })
