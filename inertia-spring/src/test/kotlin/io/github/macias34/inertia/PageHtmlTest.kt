package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.springframework.web.servlet.function.router
import tools.jackson.databind.node.StringNode

class PageHtmlTest :
    BehaviorSpec({
        Given("a page object") {
            val page = PageHtml("""{"component":"Foo/Bar","props":{"foo":"bar"},"url":"/test","version":""}""")

            When("its body is rendered") {
                val body = page.body()

                Then("it holds the page in a script element, followed by the root element app") {
                    body shouldBe
                        """<script data-page="app" type="application/json">""" +
                        """{"component":"Foo\/Bar","props":{"foo":"bar"},"url":"\/test","version":""}""" +
                        """</script><div id="app"></div>"""
                }
            }

            When("its body is rendered for the root element foo") {
                val body = page.body(id = "foo")

                Then("the script and the root element are named foo") {
                    body shouldBe
                        """<script data-page="foo" type="application/json">""" +
                        """{"component":"Foo\/Bar","props":{"foo":"bar"},"url":"\/test","version":""}""" +
                        """</script><div id="foo"></div>"""
                }
            }
        }

        Given("a page with a prop that closes the script and opens an HTML comment") {
            val page = PageHtml(
                """{"component":"Foo/Bar","props":{"foo":"</script><!--<script>"},"url":"/test","version":""}""",
            )

            When("its body is rendered") {
                val body = page.body()

                Then("the tags in the prop are escaped as unicode") {
                    body shouldContain """\u003C\/script\u003E\u003C!--\u003Cscript\u003E"""
                }

                Then("the HTML holds no comment and only the closing tag of its own script") {
                    body shouldNotContain "<!--"
                    body.split("</script>").size shouldBe 2
                }
            }
        }

        Given("a page with a prop in Polish") {
            val page = PageHtml("""{"component":"Foo/Bar","props":{"foo":"zażółć"},"url":"/test","version":""}""")

            When("its JSON is read") {
                val json = page.json

                Then("the letters outside ASCII are escaped as unicode, the way PHP's json_encode does") {
                    json shouldContain """"foo":"za\u017c\u00f3\u0142\u0107""""
                }
            }
        }

        Given("an app with a page whose prop is a closing script tag and an HTML comment") {
            When("a browser visits the page") {
                val response = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertia(component = "Foo/Bar") { put(key = "foo", value = "</script><!--") }
                        }
                    },
                    visit = { get("/") },
                )

                Then("the prop reaches the client as it was") {
                    response.pageInHtml.at("/props/foo") shouldBe StringNode.valueOf("</script><!--")
                }

                Then("the script element holds no closing tag of its own") {
                    response.body.split("</script>").size shouldBe 2
                    response.body shouldNotContain "<!--"
                }
            }
        }

        Given("a page object that was not rendered on the server") {
            val page = PageHtml("""{"component":"Foo/Bar","props":{"foo":"bar"},"url":"/test","version":""}""")

            When("its head is rendered") {
                val head = page.head

                Then("it is empty") {
                    head shouldBe ""
                }
            }
        }

        Given("a page object that the SSR server rendered") {
            val page = PageHtml(
                pageObject = """{"component":"Foo/Bar","props":{"foo":"bar"},"url":"/test","version":""}""",
                serverRendered = exampleSsrResponse,
            )

            When("its body is rendered") {
                val body = page.body()

                Then("it is the body from the server, in place of the script and the root element") {
                    body shouldBe "<p>This is some example SSR content</p>"
                }
            }

            When("its head is rendered") {
                val head = page.head

                Then("it holds the head elements from the server") {
                    head shouldBe "<meta charset=\"UTF-8\" />\n<title inertia>Example SSR Title</title>\n"
                }
            }
        }
    })

private val exampleSsrResponse = SsrResponse(
    head = "<meta charset=\"UTF-8\" />\n<title inertia>Example SSR Title</title>\n",
    body = "<p>This is some example SSR content</p>",
)
