package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import jakarta.servlet.Filter
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import jakarta.servlet.http.HttpServletResponseWrapper
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import org.springframework.web.servlet.view.RedirectView
import java.net.URI
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class FlashAcrossRedirectsTest :
    BehaviorSpec({
        Given("an app whose browser keeps its session") {
            When("a form saves a record, flashes a message and redirects to the list") {
                val (save, firstVisit, secondVisit) = itemsApp {
                    Triple(
                        first = post(path = "/items", headers = submitted),
                        second = visitItems(),
                        third = visitItems(),
                    )
                }

                Then("the redirect goes to the list") {
                    save.status shouldBe HttpStatus.FOUND
                    save.header(HttpHeaders.LOCATION) shouldBe "/items"
                }

                Then("the list shows the message") {
                    firstVisit.page.at("/flash") shouldBe json("""{"message":"Saved"}""")
                }

                Then("the next visit does not show the message again") {
                    secondVisit.page["flash"] shouldBe null
                }
            }

            When("a form is refused and redirects back with errors") {
                val (firstVisit, secondVisit) = itemsApp {
                    post(path = "/items/invalid", headers = submitted)
                    visitItems() to visitItems()
                }

                Then("the page holds the first error of each field") {
                    firstVisit.page.at("/props/errors") shouldBe json("""{"title":"Required"}""")
                }

                Then("the errors show once") {
                    secondVisit.page.at("/props/errors") shouldBe json("{}")
                }
            }

            When("a form is refused into a named error bag") {
                val (firstVisit, secondVisit) = itemsApp {
                    post(path = "/users/invalid", headers = submitted)
                    visitItems(errorBag = "createUser") to visitItems(errorBag = "createUser")
                }

                Then("the page holds the errors of that bag") {
                    firstVisit.page.at("/props/errors") shouldBe json("""{"createUser":{"email":"Taken"}}""")
                }

                Then("the errors show once") {
                    secondVisit.page.at("/props/errors") shouldBe json("{}")
                }
            }

            When("the assets changed between the redirect and the visit that follows") {
                val (staleVisit, reload, nextVisit) = itemsApp {
                    post(path = "/items", headers = submitted)
                    Triple(first = visitItems(version = STALE_VERSION), second = visitItems(), third = visitItems())
                }

                Then("the browser is told to reload the page") {
                    staleVisit.status shouldBe HttpStatus.CONFLICT
                    staleVisit.header("X-Inertia-Location") shouldBe "http://localhost/items"
                }

                Then("the reload still shows the message") {
                    reload.page.at("/flash") shouldBe json("""{"message":"Saved"}""")
                }

                Then("the visit after the reload does not show it again") {
                    nextVisit.page["flash"] shouldBe null
                }
            }

            When("the assets changed after a refused form") {
                val (reload, nextVisit) = itemsApp {
                    post(path = "/items/invalid", headers = submitted)
                    visitItems(version = STALE_VERSION)
                    visitItems() to visitItems()
                }

                Then("the reload still shows the errors, once") {
                    reload.page.at("/props/errors") shouldBe json("""{"title":"Required"}""")
                    nextVisit.page.at("/props/errors") shouldBe json("{}")
                }
            }

            When("a refused form goes back to a page that redirects again to the list") {
                val list = itemsApp {
                    post(path = "/items/invalid", headers = submitted + ("Referer" to "http://localhost/items/old"))
                    get(path = "/items/old", headers = inertiaVisit + ("X-Inertia-Version" to CURRENT_VERSION))
                    visitItems()
                }

                Then("the list holds no errors, because errors do not travel across a further redirect") {
                    list.page.at("/props/errors") shouldBe json("{}")
                }
            }

            When("a route flashes a message and answers JSON instead of a page") {
                val save = itemsApp(keepsASession = false) { post(path = "/api/items", headers = submitted) }

                Then("no session is started") {
                    save.sessionWasStarted shouldBe false
                }
            }

            When("a route clears the history and redirects") {
                val (firstVisit, secondVisit) = itemsApp {
                    post(path = "/history/clear", headers = submitted)
                    visitItems() to visitItems()
                }

                Then("the next page clears the browser history") {
                    firstVisit.page.at("/clearHistory") shouldBe json("true")
                }

                Then("the page after it does not") {
                    secondVisit.page["clearHistory"] shouldBe null
                }
            }
        }

        Given("a controller that flashes Saved! and returns a RedirectView to /items") {
            When("the browser follows, then visits the list again") {
                val (list, secondVisit) = listAfterSaving(SavesThenRedirectsWithAViewController())

                Then("the list shows Saved!") {
                    list.page.at("/flash") shouldBe json("""{"message":"Saved!"}""")
                }

                Then("the second visit shows no flash data") {
                    secondVisit.page shouldNotContainKey "flash"
                }
            }
        }

        Given("a controller that flashes Saved! and returns a RedirectView to /items, with the session id in the URL") {
            When("the browser follows, then visits the list again") {
                val (list, secondVisit) = listAfterSaving(
                    controller = SavesThenRedirectsWithAViewController(),
                    filtersAfter = listOf(writesTheSessionIdIntoRedirectUrls),
                )

                Then("the list shows Saved!") {
                    list.page.at("/flash") shouldBe json("""{"message":"Saved!"}""")
                }

                Then("the second visit shows no flash data") {
                    secondVisit.page shouldNotContainKey "flash"
                }
            }
        }

        Given("a controller that flashes Saved! and returns a 303 ResponseEntity to /items") {
            When("the browser follows, then visits the list again") {
                val (list, secondVisit) = listAfterSaving(SavesThenAnswersSeeOtherController())

                Then("the list shows Saved!") {
                    list.page.at("/flash") shouldBe json("""{"message":"Saved!"}""")
                }

                Then("the second visit shows no flash data") {
                    secondVisit.page shouldNotContainKey "flash"
                }
            }
        }

        Given("a browser that keeps its session, and a form that flashes Saved! and redirects to /notes?page=2") {
            val savesThenRedirectsToThePagedList = router {
                POST("/notes") { request ->
                    request.inertiaFlash(key = "message", value = "Saved!")
                    ServerResponse.seeOther(URI.create("/notes?page=2")).build()
                }
                GET("/notes") { request -> request.inertia(component = "Notes/Index") }
            }

            When("the browser follows the redirect, then visits the page again") {
                val (redirect, pagedList, secondVisit) = inertiaApp(
                    routes = savesThenRedirectsToThePagedList,
                    keepsASession = true,
                ) {
                    Triple(
                        first = post(path = "/notes", headers = inertiaVisit),
                        second = get(path = "/notes?page=2", headers = inertiaVisit),
                        third = get(path = "/notes?page=2", headers = inertiaVisit),
                    )
                }

                Then("the redirect goes to /notes?page=2") {
                    redirect.status shouldBe HttpStatus.SEE_OTHER
                    redirect.header(HttpHeaders.LOCATION) shouldBe "/notes?page=2"
                }

                Then("the paged list shows Saved!") {
                    pagedList.page.at("/flash") shouldBe json("""{"message":"Saved!"}""")
                }

                Then("the second visit shows no flash data") {
                    secondVisit.page shouldNotContainKey "flash"
                }
            }

            When("the browser first visits /notes, then /notes?page=2") {
                val (list, pagedList) = inertiaApp(routes = savesThenRedirectsToThePagedList, keepsASession = true) {
                    post(path = "/notes", headers = inertiaVisit)
                    get(path = "/notes") to get(path = "/notes?page=2", headers = inertiaVisit)
                }

                Then("/notes shows no flash data, because the message was meant for /notes?page=2") {
                    list.pageInHtml shouldNotContainKey "flash"
                }

                Then("/notes?page=2 still shows Saved!") {
                    pagedList.page.at("/flash") shouldBe json("""{"message":"Saved!"}""")
                }
            }
        }

        Given("a browser that keeps its session, with two tabs that each post a form") {
            When(
                "the first tab flashes Saved A! and redirects to /a, " +
                    "the second flashes Saved B! and redirects to /b, then each tab follows its redirect",
            ) {
                val (pageA, pageB) = inertiaApp(
                    routes = router {
                        POST("/a") { request ->
                            request.inertiaFlash(key = "message", value = "Saved A!")
                            ServerResponse.seeOther(URI.create("/a")).build()
                        }
                        POST("/b") { request ->
                            request.inertiaFlash(key = "message", value = "Saved B!")
                            ServerResponse.seeOther(URI.create("/b")).build()
                        }
                        GET("/a") { request -> request.inertia(component = "A") }
                        GET("/b") { request -> request.inertia(component = "B") }
                    },
                    keepsASession = true,
                ) {
                    post(path = "/a", headers = inertiaVisit)
                    post(path = "/b", headers = inertiaVisit)
                    get(path = "/a", headers = inertiaVisit).page to get(path = "/b", headers = inertiaVisit).page
                }

                Then("/a shows only Saved A!") {
                    pageA.at("/flash") shouldBe json("""{"message":"Saved A!"}""")
                }

                Then("/b shows only Saved B!") {
                    pageB.at("/flash") shouldBe json("""{"message":"Saved B!"}""")
                }
            }
        }

        Given("a browser that keeps its session, and a form that flashes Saved! and redirects asynchronously") {
            When("the browser follows the redirect") {
                val notes = inertiaApp(
                    routes = router {
                        POST("/notes") { request ->
                            ServerResponse.async(
                                CompletableFuture.supplyAsync(
                                    {
                                        request.inertiaFlash(key = "message", value = "Saved!")
                                        ServerResponse.seeOther(URI.create("/notes")).build()
                                    },
                                    CompletableFuture.delayedExecutor(50, TimeUnit.MILLISECONDS),
                                ),
                            )
                        }
                        GET("/notes") { request -> request.inertia(component = "Notes/Index") }
                    },
                    keepsASession = true,
                ) {
                    post(path = "/notes", headers = inertiaVisit)
                    get(path = "/notes", headers = inertiaVisit)
                }

                Then("the list shows Saved!") {
                    notes.page.at("/flash") shouldBe json("""{"message":"Saved!"}""")
                }
            }
        }

        Given("a browser that keeps its session, and a form that flashes Saved!, writes moved and then redirects") {
            When("the browser follows the redirect") {
                val (redirect, notes) = inertiaApp(
                    routes = router {
                        POST("/notes") { request ->
                            request.inertiaFlash(key = "message", value = "Saved!")
                            ServerResponse.ok().build { _, response ->
                                response.writer.write("moved")
                                response.sendRedirect("/notes")
                                null
                            }
                        }
                        GET("/notes") { request -> request.inertia(component = "Notes/Index") }
                    },
                    keepsASession = true,
                ) {
                    post(path = "/notes", headers = inertiaVisit) to get(path = "/notes", headers = inertiaVisit)
                }

                Then("the redirect goes to /notes and leaves out what the form wrote before it") {
                    redirect.status shouldBe HttpStatus.FOUND
                    redirect.header(HttpHeaders.LOCATION) shouldBe "/notes"
                    redirect.body shouldBe ""
                }

                Then("the list shows Saved!") {
                    notes.page.at("/flash") shouldBe json("""{"message":"Saved!"}""")
                }
            }
        }

        Given(
            "a browser that keeps its session, Spring's FlashMapManager, and forms that each flash and go to /notes",
        ) {
            val formsThatFlashForTheList = router {
                POST("/notes") { request ->
                    request.inertiaFlash(key = "success", value = "Note saved.")
                    ServerResponse.seeOther(URI.create("/notes")).build()
                }
                POST("/notes/1/archive") { request ->
                    request.inertiaFlash(key = "success", value = "Note archived.")
                    ServerResponse.seeOther(URI.create("/notes")).build()
                }
                POST("/notes/2/archive") { request ->
                    request.inertiaFlash(key = "error", value = "The note is already archived.")
                    ServerResponse.seeOther(URI.create("/notes")).build()
                }
                GET("/notes") { request -> request.inertia(component = "Notes/Index") }
            }

            When("one form flashes a success and another an error, before either redirect is followed") {
                val (list, secondVisit) = inertiaApp(
                    routes = formsThatFlashForTheList,
                    keepsASession = true,
                    flashMapManager = MergingSessionFlashMapManager(),
                ) {
                    post(path = "/notes/1/archive", headers = inertiaVisit)
                    post(path = "/notes/2/archive", headers = inertiaVisit)
                    get(path = "/notes", headers = inertiaVisit) to get(path = "/notes", headers = inertiaVisit)
                }

                Then("the list shows the success and the error") {
                    list.page.at("/flash") shouldBe json(
                        """{"success":"Note archived.","error":"The note is already archived."}""",
                    )
                }

                Then("the second visit shows no flash data") {
                    secondVisit.page shouldNotContainKey "flash"
                }
            }

            When("two forms flash a success, before either redirect is followed") {
                val list = inertiaApp(
                    routes = formsThatFlashForTheList,
                    keepsASession = true,
                    flashMapManager = MergingSessionFlashMapManager(),
                ) {
                    post(path = "/notes", headers = inertiaVisit)
                    post(path = "/notes/1/archive", headers = inertiaVisit)
                    get(path = "/notes", headers = inertiaVisit)
                }

                Then("the list shows the later success") {
                    list.page.at("/flash") shouldBe json("""{"success":"Note archived."}""")
                }
            }
        }

        Given(
            "a browser that keeps its session, " +
                "and a route that flashes a message and redirects a browser to the dashboard",
        ) {
            When("the browser follows to the dashboard with Inertia, then Inertia visits the dashboard again") {
                val (redirect, dashboard, dashboardAgain) = inertiaApp(
                    routes = router {
                        GET("/action") { request ->
                            request.inertiaFlash(key = "message", value = "Success!")
                            redirectTo("/dashboard")
                        }
                        GET("/dashboard") { request -> request.inertia(component = "Dashboard") }
                    },
                    keepsASession = true,
                ) {
                    Triple(
                        first = get(path = "/action"),
                        second = get(path = "/dashboard", headers = inertiaVisit),
                        third = get(path = "/dashboard", headers = inertiaVisit),
                    )
                }

                Then("the action redirects to the dashboard") {
                    redirect.header(HttpHeaders.LOCATION) shouldBe "/dashboard"
                }

                Then("the dashboard holds the message as flash data") {
                    dashboard.page.at("/flash") shouldBe json("""{"message":"Success!"}""")
                }

                Then("the second visit holds no flash data, because a message is shown once") {
                    dashboardAgain.page shouldNotContainKey "flash"
                }
            }
        }

        Given("an app on asset version 1 with a session, where a post flashes Saved! and redirects to the posts") {
            When("Inertia follows to the posts on an outdated version, then the browser loads them twice") {
                val (reload, reloadedPosts, postsAgain) = inertiaApp(
                    config = InertiaConfig(rootView = bodyOnlyRootView, version = { "1" }),
                    routes = router { postsThatFlashSaved(redirectingTo = "/posts") },
                    keepsASession = true,
                ) {
                    post(path = "/posts", headers = inertiaVisit)
                    Triple(
                        first = get(path = "/posts", headers = inertiaVisit + ("X-Inertia-Version" to "outdated")),
                        second = get(path = "/posts"),
                        third = get(path = "/posts"),
                    )
                }

                Then("Inertia is told to reload the posts") {
                    reload.status shouldBe HttpStatus.CONFLICT
                    reload.header("X-Inertia-Location") shouldBe "http://localhost/posts"
                }

                Then("the reloaded page holds Saved! as flash data") {
                    reloadedPosts.pageInHtml.at("/flash") shouldBe json("""{"message":"Saved!"}""")
                }

                Then("the next load holds no flash data, because a message is shown once") {
                    postsAgain.pageInHtml shouldNotContainKey "flash"
                }
            }
        }

        Given(
            "a browser that keeps its session, " +
                "where a post flashes Saved! and a PUT to the order answers an empty 200",
        ) {
            When("Inertia posts, sends the PUT from the posts, then visits the posts") {
                val (back, posts) = inertiaApp(
                    routes = router {
                        postsThatFlashSaved(redirectingTo = "/posts/order")
                        PUT("/posts/order") { ServerResponse.ok().build() }
                    },
                    keepsASession = true,
                ) {
                    val fromThePosts = inertiaVisit + (HttpHeaders.REFERER to "http://localhost/posts")
                    post(path = "/posts", headers = inertiaVisit)
                    put(path = "/posts/order", headers = fromThePosts) to get(path = "/posts", headers = inertiaVisit)
                }

                Then("the PUT sends the client back to the posts") {
                    back.status shouldBe HttpStatus.SEE_OTHER
                    back.header(HttpHeaders.LOCATION) shouldBe "http://localhost/posts"
                }

                Then("the posts hold Saved! as flash data") {
                    posts.page.at("/flash") shouldBe json("""{"message":"Saved!"}""")
                }
            }
        }

        Given("a browser that keeps its session, where a post flashes Saved! and a reload sends Inertia to the posts") {
            When("Inertia posts, visits the reload, then the browser loads the posts") {
                val (location, posts) = inertiaApp(
                    routes = router {
                        postsThatFlashSaved(redirectingTo = "/posts/reload")
                        GET("/posts/reload") { request -> request.inertiaLocation("/posts") }
                    },
                    keepsASession = true,
                ) {
                    post(path = "/posts", headers = inertiaVisit)
                    get(path = "/posts/reload", headers = inertiaVisit) to get(path = "/posts")
                }

                Then("the reload answers 409 with the posts in X-Inertia-Location") {
                    location.status shouldBe HttpStatus.CONFLICT
                    location.header("X-Inertia-Location") shouldBe "/posts"
                }

                Then("the posts hold Saved! as flash data") {
                    posts.pageInHtml.at("/flash") shouldBe json("""{"message":"Saved!"}""")
                }
            }
        }

        Given(
            "a browser that keeps its session, " +
                "where a post flashes Saved! and an export answers 200 with X-Inertia-Location",
        ) {
            When("Inertia posts, visits the export, then the browser loads the posts") {
                val (export, posts) = inertiaApp(
                    routes = router {
                        postsThatFlashSaved(redirectingTo = "/posts/export")
                        GET("/posts/export") {
                            ServerResponse.ok().header("X-Inertia-Location", "/posts")
                                .contentType(MediaType.TEXT_PLAIN).body("posts.csv")
                        }
                    },
                    keepsASession = true,
                ) {
                    post(path = "/posts", headers = inertiaVisit)
                    get(path = "/posts/export", headers = inertiaVisit) to get(path = "/posts")
                }

                Then("the export answers 200") {
                    export.status shouldBe HttpStatus.OK
                }

                Then("the posts hold no flash data, because the export was not sending the client away") {
                    posts.pageInHtml shouldNotContainKey "flash"
                }
            }
        }
    })

private const val CURRENT_VERSION = "v2"

private const val STALE_VERSION = "v1"

private val submitted: Map<String, String> =
    inertiaVisit + ("X-Inertia-Version" to CURRENT_VERSION) + ("Referer" to "http://localhost/items")

private fun Visitor.visitItems(version: String = CURRENT_VERSION, errorBag: String? = null): ReceivedResponse {
    val inTheBag = listOfNotNull(errorBag?.let { "X-Inertia-Error-Bag" to it })

    return get(path = "/items", headers = inertiaVisit + ("X-Inertia-Version" to version) + inTheBag)
}

private fun <T> itemsApp(keepsASession: Boolean = true, visit: Visitor.() -> T): T = inertiaApp(
    config = InertiaConfig(rootView = bodyOnlyRootView, version = { CURRENT_VERSION }),
    routes = router {
        GET("/items") { request -> request.inertia(component = "Items") }
        POST("/items") { request ->
            request.inertiaFlash(key = "message", value = "Saved")
            redirectTo("/items")
        }
        GET("/items/old") { redirectTo("/items") }
        POST("/items/invalid") { request ->
            request.redirectBackWithErrors(errors = mapOf("title" to listOf("Required", "Too short")))
        }
        POST("/users/invalid") { request ->
            request.redirectBackWithErrors(errors = mapOf("email" to listOf("Taken")), bag = "createUser")
        }
        POST("/api/items") { request ->
            request.inertiaFlash(key = "message", value = "Saved")
            ServerResponse.ok().contentType(MediaType.APPLICATION_JSON).body("""{"saved":true}""")
        }
        POST("/history/clear") { request ->
            request.inertiaClearHistory()
            redirectTo("/items")
        }
    },
    keepsASession = keepsASession,
    visit = visit,
)

private fun listAfterSaving(
    controller: Any,
    filtersAfter: List<Filter> = emptyList(),
): Pair<ReceivedResponse, ReceivedResponse> = inertiaApp(
    controllers = listOf(ListsItemsController(), controller),
    filtersAfter = filtersAfter,
    keepsASession = true,
) {
    val redirect = post(path = "/items", headers = inertiaVisit)
    val list = get(path = checkNotNull(redirect.header(HttpHeaders.LOCATION)), headers = inertiaVisit)
    list to get(path = "/items", headers = inertiaVisit)
}

private val writesTheSessionIdIntoRedirectUrls = Filter { request, response, chain ->
    chain.doFilter(request, SessionIdInRedirectUrls(response as HttpServletResponse))
}

private class SessionIdInRedirectUrls(response: HttpServletResponse) : HttpServletResponseWrapper(response) {
    override fun encodeRedirectURL(url: String): String = "$url;jsessionid=1"
}

@Controller
private class ListsItemsController {
    @GetMapping("/items")
    fun list(request: HttpServletRequest): ResponseEntity<ByteArray> = request.inertia(component = "Items")
}

@Controller
private class SavesThenRedirectsWithAViewController {
    @PostMapping("/items")
    fun save(request: HttpServletRequest): RedirectView {
        request.inertiaFlash(key = "message", value = "Saved!")
        return RedirectView("/items")
    }
}

@Controller
private class SavesThenAnswersSeeOtherController {
    @PostMapping("/items")
    fun save(request: HttpServletRequest): ResponseEntity<Void> {
        request.inertiaFlash(key = "message", value = "Saved!")
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create("/items")).build()
    }
}

private fun RouterFunctionDsl.postsThatFlashSaved(redirectingTo: String) {
    POST("/posts") { request ->
        request.inertiaFlash(key = "message", value = "Saved!")
        redirectTo(redirectingTo)
    }
    GET("/posts") { request -> request.inertia(component = "Posts") }
}

private fun Visitor.put(path: String, headers: Map<String, String>): ReceivedResponse =
    send(Sent(method = HttpMethod.PUT, path = path, headers = headers))
