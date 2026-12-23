package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.router
import tools.jackson.databind.node.StringNode
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class OncePropsTest :
    BehaviorSpec({
        Given("a page with a once value that a lambda loads") {
            When("a browser visits it") {
                val page = pageOnFirstVisit { put(key = "foo", value = once { "A once prop value" }) }

                Then("the value is loaded") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("A once prop value")
                }

                Then("the value is listed as loaded once, under its own name and without an expiry") {
                    page.at("/onceProps") shouldBe json("""{"foo":{"prop":"foo","expiresAt":null}}""")
                }
            }
        }

        Given("a page with a once value kept under custom-key") {
            val keptUnderCustomKey: PropsBuilder.() -> Unit = {
                put(key = "foo", value = once { "value" }.onceKey("custom-key"))
            }

            When("a browser visits it") {
                val page = pageOnFirstVisit(keptUnderCustomKey)

                Then("the value is listed as loaded once under custom-key") {
                    page.at("/onceProps") shouldBe json("""{"custom-key":{"prop":"foo","expiresAt":null}}""")
                }
            }

            When("Inertia visits it and the client already holds custom-key") {
                val page = testComponentPage(
                    headers = inertiaVisit + holdingOnceProps("custom-key"),
                    props = keptUnderCustomKey,
                ).page

                Then("the value is not sent again") {
                    page.at("/props") shouldNotContainKey "foo"
                }
            }

            When("Inertia visits it and the client holds something under the value's name, foo") {
                val page = testComponentPage(
                    headers = inertiaVisit + holdingOnceProps("foo"),
                    props = keptUnderCustomKey,
                ).page

                Then("the value is sent, because the client knows it only by its key") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("value")
                }
            }
        }

        Given("a page with a once value") {
            When("Inertia visits it and the client already holds the value") {
                val page = testComponentPage(
                    headers = inertiaVisit + holdingOnceProps("foo"),
                ) { put(key = "foo", value = once { "value" }) }.page

                Then("the value is not sent again") {
                    page.at("/props") shouldNotContainKey "foo"
                }
            }
        }

        Given("a page with a once value that is refreshed") {
            When("Inertia visits it and the client already holds the value") {
                val page = testComponentPage(
                    headers = inertiaVisit + holdingOnceProps("foo"),
                ) { put(key = "foo", value = once { "value" }.fresh()) }.page

                Then("the value is sent again") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("value")
                }
            }
        }

        Given("a page with a once value that is refreshed, and then no longer") {
            When("Inertia visits it and the client already holds the value") {
                val page = testComponentPage(
                    headers = inertiaVisit + holdingOnceProps("foo"),
                ) { put(key = "foo", value = once { "value" }.fresh().fresh(enabled = false)) }.page

                Then("the value is not sent again") {
                    page.at("/props") shouldNotContainKey "foo"
                }
            }
        }

        Given("a page with a once value that expires in an hour, rendered at noon") {
            When("a browser visits it") {
                val page = pageOnFirstVisitAtNoon { put(key = "foo", value = once { "value" }.expiresIn(1.hours)) }

                Then("the value expires at 13:00, in milliseconds since the epoch") {
                    page.at("/onceProps") shouldBe json("""{"foo":{"prop":"foo","expiresAt":1796562000000}}""")
                }
            }
        }

        Given("a page with a once value that expires in one and a half seconds, rendered at noon") {
            When("a browser visits it") {
                val page = pageOnFirstVisitAtNoon {
                    put(key = "foo", value = once { "value" }.expiresIn(1500.milliseconds))
                }

                Then("the value expires one and a half seconds after noon, to the millisecond") {
                    page.at("/onceProps") shouldBe json("""{"foo":{"prop":"foo","expiresAt":1796558401500}}""")
                }
            }
        }

        Given("a page with a once value that expires in two seconds, rendered a quarter of a second after noon") {
            When("a browser visits it") {
                val page = testComponentPage(
                    config = InertiaConfig(
                        rootView = bodyOnlyRootView,
                        clock = clockStoppedAt(noon + 250.milliseconds),
                    ),

                ) { put(key = "foo", value = once { "value" }.expiresIn(2.seconds)) }.pageInHtml

                Then("the value expires two seconds after the render, to the millisecond") {
                    page.at("/onceProps") shouldBe json("""{"foo":{"prop":"foo","expiresAt":1796558402250}}""")
                }
            }
        }

        Given("a once value given an expiry that never comes") {
            When("a page puts it") {
                val refusal = refusalWhenPutting {
                    put(key = "foo", value = once { "value" }.expiresIn(Duration.INFINITE))
                }

                Then("putting the prop fails with a message that names its key") {
                    refusal shouldBe StringNode.valueOf(
                        "The Inertia prop foo cannot be put: its expiry Infinity is not a finite duration. " +
                            "Pass a finite duration to expiresIn, or leave expiresIn out so the value never expires.",
                    )
                }
            }
        }

        Given("a page with a once value that expires at 13:00:00.750, rendered at noon") {
            When("a browser visits it") {
                val page = pageOnFirstVisitAtNoon {
                    put(key = "foo", value = once { "value" }.expiresAt(Instant.parse("2026-12-06T13:00:00.750Z")))
                }

                Then("the value expires at 13:00:00.750, to the millisecond") {
                    page.at("/onceProps") shouldBe json("""{"foo":{"prop":"foo","expiresAt":1796562000750}}""")
                }
            }
        }

        Given("a page with a once value that expired at 11:00, rendered a quarter of a second after noon") {
            When("a browser visits it") {
                val page = testComponentPage(
                    config = InertiaConfig(
                        rootView = bodyOnlyRootView,
                        clock = clockStoppedAt(noon + 250.milliseconds),
                    ),

                ) { put(key = "foo", value = once { "value" }.expiresAt(Instant.parse("2026-12-06T11:00:00Z"))) }
                    .pageInHtml

                Then("the value expires at the render, never in the past") {
                    page.at("/onceProps") shouldBe json("""{"foo":{"prop":"foo","expiresAt":1796558400250}}""")
                }
            }
        }

        Given("a page with a lazy value that is loaded once") {
            When("a browser visits it") {
                val page = pageOnFirstVisit { put(key = "foo", value = lazy { "value" }.once()) }

                Then("the value is listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"foo":{"prop":"foo","expiresAt":null}}""")
                }
            }
        }

        Given("a page with lazy values kept under a key, or given an expiry, without being marked once") {
            When("a browser visits it at noon") {
                val page = pageOnFirstVisitAtNoon {
                    put(key = "keyed", value = lazy { "value" }.onceKey("custom-key"))
                    put(key = "expiring", value = lazy { "value" }.expiresIn(1.hours))
                    put(key = "until", value = lazy { "value" }.expiresAt(Instant.parse("2026-12-06T13:00:00Z")))
                }

                Then("each is loaded once, as in the Go adapter") {
                    page.at("/onceProps") shouldBe json(
                        """{"custom-key":{"prop":"keyed","expiresAt":null},""" +
                            """"expiring":{"prop":"expiring","expiresAt":1796562000000},""" +
                            """"until":{"prop":"until","expiresAt":1796562000000}}""",
                    )
                }
            }
        }

        Given("a page with a lazy value that is refreshed without being marked once") {
            When("a browser visits it") {
                val page = pageOnFirstVisit { put(key = "foo", value = lazy { "value" }.fresh()) }

                Then("nothing is loaded once") {
                    page shouldNotContainKey "onceProps"
                }
            }
        }

        Given("a page that puts a once prop whose lambda returns nested props") {
            When("a browser visits it") {
                val refusal = refusalWhenPutting {
                    put(key = "settings", value = once { props { put(key = "theme", value = "dark") } })
                }

                Then("putting the prop fails with a message that names its key") {
                    refusal shouldBe StringNode.valueOf(
                        "The Inertia prop settings cannot be put: the lambda of once { } returns a Prop. " +
                            "Return a serializable value from it, or put the Prop itself.",
                    )
                }
            }
        }

        Given("a page with a once foo, on asset version 123") {
            val onceFoo: PropsBuilder.() -> Unit = { put(key = "foo", value = once { "bar" }) }

            When("a browser visits it for the first time") {
                val response = userEditPage(props = onceFoo)

                Then("the HTML holds the page with foo, listed as loaded once") {
                    response.body shouldBe
                        """<script data-page="app" type="application/json">""" +
                        """{"component":"User\/Edit","props":{"errors":{},"foo":"bar"},""" +
                        """"url":"\/user\/123","version":"123","sharedProps":["errors"],""" +
                        """"onceProps":{"foo":{"prop":"foo","expiresAt":null}}}""" +
                        """</script><div id="app"></div>"""
                }

                Then("the page neither clears nor encrypts the history") {
                    response.pageInHtml shouldNotContainKey "clearHistory"
                    response.pageInHtml shouldNotContainKey "encryptHistory"
                }
            }

            When("Inertia visits it and the client already holds foo") {
                val page = userEditPage(
                    headers = inertiaVisit + holdingOnceProps("foo"),
                    props = onceFoo,
                ).page

                Then("the page does not send foo again") {
                    page.at("/props") shouldBe json("""{"errors":{}}""")
                }

                Then("the page still names the component, the url and the asset version") {
                    page.at("/component") shouldBe StringNode.valueOf("User/Edit")
                    page.at("/url") shouldBe StringNode.valueOf("/user/123")
                    page.at("/version") shouldBe StringNode.valueOf("123")
                }

                Then("foo is still listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"foo":{"prop":"foo","expiresAt":null}}""")
                }
            }

            When("a browser visits it while saying the client already holds foo") {
                val page = userEditPage(headers = holdingOnceProps("foo"), props = onceFoo).pageInHtml

                Then("the page sends foo, because only an Inertia visit keeps what the client loaded") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("bar")
                }
            }

            When("Inertia visits it without saying which once props the client holds") {
                val page = userEditPage(headers = inertiaVisit, props = onceFoo).page

                Then("the page sends foo") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("bar")
                }

                Then("foo is listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"foo":{"prop":"foo","expiresAt":null}}""")
                }
            }

            When("Inertia visits it and the client holds only baz") {
                val page = userEditPage(
                    headers = inertiaVisit + holdingOnceProps("baz"),
                    props = onceFoo,
                ).page

                Then("the page sends foo") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("bar")
                }

                Then("foo is listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"foo":{"prop":"foo","expiresAt":null}}""")
                }
            }

            When("a partial reload asks for foo while the client already holds it") {
                val page = userEditPage(
                    headers = partialReload(component = "User/Edit", only = "foo") + holdingOnceProps("foo"),
                    props = onceFoo,
                ).page

                Then("the page sends foo") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("bar")
                }

                Then("foo is listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"foo":{"prop":"foo","expiresAt":null}}""")
                }
            }
        }

        Given("a page with a once foo and a once baz") {
            val onceFooAndBaz: PropsBuilder.() -> Unit = {
                put(key = "foo", value = once { "bar" })
                put(key = "baz", value = once { "qux" })
            }

            When("a partial reload asks for foo while the client already holds it") {
                val page = userEditPage(
                    headers = partialReload(component = "User/Edit", only = "foo") + holdingOnceProps("foo"),
                    props = onceFooAndBaz,
                ).page

                Then("the page sends foo but not baz") {
                    page.at("/props") shouldBe json("""{"errors":{},"foo":"bar"}""")
                }

                Then("only foo is listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"foo":{"prop":"foo","expiresAt":null}}""")
                }
            }

            When("a partial reload asks for everything except foo while the client already holds foo") {
                val page = userEditPage(
                    headers = partialReload(component = "User/Edit", except = "foo") + holdingOnceProps("foo"),
                    props = onceFooAndBaz,
                ).page

                Then("the page sends baz but not foo") {
                    page.at("/props") shouldBe json("""{"errors":{},"baz":"qux"}""")
                }

                Then("only baz is listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"baz":{"prop":"baz","expiresAt":null}}""")
                }
            }
        }

        Given("a page with a once foo that is refreshed") {
            val freshFoo: PropsBuilder.() -> Unit = { put(key = "foo", value = once { "bar" }.fresh()) }

            When("a browser visits it for the first time") {
                val page = userEditPage(props = freshFoo).pageInHtml

                Then("the page sends foo") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("bar")
                }

                Then("foo is listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"foo":{"prop":"foo","expiresAt":null}}""")
                }
            }

            When("Inertia visits it and the client already holds foo") {
                val page = userEditPage(
                    headers = inertiaVisit + holdingOnceProps("foo"),
                    props = freshFoo,
                ).page

                Then("the page sends foo again") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("bar")
                }

                Then("foo is listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"foo":{"prop":"foo","expiresAt":null}}""")
                }
            }
        }

        Given("a page with a refreshed once foo and a once baz") {
            When("Inertia visits it and the client already holds both") {
                val page = userEditPage(
                    headers = inertiaVisit + holdingOnceProps("foo,baz"),
                ) {
                    put(key = "foo", value = once { "bar" }.fresh())
                    put(key = "baz", value = once { "qux" })
                }.page

                Then("the page sends foo again, but not baz") {
                    page.at("/props") shouldBe json("""{"errors":{},"foo":"bar"}""")
                }

                Then("both are listed as loaded once") {
                    page.at("/onceProps") shouldBe json(
                        """{"foo":{"prop":"foo","expiresAt":null},"baz":{"prop":"baz","expiresAt":null}}""",
                    )
                }
            }
        }

        Given("a page with a once foo kept as baz until a minute after noon, rendered at noon") {
            When("Inertia visits it") {
                val page = userEditPage(
                    config = InertiaConfig(
                        rootView = bodyOnlyRootView,
                        version = { "123" },
                        clock = clockStoppedAt(noon),
                    ),
                    headers = inertiaVisit,
                ) {
                    put(key = "foo", value = once { "bar" }.onceKey("baz").expiresAt(noon + 1.minutes))
                }.page

                Then("the page sends foo") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("bar")
                }

                Then("foo is listed under baz, expiring a minute after noon in milliseconds") {
                    page.at("/onceProps") shouldBe json("""{"baz":{"prop":"foo","expiresAt":1796558460000}}""")
                }
            }
        }

        Given("a page with a deferred value that is loaded once") {
            val deferredOnce: PropsBuilder.() -> Unit = {
                put(key = "defer", value = deferred { "value" }.once())
            }

            When("Inertia visits it and the client already holds the value") {
                val page = userEditPage(
                    headers = inertiaVisit + holdingOnceProps("defer"),
                    props = deferredOnce,
                ).page

                Then("the page does not send the value") {
                    page.at("/props") shouldBe json("""{"errors":{}}""")
                }

                Then("the value is not listed as deferred, so the client does not ask for it") {
                    page shouldNotContainKey "deferredProps"
                }

                Then("the value is listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"defer":{"prop":"defer","expiresAt":null}}""")
                }
            }

            When("a partial reload asks for the value while the client already holds it") {
                val page = userEditPage(
                    headers = partialReload(component = "User/Edit", only = "defer") + holdingOnceProps("defer"),
                    props = deferredOnce,
                ).page

                Then("the page sends the value") {
                    page.at("/props/defer") shouldBe StringNode.valueOf("value")
                }

                Then("the value is not listed as deferred") {
                    page shouldNotContainKey "deferredProps"
                }

                Then("the value is listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"defer":{"prop":"defer","expiresAt":null}}""")
                }
            }
        }

        Given("a page with settings loaded once that are refreshed") {
            When("Inertia visits it") {
                val page = pageWithSettings { once { mapOf("theme" to "dark") }.fresh() }

                Then("the page holds the settings") {
                    page.at("/props/settings") shouldBe json("""{"theme":"dark"}""")
                }

                Then("the settings are listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"settings":{"prop":"settings","expiresAt":null}}""")
                }
            }
        }

        Given("a page with settings loaded once") {
            When("Inertia visits it") {
                val page = pageWithSettings { once { mapOf("theme" to "dark") } }

                Then("the page holds the settings") {
                    page.at("/props/settings") shouldBe json("""{"theme":"dark"}""")
                }

                Then("the settings are listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"settings":{"prop":"settings","expiresAt":null}}""")
                }
            }
        }
    })

private fun userEditPage(
    config: InertiaConfig = InertiaConfig(rootView = bodyOnlyRootView, version = { "123" }),
    headers: Map<String, String> = emptyMap(),
    beforeRendering: ServerRequest.() -> Unit = {},
    props: PropsBuilder.() -> Unit,
): ReceivedResponse = inertiaApp(
    config = config,
    routes = router {
        GET("/user/123") { request ->
            request.beforeRendering()
            request.inertia(component = "User/Edit", props = props)
        }
    },
    visit = { get(path = "/user/123", headers = mapOf("X-Inertia-Version" to "123") + headers) },
)

private fun pageWithSettings(settings: PropsBuilder.() -> Prop) = inertiaApp(
    routes = router {
        GET("/") { request -> request.inertia(component = "User/Edit") { put(key = "settings", value = settings()) } }
    },
    visit = { get(path = "/", headers = inertiaVisit) },
).page
