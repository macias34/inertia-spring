package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.router
import tools.jackson.databind.node.BooleanNode
import java.math.BigInteger

class BigIntegerTest :
    BehaviorSpec({
        Given("a page with the id 9007199254740993, one beyond JavaScript's safe integers") {
            val pageWithTheId: PropsBuilder.() -> Unit = { put(key = "id", value = 9007199254740993L) }

            When("Inertia visits it while big integers are preserved") {
                val response = pageWithBigIntegers(preserved = true, props = pageWithTheId)

                Then("the id is sent as a \$bigint marker holding its digits") {
                    response.body shouldContain """"props":{"errors":{},"id":{"${'$'}bigint":"9007199254740993"}}"""
                }

                Then("the page tells the client that big integers may be wrapped") {
                    response.page.at("/preserveBigIntegers") shouldBe BooleanNode.TRUE
                }
            }

            When("Inertia visits it while big integers are not preserved") {
                val response = pageWithBigIntegers(preserved = false, props = pageWithTheId)

                Then("the id is sent as a plain number") {
                    response.body shouldContain """"props":{"errors":{},"id":9007199254740993}"""
                }

                Then("the page says nothing about big integers") {
                    response.page shouldNotContainKey "preserveBigIntegers"
                }
            }
        }

        Given("a page with the first integers beyond the safe range, 2^53 and -2^53") {
            When("Inertia visits it while big integers are preserved") {
                val response = pageWithBigIntegers(preserved = true) {
                    put(key = "above", value = 9007199254740992L)
                    put(key = "below", value = -9007199254740992L)
                }

                Then("both are sent as markers") {
                    response.page.at("/props") shouldBe json(
                        """{"errors":{},"above":{"${'$'}bigint":"9007199254740992"},""" +
                            """"below":{"${'$'}bigint":"-9007199254740992"}}""",
                    )
                }
            }
        }

        Given("a page with a balance held as a BigInteger beyond the range of a Long") {
            When("Inertia visits it while big integers are preserved") {
                val response = pageWithBigIntegers(preserved = true) {
                    put(key = "account", value = Ledger(balance = BigInteger("123456789012345678901234567890")))
                }

                Then("the balance is sent as a marker holding all its digits") {
                    response.body shouldContain
                        """"account":{"balance":{"${'$'}bigint":"123456789012345678901234567890"}}"""
                }
            }
        }

        Given("a page with digits in a string, a big double and a map keyed by a big number") {
            When("Inertia visits it while big integers are preserved") {
                val response = pageWithBigIntegers(preserved = true) {
                    put(key = "digits", value = "9007199254740993")
                    put(key = "double", value = 1.0E20)
                    put(key = "keyed", value = mapOf("9007199254740993" to 1))
                }

                Then("they keep their shape, because only integer numbers are wrapped") {
                    response.page.at("/props") shouldBe json(
                        """{"errors":{},"digits":"9007199254740993","double":1.0E20,""" +
                            """"keyed":{"9007199254740993":1}}""",
                    )
                }
            }
        }

        Given("a page with a big id loaded lazily, next to other") {
            When("a partial reload asks for the id while big integers are preserved") {
                val response = pageWithBigIntegers(
                    preserved = true,
                    headers = partialReload(component = COMPONENT, only = "id"),
                ) {
                    put(key = "id", value = lazy { 9007199254740993L })
                    put(key = "other", value = 1)
                }

                Then("the loaded id is sent as a marker") {
                    response.page.at("/props") shouldBe
                        json("""{"errors":{},"id":{"${'$'}bigint":"9007199254740993"}}""")
                }
            }
        }

        Given("an app that shares a big id") {
            When("Inertia visits a page while big integers are preserved") {
                val response = inertiaApp(
                    config = InertiaConfig(
                        rootView = bodyOnlyRootView,
                        preserveBigIntegers = true,
                        share = { put(key = "tenant", value = mapOf("id" to 9007199254740993L)) },
                    ),
                    routes = router { GET("/") { request -> request.inertia(component = COMPONENT) } },
                    visit = { get(path = "/", headers = inertiaVisit) },
                )

                Then("the shared id is sent as a marker") {
                    response.page.at("/props/tenant") shouldBe json("""{"id":{"${'$'}bigint":"9007199254740993"}}""")
                }
            }
        }

        Given("a route that flashes big ids deep inside a list") {
            When("Inertia visits its page while big integers are preserved") {
                val response = pageWithBigIntegers(
                    preserved = true,
                    beforeRendering = {
                        inertiaFlash(key = "created", value = mapOf("ids" to listOf(9007199254740993L, 1L)))
                    },
                ) {}

                Then("the flashed id is sent as a marker, and the small one as a number") {
                    response.page.at("/flash") shouldBe
                        json("""{"created":{"ids":[{"${'$'}bigint":"9007199254740993"},1]}}""")
                }
            }
        }

        Given("a page with a big id, in an app that does not preserve big integers") {
            When("a browser visits it") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertia(component = COMPONENT) { put(key = "id", value = 9007199254740993L) }
                        }
                    },
                    visit = { get(path = "/") },
                )

                Then("the HTML holds the id as a plain number and no word about big integers") {
                    response.body shouldContain """"id":9007199254740993"""
                    response.body shouldNotContain "preserveBigIntegers"
                }
            }

            When("Inertia visits it, and the page preserves big integers for itself") {
                val page = pageWithABigId(preservedByTheApp = false) { inertiaPreserveBigIntegers() }.page

                Then("the id is sent as a marker") {
                    page.at("/props/id") shouldBe json("""{"${'$'}bigint":"900719925474099988"}""")
                }

                Then("the page tells the client that big integers may be wrapped") {
                    page.at("/preserveBigIntegers") shouldBe BooleanNode.TRUE
                }
            }
        }

        Given("a route that flashes a big id and a safe number") {
            fun flashedIds(preserved: Boolean) = inertiaApp(
                config = InertiaConfig(rootView = bodyOnlyRootView, preserveBigIntegers = preserved),
                routes = router {
                    POST("/flash-big-integer") { request ->
                        request.inertiaFlash(key = "id", value = 900719925474099988L)
                        request.inertiaFlash(key = "safe", value = 42)
                        request.inertia(component = "User/Edit")
                    }
                },
                visit = { post(path = "/flash-big-integer", headers = inertiaVisit) },
            )

            When("Inertia posts to it while big integers are preserved") {
                val page = flashedIds(preserved = true).page

                Then("the big id is flashed as a marker, and the safe number as a number") {
                    page.at("/flash") shouldBe json("""{"id":{"${'$'}bigint":"900719925474099988"},"safe":42}""")
                }
            }

            When("Inertia posts to it while big integers are not preserved") {
                val response = flashedIds(preserved = false)

                Then("the big id is flashed as a plain number") {
                    response.body shouldContain """"flash":{"id":900719925474099988,"safe":42}"""
                }
            }
        }

        Given("a page with a big id, in an app that preserves big integers") {
            When("Inertia visits it, and the page opts out") {
                val response = pageWithABigId(preservedByTheApp = true) { inertiaPreserveBigIntegers(enabled = false) }

                Then("the id is sent as a plain number") {
                    response.body shouldContain """"id":900719925474099988"""
                }

                Then("the page says nothing about big integers") {
                    response.page shouldNotContainKey "preserveBigIntegers"
                }
            }

            When("a browser visits it") {
                val response = pageWithABigId(preservedByTheApp = true, headers = emptyMap())

                Then("the HTML tells the client that big integers may be wrapped") {
                    response.body shouldContain """"preserveBigIntegers":true"""
                }
            }
        }

        Given("a browser that keeps its session, and a route that flashes a big id and a safe number") {
            When("Inertia posts to it while big integers are preserved") {
                val page = inertiaApp(
                    config = InertiaConfig(rootView = bodyOnlyRootView, preserveBigIntegers = true),
                    routes = router {
                        POST("/flash-big-integer") { request ->
                            request.inertiaFlash(key = "id", value = 900719925474099988L)
                            request.inertiaFlash(key = "safe", value = 42)
                            request.inertia(component = "User/Edit")
                        }
                    },
                    keepsASession = true,
                    visit = { post(path = "/flash-big-integer", headers = inertiaVisit) },
                ).page

                Then("the big id is flashed as a marker, and the safe number as a number") {
                    page.at("/flash") shouldBe json("""{"id":{"${'$'}bigint":"900719925474099988"},"safe":42}""")
                }
            }
        }
    })

private fun pageWithBigIntegers(
    preserved: Boolean,
    headers: Map<String, String> = inertiaVisit,
    beforeRendering: ServerRequest.() -> Unit = {},
    props: PropsBuilder.() -> Unit,
): ReceivedResponse = inertiaApp(
    config = InertiaConfig(rootView = bodyOnlyRootView, preserveBigIntegers = preserved),
    routes = router {
        GET("/") { request ->
            request.beforeRendering()
            request.inertia(component = COMPONENT, props = props)
        }
    },
    visit = { get(path = "/", headers = headers) },
)

private class Ledger(val balance: BigInteger)

private fun pageWithABigId(
    preservedByTheApp: Boolean,
    headers: Map<String, String> = inertiaVisit,
    beforeRendering: ServerRequest.() -> Unit = {},
): ReceivedResponse = inertiaApp(
    config = InertiaConfig(rootView = bodyOnlyRootView, preserveBigIntegers = preservedByTheApp),
    routes = router {
        GET("/one-page") { request ->
            request.beforeRendering()
            request.inertia(component = "User/Edit") { put(key = "id", value = 900719925474099988L) }
        }
    },
    visit = { get(path = "/one-page", headers = headers) },
)
