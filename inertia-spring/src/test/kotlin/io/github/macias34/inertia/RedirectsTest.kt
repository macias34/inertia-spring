package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.servlet.function.router

class RedirectsTest :
    BehaviorSpec({
        Given("a route that sends the visitor to an external page") {
            val toExternalPage = router {
                GET("/checkout") { request -> request.inertiaLocation("https://inertiajs.com") }
            }

            When("Inertia visits it") {
                val response = inertiaApp(
                    routes = toExternalPage,
                    visit = { get(path = "/checkout", headers = inertiaVisit) },
                )

                Then("it answers 409 with the page in X-Inertia-Location, so the client leaves the app") {
                    response.status shouldBe HttpStatus.CONFLICT
                    response.header("X-Inertia-Location") shouldBe "https://inertiajs.com"
                    response.body shouldBe ""
                }
            }

            When("a browser visits it") {
                val response = inertiaApp(routes = toExternalPage, visit = { get(path = "/checkout") })

                Then("it redirects with 302") {
                    response.status shouldBe HttpStatus.FOUND
                    response.header(HttpHeaders.LOCATION) shouldBe "https://inertiajs.com"
                }
            }
        }

        Given("a controller that sends the visitor to an external page") {
            When("Inertia visits it") {
                val response = inertiaApp(
                    controllers = listOf(SendsToCheckoutController()),
                    visit = { get(path = "/checkout", headers = inertiaVisit) },
                )

                Then("it answers 409 with the page in X-Inertia-Location, so the client leaves the app") {
                    response.status shouldBe HttpStatus.CONFLICT
                    response.header("X-Inertia-Location") shouldBe "https://inertiajs.com"
                    response.body shouldBe ""
                }
            }

            When("a browser visits it") {
                val response = inertiaApp(
                    controllers = listOf(SendsToCheckoutController()),
                    visit = { get(path = "/checkout") },
                )

                Then("it redirects with 302") {
                    response.status shouldBe HttpStatus.FOUND
                    response.header(HttpHeaders.LOCATION) shouldBe "https://inertiajs.com"
                }
            }
        }

        Given("a route that sends the visitor to /foo") {
            When("a browser visits it") {
                val response = inertiaApp(
                    routes = router { GET("/") { request -> request.inertiaLocation("/foo") } },
                    visit = { get(path = "/") },
                )

                Then("it redirects to /foo unchanged") {
                    response.status shouldBe HttpStatus.FOUND
                    response.header(HttpHeaders.LOCATION) shouldBe "/foo"
                }
            }
        }

        Given("a route that sends the visitor back") {
            val sendsBack = router {
                GET("/initial") { request -> request.inertia(component = "Initial") }
                POST("/back") { request -> request.redirectBack() }
            }

            When("Inertia posts to it from /users") {
                val response = inertiaApp(routes = sendsBack, keepsASession = true) {
                    get(path = "/initial")
                    post(path = "/back", headers = inertiaVisit + (HttpHeaders.REFERER to "http://localhost/users"))
                }

                Then("it redirects to /users, where the visitor came from") {
                    response.status shouldBe HttpStatus.SEE_OTHER
                    response.header(HttpHeaders.LOCATION) shouldBe "http://localhost/users"
                }
            }

            When("Inertia posts to it without a Referer, in a session whose previous URL is /initial") {
                val response = inertiaApp(routes = sendsBack, keepsASession = true) {
                    get(path = "/initial")
                    post(path = "/back", headers = inertiaVisit)
                }

                Then("it redirects to /initial") {
                    response.status shouldBe HttpStatus.SEE_OTHER
                    response.header(HttpHeaders.LOCATION) shouldBe "http://localhost/initial"
                }
            }

            When("Inertia posts to it without a Referer, in a session without a previous URL") {
                val response = inertiaApp(routes = sendsBack, keepsASession = true) {
                    post(path = "/back", headers = inertiaVisit)
                }

                Then("it redirects to the start page") {
                    response.status shouldBe HttpStatus.SEE_OTHER
                    response.header(HttpHeaders.LOCATION) shouldBe "/"
                }
            }

            When("Inertia posts to it from another site, in a browser without a session") {
                val response = inertiaApp(routes = sendsBack) {
                    post(path = "/back", headers = inertiaVisit + (HttpHeaders.REFERER to "http://evil.example/users"))
                }

                Then("it redirects to the start page") {
                    response.status shouldBe HttpStatus.SEE_OTHER
                    response.header(HttpHeaders.LOCATION) shouldBe "/"
                }
            }
        }

        Given("a controller that sends the visitor back") {
            When("Inertia posts to it from /users") {
                val response = inertiaApp(controllers = listOf(SendsBackController()), keepsASession = true) {
                    post(path = "/back", headers = inertiaVisit + (HttpHeaders.REFERER to "http://localhost/users"))
                }

                Then("it redirects to /users, where the visitor came from") {
                    response.status shouldBe HttpStatus.SEE_OTHER
                    response.header(HttpHeaders.LOCATION) shouldBe "http://localhost/users"
                }
            }
        }

        Given("a route on example.com that sends the visitor back, in a session whose previous URL is /initial") {
            fun locationAfterPostingFrom(referer: String): String? = inertiaApp(
                routes = router {
                    GET("/initial") { request -> request.inertia(component = "Initial") }
                    POST("/back") { request -> request.redirectBack() }
                },
                keepsASession = true,
            ) {
                val onExampleCom = mapOf(HttpHeaders.HOST to "example.com")
                get(path = "/initial", headers = onExampleCom)
                post(path = "/back", headers = inertiaVisit + onExampleCom + (HttpHeaders.REFERER to referer))
            }.header(HttpHeaders.LOCATION)

            When("Inertia posts to it from http://example.com/users") {
                val location = locationAfterPostingFrom("http://example.com/users")

                Then("it redirects to /users, where the visitor came from") {
                    location shouldBe "http://example.com/users"
                }
            }

            listOf(
                "another site" to "http://evil.example/users",
                "another scheme" to "https://example.com/users",
                "another port" to "http://example.com:8080/users",
                "a host that only starts like this one" to "http://example.com.evil.com/",
                "a host that only starts like this one, over https" to "https://example.com.evil.com/",
                "another host behind the user name example.com" to "http://example.com@evil.com/",
                "another host behind the user name example.com, over https" to "https://example.com@evil.com/",
            ).forEach { (elsewhere, referer) ->
                When("Inertia posts to it from $elsewhere: $referer") {
                    val location = locationAfterPostingFrom(referer)

                    Then("it redirects to /initial, the last page the visitor loaded on this site") {
                        location shouldBe "http://example.com/initial"
                    }
                }
            }
        }

        Given("an app that stores the previous URL, with a session whose previous URL is /initial") {
            fun previousUrlAfter(storePreviousUrl: Boolean = true, visit: Visitor.() -> Unit): String? = inertiaApp(
                config = InertiaConfig(rootView = bodyOnlyRootView, storePreviousUrl = storePreviousUrl),
                routes = router {
                    GET("/initial") { request -> request.inertia(component = "Initial") }
                    GET("/users") { request -> request.inertia(component = "Users/Index") }
                    POST("/users") { request -> request.inertia(component = "Users/Index") }
                    POST("/back") { request -> request.redirectBack() }
                },
                keepsASession = true,
            ) {
                get(path = "/initial")
                visit()
                post(path = "/back").header(HttpHeaders.LOCATION)
            }

            When("Inertia visits /users?filter=active") {
                val previousUrl = previousUrlAfter { get(path = "/users?filter=active", headers = inertiaVisitOverXhr) }

                Then("the previous URL is /users?filter=active") {
                    previousUrl shouldBe "http://localhost/users?filter=active"
                }
            }

            When("Inertia visits /users, and the app does not store the previous URL") {
                val previousUrl = previousUrlAfter(storePreviousUrl = false) {
                    get(path = "/users", headers = inertiaVisitOverXhr)
                }

                Then("the previous URL stays /initial") {
                    previousUrl shouldBe "http://localhost/initial"
                }
            }

            When("Inertia prefetches /users") {
                val previousUrl = previousUrlAfter {
                    get(path = "/users", headers = inertiaVisitOverXhr + ("Purpose" to "prefetch"))
                }

                Then("the previous URL stays /initial") {
                    previousUrl shouldBe "http://localhost/initial"
                }
            }

            When("a script that is not Inertia fetches /users over XHR") {
                val previousUrl = previousUrlAfter {
                    get(path = "/users", headers = mapOf("X-Requested-With" to "XMLHttpRequest"))
                }

                Then("the previous URL stays /initial") {
                    previousUrl shouldBe "http://localhost/initial"
                }
            }

            When("a precognitive request loads /users") {
                val previousUrl = previousUrlAfter { get(path = "/users", headers = mapOf("Precognition" to "true")) }

                Then("the previous URL stays /initial") {
                    previousUrl shouldBe "http://localhost/initial"
                }
            }

            When("Inertia visits /users without saying it came over XHR") {
                val previousUrl = previousUrlAfter { get(path = "/users", headers = inertiaVisit) }

                Then("the previous URL stays /initial") {
                    previousUrl shouldBe "http://localhost/initial"
                }
            }

            When("Inertia posts to /users") {
                val previousUrl = previousUrlAfter { post(path = "/users", headers = inertiaVisitOverXhr) }

                Then("the previous URL stays /initial") {
                    previousUrl shouldBe "http://localhost/initial"
                }
            }

            When("Inertia visits /users, then reloads the users of /users?page=2") {
                val previousUrl = previousUrlAfter {
                    get(path = "/users", headers = inertiaVisitOverXhr)
                    get(
                        path = "/users?page=2",
                        headers = inertiaVisitOverXhr + partialReload(component = "Users/Index", only = "users"),
                    )
                }

                Then("the previous URL is /users, because a partial reload is not a page the visitor came from") {
                    previousUrl shouldBe "http://localhost/users"
                }
            }

            When("Inertia visits /users with a partial reload of the Dashboard") {
                val previousUrl = previousUrlAfter {
                    get(
                        path = "/users",
                        headers = inertiaVisitOverXhr + partialReload(component = "Dashboard", only = "users"),
                    )
                }

                Then("the previous URL is /users, because the page it got is another component") {
                    previousUrl shouldBe "http://localhost/users"
                }
            }
        }
    })

@Controller
private class SendsToCheckoutController {
    @GetMapping("/checkout")
    fun checkout(request: HttpServletRequest): ResponseEntity<Void> = request.inertiaLocation("https://inertiajs.com")
}

@Controller
private class SendsBackController {
    @PostMapping("/back")
    fun back(request: HttpServletRequest): ResponseEntity<Void> = request.redirectBack()
}
