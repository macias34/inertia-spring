package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.maps.shouldNotContainKey
import io.kotest.matchers.shouldBe
import tools.jackson.databind.node.JsonNodeFactory
import tools.jackson.databind.node.ObjectNode

private fun pageOf(vararg fields: Pair<String, String>): ObjectNode =
    JsonNodeFactory.instance.objectNode().apply { fields.forEach { (key, value) -> put(key, value) } }

class SsrRenderFailedTest :
    BehaviorSpec({
        Given("a failure while rendering the Dashboard page at /dashboard") {
            val failure =
                SsrRenderFailed(page = pageOf("component" to "Dashboard", "url" to "/dashboard"), error = "Test error")

            When("its component and URL are read") {
                val component = failure.component
                val url = failure.url

                Then("they come from the page") {
                    component shouldBe "Dashboard"
                    url shouldBe "/dashboard"
                }
            }
        }

        Given("a failure that knows where in the source it happened") {
            val failure = SsrRenderFailed(
                page = pageOf("component" to "Dashboard"),
                error = "window is not defined",
                sourceLocation = "/path/to/Dashboard.vue:10:5",
            )

            When("its source location is read") {
                val sourceLocation = failure.sourceLocation

                Then("it is the one the failure was given") {
                    sourceLocation shouldBe "/path/to/Dashboard.vue:10:5"
                }
            }
        }

        Given("a failure with every detail") {
            val failure = SsrRenderFailed(
                page = pageOf("component" to "Dashboard", "url" to "/dashboard"),
                error = "window is not defined",
                type = SsrErrorType.BrowserApi,
                hint = "Wrap in lifecycle hook",
                browserApi = "window",
                sourceLocation = "/path/to/Dashboard.vue:10:5",
            )

            When("it is turned into a map for the log") {
                val map = failure.toMap()

                Then("the map holds every detail under the names Laravel logs") {
                    map["source_location"] shouldBe "/path/to/Dashboard.vue:10:5"
                    map["component"] shouldBe "Dashboard"
                    map["url"] shouldBe "/dashboard"
                    map["error"] shouldBe "window is not defined"
                    map["type"] shouldBe "browser-api"
                    map["hint"] shouldBe "Wrap in lifecycle hook"
                    map["browser_api"] shouldBe "window"
                }
            }
        }

        Given("a failure with only an error") {
            val failure = SsrRenderFailed(
                page = pageOf("component" to "Dashboard", "url" to "/dashboard"),
                error = "Something went wrong",
            )

            When("it is turned into a map for the log") {
                val map = failure.toMap()

                Then("the details it does not have are left out") {
                    map shouldNotContainKey "hint"
                    map shouldNotContainKey "browser_api"
                    map shouldNotContainKey "source_location"
                }
            }
        }
    })
