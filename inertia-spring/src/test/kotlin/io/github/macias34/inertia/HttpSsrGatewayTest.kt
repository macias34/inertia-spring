package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldStartWith
import io.kotest.matchers.types.shouldBeInstanceOf
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import tools.jackson.databind.node.JsonNodeFactory
import tools.jackson.databind.node.StringNode
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class HttpSsrGatewayTest :
    BehaviorSpec({
        Given("an app whose SSR gateway counts its renders, and a root view with the head and the body") {
            When("a browser visits a page") {
                var renders = 0
                val response = inertiaApp(
                    config = InertiaConfig(
                        ssr = SsrGateway { _, _ ->
                            renders++
                            exampleSsrResponse
                        },
                        rootView = RootView { _, page ->
                            "<!DOCTYPE html>\n<html>\n<head>\n${page.head}</head>\n" +
                                "<body>\n${page.body()}</body>\n</html>"
                        },
                    ),
                    routes = router {
                        GET("/") { request ->
                            request.inertia(component = "Foo/Bar") { put(key = "foo", value = "bar") }
                        }
                    },
                    visit = { get("/") },
                )

                Then("the head and the body come from the server") {
                    response.body shouldBe "<!DOCTYPE html>\n<html>\n<head>\n<meta charset=\"UTF-8\" />\n" +
                        "<title inertia>Example SSR Title</title>\n</head>\n<body>\n" +
                        "<p>This is some example SSR content</p></body>\n</html>"
                }

                Then("the page is rendered on the server only once") {
                    renders shouldBe 1
                }
            }
        }

        Given("an app with two pages and an SSR server that renders the component of each page") {
            When("a browser visits both pages, one after the other") {
                val rendersTheComponent: (SsrServerRequest) -> SsrServerAnswer = { request ->
                    val component = json(request.body).at("/component").stringValue()
                    rendering(head = emptyList(), body = """<div id="app">$component</div>""")
                }
                val (bodies, received) = withSsrServer(rendersTheComponent) { server ->
                    val bodies = inertiaApp(
                        config = InertiaConfig(rootView = bodyOnlyRootView, ssr = HttpSsrGateway(url = server.url)),
                        routes = router {
                            GET("/page-a") { request -> request.inertia(component = "Page/A") }
                            GET("/page-b") { request -> request.inertia(component = "Page/B") }
                        },
                    ) { listOf(get(path = "/page-a").body, get(path = "/page-b").body) }
                    bodies to server.received
                }

                Then("each page is rendered on the server with its own component") {
                    bodies shouldBe listOf("""<div id="app">Page/A</div>""", """<div id="app">Page/B</div>""")
                    received.size shouldBe 2
                }
            }
        }

        Given("an app without an SSR gateway") {
            When("a browser visits a page") {
                val response = visitFooBar()

                Then("the page renders in the browser, with nothing for the head") {
                    response.shouldRenderInTheBrowser()
                }
            }
        }

        Given("an SSR server that renders the page") {
            When("a browser visits a page") {
                val (response, received) = withSsrServer(rendersTheTestPage) { server ->
                    visitFooBar(HttpSsrGateway(url = server.url)) to server.received
                }

                Then("the head elements of the server go into the head, one per line") {
                    response.body shouldStartWith "<head><title>SSR Test</title>\n<style></style></head>"
                }

                Then("the body of the server replaces the page script and the root element") {
                    response.body shouldEndWith """<body><div id="app">SSR Response</div></body>"""
                }

                Then("the page object is posted as JSON to /render") {
                    val request = received.single()
                    request.method shouldBe "POST"
                    request.path shouldBe "/render"
                    request.header("Content-Type") shouldBe "application/json"
                    json(request.body).at("/component") shouldBe StringNode.valueOf("Foo/Bar")
                    json(request.body).at("/props/foo") shouldBe StringNode.valueOf("bar")
                    json(request.body).at("/url") shouldBe StringNode.valueOf("/test")
                }
            }

            When("Inertia visits a page") {
                val (response, received) = withSsrServer(rendersTheTestPage) { server ->
                    inertiaApp(
                        config = configWith(HttpSsrGateway(url = server.url)),
                        routes = router { GET("/test") { request -> request.inertia(component = "Foo/Bar") } },
                        visit = { get(path = "/test", headers = inertiaVisit) },
                    ) to server.received
                }

                Then("it answers the page as JSON without asking the SSR server") {
                    response.page.at("/component") shouldBe StringNode.valueOf("Foo/Bar")
                    received.shouldBeEmpty()
                }
            }

            When("the URL of the SSR server ends with a slash") {
                val received = withSsrServer(rendersTheTestPage) { server ->
                    visitFooBar(HttpSsrGateway(url = "${server.url}/"))
                    server.received
                }

                Then("the page is posted to /render all the same") {
                    received.single().path shouldBe "/render"
                }
            }

            When("the route asks to render its page in the browser") {
                val (response, received) = withSsrServer(rendersTheTestPage) { server ->
                    inertiaApp(
                        config = configWith(HttpSsrGateway(url = server.url)),
                        routes = router {
                            GET("/test") { request ->
                                request.inertiaWithoutSsr()
                                request.inertia(component = "Foo/Bar")
                            }
                        },
                        visit = { get(path = "/test") },
                    ) to server.received
                }

                Then("the page renders in the browser without asking the SSR server") {
                    response.shouldRenderInTheBrowser()
                    received.shouldBeEmpty()
                }
            }
        }

        Given("a Vite dev server that renders pages at /__inertia_ssr, next to a production SSR server") {
            val rendersHot: (SsrServerRequest) -> SsrServerAnswer = {
                rendering(head = listOf("<title>Hot SSR</title>"), body = """<div id="app">Hot Response</div>""")
            }
            val rendersForProduction: (SsrServerRequest) -> SsrServerAnswer = {
                rendering(head = listOf("<title>Production SSR</title>"), body = """<div id="app">Production</div>""")
            }

            When("the app runs against the dev server") {
                val (response, hotRequests, productionRequests) = withSsrServer(rendersHot) { hot ->
                    withSsrServer(rendersForProduction) { production ->
                        val response = visitFooBar(HttpSsrGateway(url = production.url, hotUrl = hot.url))
                        Triple(first = response, second = hot.received, third = production.received)
                    }
                }

                Then("the dev server renders the page") {
                    response.body shouldBe
                        "<head><title>Hot SSR</title></head><body><div id=\"app\">Hot Response</div></body>"
                    hotRequests.single().path shouldBe "/__inertia_ssr"
                }

                Then("the production SSR server is not asked") {
                    productionRequests.shouldBeEmpty()
                }
            }

            When("the URL of the dev server ends with a slash") {
                val hotRequests = withSsrServer(rendersHot) { hot ->
                    visitFooBar(HttpSsrGateway(hotUrl = "${hot.url}/"))
                    hot.received
                }

                Then("the page is posted to /__inertia_ssr all the same") {
                    hotRequests.single().path shouldBe "/__inertia_ssr"
                }
            }
        }

        Given("a Vite dev server that is still warming up and answers null") {
            When("a browser visits a page") {
                val failures = CopyOnWriteArrayList<SsrRenderFailed>()
                val response = withSsrServer({ SsrServerAnswer(body = "null") }) { server ->
                    visitFooBar(HttpSsrGateway(hotUrl = server.url, onRenderFailed = { failures += it }))
                }

                Then("the page renders in the browser") {
                    response.shouldRenderInTheBrowser()
                }

                Then("no failure is reported") {
                    failures.shouldBeEmpty()
                }
            }
        }

        Given("an SSR server that fails to render the page because it reads window") {
            When("a browser visits a page") {
                val failures = CopyOnWriteArrayList<SsrRenderFailed>()
                val (visit, errors) = recordingErrors {
                    withSsrServer({ failingWith(status = 500, error = failsBecauseOfWindow) }) { server ->
                        visitFooBar(HttpSsrGateway(url = server.url, onRenderFailed = { failures += it })) to
                            "${server.url}/render"
                    }
                }
                val (response, renderUrl) = visit

                Then("the page renders in the browser") {
                    response.shouldRenderInTheBrowser()
                }

                Then("the app hears of the failure with the details from the SSR server") {
                    val failure = failures.single()
                    failure.error shouldBe "window is not defined"
                    failure.type shouldBe SsrErrorType.BrowserApi
                    failure.hint shouldBe "Wrap in lifecycle hook"
                    failure.browserApi shouldBe "window"
                    failure.component shouldBe "Foo/Bar"
                }

                Then("the failure is logged as an error, with the SSR URL and its details") {
                    errors shouldBe listOf(
                        "Server-side rendering at $renderUrl failed, so the page renders in the browser: " +
                            "{component=Foo/Bar, url=/test, error=window is not defined, type=browser-api, " +
                            "hint=Wrap in lifecycle hook, browser_api=window}",
                    )
                }
            }

            When("the app asks to throw on SSR errors") {
                val failures = CopyOnWriteArrayList<SsrRenderFailed>()
                val failsAt = failsBecauseOfWindow + ("sourceLocation" to "resources/js/Pages/Dashboard.vue:10:5")
                val (thrown, errors) = recordingErrors {
                    withSsrServer({ failingWith(status = 500, error = failsAt) }) { server ->
                        exceptionWhileRenderingFooBar(
                            HttpSsrGateway(url = server.url, throwOnError = true, onRenderFailed = { failures += it }),
                        )
                    }
                }

                Then("rendering the page throws, naming the component, the error and where it happened") {
                    thrown.shouldBeInstanceOf<SsrException>()
                    thrown.message shouldBe "SSR render failed for component [Foo/Bar]: window is not defined" +
                        " at resources/js/Pages/Dashboard.vue:10:5"
                }

                Then("the exception carries the details of the failure") {
                    thrown.shouldBeInstanceOf<SsrException>()
                    thrown.event.component shouldBe "Foo/Bar"
                    thrown.event.type shouldBe SsrErrorType.BrowserApi
                    thrown.event.hint shouldBe "Wrap in lifecycle hook"
                    thrown.event.sourceLocation shouldBe "resources/js/Pages/Dashboard.vue:10:5"
                }

                Then("the app hears of the failure before it is thrown") {
                    failures.single().error shouldBe "window is not defined"
                }

                Then("nothing is logged: the exception carries the failure") {
                    errors.shouldBeEmpty()
                }
            }
        }

        Given("an SSR server that answers 500 without a body") {
            When("a browser visits a page") {
                val failures = CopyOnWriteArrayList<SsrRenderFailed>()
                val response = withSsrServer({ SsrServerAnswer(status = 500) }) { server ->
                    visitFooBar(HttpSsrGateway(url = server.url, onRenderFailed = { failures += it }))
                }

                Then("the page renders in the browser") {
                    response.shouldRenderInTheBrowser()
                }

                Then("the app hears of an unknown failure") {
                    failures.single().error shouldBe "Unknown SSR error"
                    failures.single().type shouldBe SsrErrorType.Unknown
                }
            }
        }

        Given("an SSR server that answers something other than JSON") {
            When("a browser visits a page") {
                val failures = CopyOnWriteArrayList<SsrRenderFailed>()
                val response = withSsrServer({ SsrServerAnswer(body = "invalid json") }) { server ->
                    visitFooBar(HttpSsrGateway(url = server.url, onRenderFailed = { failures += it }))
                }

                Then("the page renders in the browser") {
                    response.shouldRenderInTheBrowser()
                }

                Then("the app hears of the failure") {
                    failures.single().type shouldBe SsrErrorType.Unknown
                    failures.single().error shouldContain "not a rendered page"
                }
            }
        }

        Given("an SSR URL where nothing listens") {
            val url = urlWhereNothingListens()

            When("a browser visits a page") {
                val failures = CopyOnWriteArrayList<SsrRenderFailed>()
                val response = visitFooBar(HttpSsrGateway(url = url, onRenderFailed = { failures += it }))

                Then("the page renders in the browser") {
                    response.shouldRenderInTheBrowser()
                }

                Then("the app hears that the connection was refused") {
                    failures.single().type shouldBe SsrErrorType.Connection
                    failures.single().error shouldContain "Connection refused"
                }
            }

            When("the app asks to throw on SSR errors") {
                val thrown = exceptionWhileRenderingFooBar(HttpSsrGateway(url = url, throwOnError = true))

                Then("rendering the page throws, saying the connection was refused") {
                    thrown.shouldBeInstanceOf<SsrException>()
                    thrown.message shouldContain "Connection refused"
                }
            }
        }

        Given("an SSR URL without a scheme") {
            When("a browser visits a page") {
                val failures = CopyOnWriteArrayList<SsrRenderFailed>()
                val response = visitFooBar(HttpSsrGateway(url = "127.0.0.1:13714", onRenderFailed = { failures += it }))

                Then("the page renders in the browser") {
                    response.shouldRenderInTheBrowser()
                }

                Then("the app hears of the failure") {
                    failures.single().type shouldBe SsrErrorType.Connection
                    failures.single().error shouldContain "127.0.0.1:13714/render"
                }
            }
        }

        Given("an SSR server that sends the headers, then stalls in the middle of the body for 5 seconds") {
            When("a browser visits a page of an app that waits 500 ms at most") {
                val failures = CopyOnWriteArrayList<SsrRenderFailed>()
                val recordFailure: (SsrRenderFailed) -> Unit = { failures += it }
                val (response, rendering) = withSsrServer({ sendingTheHeadersThenStalling(5.seconds) }) { server ->
                    timedVisitOfFooBar(
                        HttpSsrGateway(url = server.url, timeout = 500.milliseconds, onRenderFailed = recordFailure),
                    )
                }

                Then("the page renders in the browser about 500 ms later, without waiting for the rest of the body") {
                    response.shouldRenderInTheBrowser()
                    rendering shouldBeGreaterThanOrEqualTo 500.milliseconds
                    rendering shouldBeLessThan 2.seconds
                }

                Then("the app hears that the SSR server timed out") {
                    failures.single().type shouldBe SsrErrorType.Connection
                    failures.single().error shouldBe "Timed out: the SSR server did not answer within 500ms"
                }
            }
        }

        Given("an SSR server that sends the headers and half the body, then waits for the client") {
            When("a browser visits a page of an app that waits 500 ms at most") {
                val closedAfter = HalfAnsweringSsrServer().use { server ->
                    visitFooBar(HttpSsrGateway(url = server.url, timeout = 500.milliseconds))
                    server.waitUntilTheClientClosesTheConnection()
                }

                Then("the gateway closes the connection when the timeout runs out, instead of leaving it open") {
                    closedAfter.shouldNotBeNull()
                    closedAfter shouldBeLessThan 1.5.seconds
                }
            }

            When("the rendering thread is interrupted while it waits for the body") {
                val (closedAfter, interruption) = HalfAnsweringSsrServer().use { server ->
                    val gateway = HttpSsrGateway(url = server.url, timeout = 30.seconds)
                    var thrown: Throwable? = null
                    val rendering = thread {
                        thrown = runCatching {
                            gateway.dispatch(
                                page = JsonNodeFactory.instance.objectNode(),
                                request = MockHttpServletRequest(),
                            )
                        }.exceptionOrNull()
                    }
                    server.waitUntilHalfTheBodyIsSent()
                    rendering.interrupt()
                    rendering.join()
                    server.waitUntilTheClientClosesTheConnection() to thrown
                }

                Then("the interruption reaches the caller") {
                    interruption.shouldBeInstanceOf<InterruptedException>()
                }

                Then("the gateway closes the connection instead of leaving it open") {
                    closedAfter.shouldNotBeNull()
                    closedAfter shouldBeLessThan 2.seconds
                }
            }
        }

        Given("an SSR server that sends nothing for 2 seconds") {
            When("a browser visits a page of an app that waits 200 ms at most") {
                val failures = CopyOnWriteArrayList<SsrRenderFailed>()
                val recordFailure: (SsrRenderFailed) -> Unit = { failures += it }
                val slowly: (SsrServerRequest) -> SsrServerAnswer = {
                    SsrServerAnswer(body = rendering(head = emptyList(), body = "late").body, delay = 2.seconds)
                }
                val (response, rendering) = withSsrServer(slowly) { server ->
                    timedVisitOfFooBar(
                        HttpSsrGateway(url = server.url, timeout = 200.milliseconds, onRenderFailed = recordFailure),
                    )
                }

                Then("the page renders in the browser about 200 ms later") {
                    response.shouldRenderInTheBrowser()
                    rendering shouldBeLessThan 1.seconds
                }

                Then("the app hears that the SSR server timed out") {
                    failures.single().type shouldBe SsrErrorType.Connection
                    failures.single().error shouldBe "Timed out: the SSR server did not answer within 200ms"
                }
            }
        }

        Given("an SSR server that stalls in the middle of the body for 8 seconds") {
            When("a browser visits a page of an app that sets no timeout") {
                val failures = CopyOnWriteArrayList<SsrRenderFailed>()
                val recordFailure: (SsrRenderFailed) -> Unit = { failures += it }
                val (response, rendering) = withSsrServer({ sendingTheHeadersThenStalling(8.seconds) }) { server ->
                    timedVisitOfFooBar(HttpSsrGateway(url = server.url, onRenderFailed = recordFailure))
                }

                Then("the page renders in the browser after 5 seconds, the default timeout") {
                    response.shouldRenderInTheBrowser()
                    rendering shouldBeGreaterThanOrEqualTo 5.seconds
                    rendering shouldBeLessThan 7.seconds
                }

                Then("the app hears that the SSR server timed out") {
                    failures.single().error shouldBe "Timed out: the SSR server did not answer within 5s"
                }
            }
        }
    })

private val headAndBodyRootView = RootView { _, page -> "<head>${page.head}</head><body>${page.body()}</body>" }

private fun configWith(ssr: SsrGateway? = null) = InertiaConfig(rootView = headAndBodyRootView, ssr = ssr)

private fun visitFooBar(ssr: SsrGateway? = null): ReceivedResponse = inertiaApp(
    config = configWith(ssr),
    routes = router {
        GET("/test") { request -> request.inertia(component = "Foo/Bar") { put(key = "foo", value = "bar") } }
    },
    visit = { get(path = "/test") },
)

private fun exceptionWhileRenderingFooBar(gateway: SsrGateway): Throwable? {
    var thrown: Throwable? = null
    inertiaApp(
        config = configWith(gateway),
        routes = router {
            GET("/test") { request ->
                thrown = runCatching { request.inertia(component = "Foo/Bar") }.exceptionOrNull()
                ServerResponse.ok().body("done")
            }
        },
        visit = { get(path = "/test") },
    )
    return thrown
}

private fun timedVisitOfFooBar(gateway: SsrGateway): Pair<ReceivedResponse, Duration> {
    var rendering = Duration.ZERO
    val response = inertiaApp(
        config = configWith(gateway),
        routes = router {
            GET("/test") { request ->
                lateinit var answer: ServerResponse
                rendering = measureTime {
                    answer = request.inertia(component = "Foo/Bar") { put(key = "foo", value = "bar") }
                }
                answer
            }
        },
        visit = { get(path = "/test") },
    )
    return response to rendering
}

private fun ReceivedResponse.shouldRenderInTheBrowser() {
    body shouldStartWith """<head></head><body><script data-page="app" type="application/json">"""
    body shouldEndWith """<div id="app"></div></body>"""
    pageInHtml.at("/component") shouldBe StringNode.valueOf("Foo/Bar")
}

private val rendersTheTestPage: (SsrServerRequest) -> SsrServerAnswer = {
    rendering(
        head = listOf("<title>SSR Test</title>", "<style></style>"),
        body = """<div id="app">SSR Response</div>""",
    )
}

private val failsBecauseOfWindow = mapOf(
    "error" to "window is not defined",
    "type" to "browser-api",
    "hint" to "Wrap in lifecycle hook",
    "browserApi" to "window",
)

private val exampleSsrResponse = SsrResponse(
    head = "<meta charset=\"UTF-8\" />\n<title inertia>Example SSR Title</title>\n",
    body = "<p>This is some example SSR content</p>",
)
