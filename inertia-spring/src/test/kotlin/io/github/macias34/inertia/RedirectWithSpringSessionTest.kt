package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import jakarta.servlet.Filter
import jakarta.servlet.http.Cookie
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import jakarta.servlet.http.HttpServletResponseWrapper
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.session.MapSession
import org.springframework.session.MapSessionRepository
import org.springframework.session.Session
import org.springframework.session.SessionRepository
import org.springframework.session.web.http.SessionRepositoryFilter
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import org.springframework.web.servlet.view.RedirectView
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.net.URI
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class RedirectWithSpringSessionTest :
    BehaviorSpec({
        Given("Spring Session, and a controller that flashes Saved! and returns a RedirectView to /items") {
            When("a first-time visitor posts with Inertia, then follows the redirect with the cookie it got") {
                val (redirect, list) = redirectThenTheList(
                    controllers = listOf(SavesThenRedirectsController()),
                    sent = Sent(method = HttpMethod.POST, path = "/items", headers = inertiaVisit),
                )

                Then("the redirect goes to /items") {
                    redirect.status shouldBe HttpStatus.FOUND
                    redirect.header(HttpHeaders.LOCATION) shouldBe "/items"
                }

                Then("the redirect hands the visitor the cookie of the session it started") {
                    redirect.header(HttpHeaders.SET_COOKIE).orEmpty() shouldStartWith "SESSION="
                }

                Then("the list shows Saved!") {
                    list.page.at("/flash") shouldBe json("""{"message":"Saved!"}""")
                }
            }

            When("a first-time visitor sends a PUT with Inertia, then follows the redirect with the cookie it got") {
                val (redirect, list) = redirectThenTheList(
                    controllers = listOf(SavesThenRedirectsController()),
                    sent = Sent(method = HttpMethod.PUT, path = "/items/1", headers = inertiaVisit),
                )

                Then("it answers 303 to /items, so the client follows with a GET") {
                    redirect.status shouldBe HttpStatus.SEE_OTHER
                    redirect.header(HttpHeaders.LOCATION) shouldBe "/items"
                }

                Then("the redirect hands the visitor the cookie of the session it started") {
                    redirect.header(HttpHeaders.SET_COOKIE).orEmpty() shouldStartWith "SESSION="
                }

                Then("the list shows Saved!") {
                    list.page.at("/flash") shouldBe json("""{"message":"Saved!"}""")
                }
            }
        }

        listOf(
            RedirectCall(name = "sendRedirect(\"/items\")", status = HttpStatus.FOUND) { response ->
                response.sendRedirect("/items")
            },
            RedirectCall(name = "sendRedirect(\"/items\", 303)", status = HttpStatus.SEE_OTHER) { response ->
                response.sendRedirect("/items", HttpStatus.SEE_OTHER.value())
            },
            RedirectCall(name = "sendRedirect(\"/items\", false)", status = HttpStatus.FOUND) { response ->
                response.sendRedirect("/items", false)
            },
            RedirectCall(name = "sendRedirect(\"/items\", 302, true)", status = HttpStatus.FOUND) { response ->
                response.sendRedirect("/items", HttpStatus.FOUND.value(), true)
            },
        ).forEach { redirectCall ->
            Given("Spring Session, and a route that flashes Saved! and calls response.${redirectCall.name}") {
                val savesThenRedirects = router {
                    POST("/items") { request ->
                        request.inertiaFlash(key = "message", value = "Saved!")
                        ServerResponse.ok().build { _, response ->
                            redirectCall.redirect(response)
                            null
                        }
                    }
                    GET("/items") { request -> request.inertia(component = "Items") }
                }

                When("a first-time visitor posts with Inertia, then follows the redirect with the cookie it got") {
                    val (redirect, list) = redirectThenTheList(
                        routes = savesThenRedirects,
                        sent = Sent(method = HttpMethod.POST, path = "/items", headers = inertiaVisit),
                    )

                    Then("the redirect goes to /items with ${redirectCall.status.value()}") {
                        redirect.status shouldBe redirectCall.status
                        redirect.header(HttpHeaders.LOCATION) shouldBe "/items"
                    }

                    Then("the redirect hands the visitor the cookie of the session it started") {
                        redirect.header(HttpHeaders.SET_COOKIE).orEmpty() shouldStartWith "SESSION="
                    }

                    Then("the list shows Saved!") {
                        list.page.at("/flash") shouldBe json("""{"message":"Saved!"}""")
                    }
                }
            }
        }

        Given("Spring Session, and a PUT route that flashes Saved!, writes moved and then redirects to /items") {
            When("a first-time visitor sends the PUT with Inertia, then follows the redirect with the cookie it got") {
                val (redirect, list) = redirectThenTheList(
                    routes = router {
                        PUT("/items/1") { request ->
                            request.inertiaFlash(key = "message", value = "Saved!")
                            ServerResponse.ok().build { _, response ->
                                response.writer.write("moved")
                                response.sendRedirect("/items")
                                null
                            }
                        }
                        GET("/items") { request -> request.inertia(component = "Items") }
                    },
                    sent = Sent(method = HttpMethod.PUT, path = "/items/1", headers = inertiaVisit),
                )

                Then("it answers 303 to /items without what the route wrote before the redirect") {
                    redirect.status shouldBe HttpStatus.SEE_OTHER
                    redirect.header(HttpHeaders.LOCATION) shouldBe "/items"
                    redirect.body shouldBe ""
                }

                Then("the redirect hands the visitor the cookie of the session it started") {
                    redirect.header(HttpHeaders.SET_COOKIE).orEmpty() shouldStartWith "SESSION="
                }

                Then("the list shows Saved!") {
                    list.page.at("/flash") shouldBe json("""{"message":"Saved!"}""")
                }
            }
        }

        Given("Spring Session, and a route that flashes Saved! and a toast, forgets both and redirects to /items") {
            When("a first-time visitor posts with Inertia") {
                val storedSessions = ConcurrentHashMap<String, Session>()
                val redirect = inertiaApp(
                    routes = router {
                        POST("/items") { request ->
                            request.inertiaFlash(key = "message", value = "Saved!")
                            request.inertiaFlash(key = "toast", value = "Done")
                            request.inertiaForgetFlashed("message", "toast")
                            redirectTo("/items")
                        }
                    },
                    filtersBefore = listOf(
                        ignoresHeadersOnceCommittedAsTomcatDoes,
                        SessionRepositoryFilter(MapSessionRepository(storedSessions)),
                    ),
                ) { post(path = "/items", headers = inertiaVisit) }

                Then("the redirect goes to /items") {
                    redirect.status shouldBe HttpStatus.FOUND
                    redirect.header(HttpHeaders.LOCATION) shouldBe "/items"
                }

                Then("no session is started, because nothing is left to flash") {
                    storedSessions shouldBe emptyMap()
                }

                Then("the visitor gets no session cookie") {
                    redirect.header(HttpHeaders.SET_COOKIE) shouldBe null
                }
            }
        }

        Given("Spring Session that stores serialized copies, as JDBC does, Spring's FlashMapManager and two tabs") {
            When("tab 2 takes Note archived. while tab 1, loaded before, flashes an error for /notes; tab 1 follows") {
                val tab1IsInTheRoute = CountDownLatch(1)
                val tab2TookTheMessage = CountDownLatch(1)
                val (tab2Page, tab1Page, pageAfterIt) = inertiaApp(
                    routes = router {
                        POST("/notes/1/archive") { request ->
                            request.inertiaFlash(key = "success", value = "Note archived.")
                            ServerResponse.seeOther(URI.create("/notes")).build()
                        }
                        POST("/notes/2/archive") { request ->
                            tab1IsInTheRoute.countDown()
                            tab2TookTheMessage.await(WAIT_SECONDS, TimeUnit.SECONDS) shouldBe true
                            request.inertiaFlash(key = "error", value = "The note is already archived.")
                            ServerResponse.seeOther(URI.create("/notes")).build()
                        }
                        GET("/notes") { request -> request.inertia(component = "Notes/Index") }
                    },
                    filtersBefore = listOf(
                        ignoresHeadersOnceCommittedAsTomcatDoes,
                        SessionRepositoryFilter(SerializingSessionRepository()),
                    ),
                    flashMapManager = MergingSessionFlashMapManager(),
                ) {
                    val cookies = send(
                        Sent(method = HttpMethod.POST, path = "/notes/1/archive", headers = inertiaVisit),
                    ).cookies()
                    val notes = Sent(path = "/notes", headers = inertiaVisit, cookies = cookies)
                    val tab1Refusal = CompletableFuture.supplyAsync {
                        send(
                            Sent(
                                method = HttpMethod.POST,
                                path = "/notes/2/archive",
                                headers = inertiaVisit,
                                cookies = cookies,
                            ),
                        )
                    }
                    tab1IsInTheRoute.await(WAIT_SECONDS, TimeUnit.SECONDS) shouldBe true
                    val tab2Page = send(notes)
                    tab2TookTheMessage.countDown()
                    tab1Refusal.get(WAIT_SECONDS, TimeUnit.SECONDS)

                    Triple(first = tab2Page, second = send(notes), third = send(notes))
                }

                Then("tab 2 shows Note archived.") {
                    tab2Page.page.at("/flash") shouldBe json("""{"success":"Note archived."}""")
                }

                Then("tab 1's next page shows the error, next to the success its copy of the session still held") {
                    tab1Page.page.at("/flash") shouldBe json(
                        """{"success":"Note archived.","error":"The note is already archived."}""",
                    )
                }

                Then("the page after it shows no flash data") {
                    pageAfterIt.page shouldNotContainKey "flash"
                }
            }
        }
    })

private class RedirectCall(val name: String, val status: HttpStatus, val redirect: (HttpServletResponse) -> Unit)

private fun redirectThenTheList(
    sent: Sent,
    routes: RouterFunction<ServerResponse>? = null,
    controllers: List<Any> = emptyList(),
): Pair<ReceivedResponse, ReceivedResponse> = inertiaApp(
    routes = routes,
    controllers = controllers,
    filtersBefore = listOf(
        ignoresHeadersOnceCommittedAsTomcatDoes,
        SessionRepositoryFilter(MapSessionRepository(ConcurrentHashMap<String, Session>())),
    ),
) {
    val redirect = send(sent)
    val list = send(Sent(path = "/items", headers = inertiaVisit, cookies = redirect.cookies()))
    redirect to list
}

private class SerializingSessionRepository : SessionRepository<MapSession> {
    private val storedSessions = ConcurrentHashMap<String, ByteArray>()

    override fun createSession(): MapSession = MapSession()

    override fun save(session: MapSession) {
        storedSessions[session.id] = bytesOf(session)
    }

    override fun findById(id: String): MapSession? = storedSessions[id]?.let(::sessionFrom)

    override fun deleteById(id: String) {
        storedSessions.remove(id)
    }
}

private fun bytesOf(session: MapSession): ByteArray {
    val bytes = ByteArrayOutputStream()
    ObjectOutputStream(bytes).use { output -> output.writeObject(session) }
    return bytes.toByteArray()
}

private fun sessionFrom(bytes: ByteArray): MapSession =
    ObjectInputStream(ByteArrayInputStream(bytes)).use { input -> input.readObject() as MapSession }

private const val WAIT_SECONDS = 5L

private fun ReceivedResponse.cookies(): Map<String, String> = headers[HttpHeaders.SET_COOKIE].orEmpty()
    .map { it.substringBefore(';') }
    .associate { it.substringBefore('=') to it.substringAfter('=') }

private val ignoresHeadersOnceCommittedAsTomcatDoes = Filter { request, response, chain ->
    chain.doFilter(request, HeadersFixedOnceCommitted(response as HttpServletResponse))
}

private class HeadersFixedOnceCommitted(response: HttpServletResponse) : HttpServletResponseWrapper(response) {
    override fun setHeader(name: String, value: String?) {
        if (!isCommitted) super.setHeader(name, value)
    }

    override fun addHeader(name: String, value: String?) {
        if (!isCommitted) super.addHeader(name, value)
    }

    override fun addCookie(cookie: Cookie) {
        if (!isCommitted) super.addCookie(cookie)
    }
}

@Controller
private class SavesThenRedirectsController {
    @GetMapping("/items")
    fun list(request: HttpServletRequest): ResponseEntity<ByteArray> = request.inertia(component = "Items")

    @PostMapping("/items")
    fun save(request: HttpServletRequest): RedirectView {
        request.inertiaFlash(key = "message", value = "Saved!")
        return RedirectView("/items")
    }

    @PutMapping("/items/1")
    fun update(request: HttpServletRequest): RedirectView {
        request.inertiaFlash(key = "message", value = "Saved!")
        return RedirectView("/items")
    }
}
