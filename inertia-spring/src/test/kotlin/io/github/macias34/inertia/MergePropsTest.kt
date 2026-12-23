package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import tools.jackson.databind.node.ObjectNode
import tools.jackson.databind.node.StringNode
import kotlin.time.Duration.Companion.seconds

class MergePropsTest :
    BehaviorSpec({
        fun pageWithFoo(foo: PropsBuilder.() -> Prop): ObjectNode = pageOnFirstVisit { put(key = "foo", value = foo()) }

        Given("a page with a merged value that a lambda loads, next to other") {
            fun mergedFooAndOther(loaded: LoadedProps): PropsBuilder.() -> Unit = {
                put(key = "foo", value = merge { loaded.track(name = "foo", value = "A merge prop value") })
                put(key = "other", value = "value")
            }

            When("a browser visits it") {
                val page = pageOnFirstVisit(mergedFooAndOther(LoadedProps()))

                Then("the value is loaded") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("A merge prop value")
                }

                Then("the value is appended") {
                    page.at("/mergeProps") shouldBe json("""["foo"]""")
                }
            }

            When("a partial reload asks only for other") {
                val loaded = LoadedProps()
                val page = pageOnPartialReload(only = "other", props = mergedFooAndOther(loaded))

                Then("the lambda never runs") {
                    loaded.names.shouldBeEmpty()
                }

                Then("the page holds other but not the value") {
                    page.at("/props") shouldBe json("""{"errors":{},"other":"value"}""")
                }
            }
        }

        Given("a page with a merged value that is loaded lazily") {
            When("a browser visits it") {
                val page = pageWithFoo { merge(lazy { "A merge prop value" }) }

                Then("the value is loaded") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("A merge prop value")
                }
            }
        }

        Given("a page with a merged plain map") {
            When("a browser visits it") {
                val page = pageWithFoo { merge(mapOf("key" to "value")) }

                Then("the map is sent") {
                    page.at("/props/foo") shouldBe json("""{"key":"value"}""")
                }
            }
        }

        Given("a page with a merged list") {
            When("a browser visits it") {
                val page = pageWithFoo { merge(emptyList<Int>()) }

                Then("the list is appended at its root") {
                    page.at("/mergeProps") shouldBe json("""["foo"]""")
                }

                Then("nothing is prepended or matched on a field") {
                    page shouldNotContainKey "prependProps"
                    page shouldNotContainKey "matchPropsOn"
                }
            }
        }

        Given("a page with a merged list that is prepended") {
            When("a browser visits it") {
                val page = pageWithFoo { merge(emptyList<Int>()).prepend() }

                Then("the list is prepended at its root") {
                    page.at("/prependProps") shouldBe json("""["foo"]""")
                }

                Then("nothing is appended or matched on a field") {
                    page shouldNotContainKey "mergeProps"
                    page shouldNotContainKey "matchPropsOn"
                }
            }
        }

        Given("a page with a merged value whose data is appended") {
            When("a browser visits it") {
                val page = pageWithFoo { merge(emptyMap<String, List<Int>>()).appendAt("data") }

                Then("the data is appended") {
                    page.at("/mergeProps") shouldBe json("""["foo.data"]""")
                }

                Then("nothing is prepended or matched on a field") {
                    page shouldNotContainKey "prependProps"
                    page shouldNotContainKey "matchPropsOn"
                }
            }
        }

        Given("a page with a merged value whose data is appended and matched on its id") {
            When("a browser visits it") {
                val page = pageWithFoo { merge(emptyMap<String, List<Int>>()).appendAt("data").matchOn("data.id") }

                Then("the data is appended") {
                    page.at("/mergeProps") shouldBe json("""["foo.data"]""")
                }

                Then("the data items are matched on their id") {
                    page.at("/matchPropsOn") shouldBe json("""["foo.data.id"]""")
                }

                Then("nothing is prepended") {
                    page shouldNotContainKey "prependProps"
                }
            }
        }

        Given("a page with a merged value whose data is prepended") {
            When("a browser visits it") {
                val page = pageWithFoo { merge(emptyMap<String, List<Int>>()).prependAt("data") }

                Then("the data is prepended") {
                    page.at("/prependProps") shouldBe json("""["foo.data"]""")
                }

                Then("nothing is appended or matched on a field") {
                    page shouldNotContainKey "mergeProps"
                    page shouldNotContainKey "matchPropsOn"
                }
            }
        }

        Given("a page with a merged value whose data is prepended and matched on its id") {
            When("a browser visits it") {
                val page = pageWithFoo { merge(emptyMap<String, List<Int>>()).prependAt("data").matchOn("data.id") }

                Then("the data is prepended") {
                    page.at("/prependProps") shouldBe json("""["foo.data"]""")
                }

                Then("the data items are matched on their id") {
                    page.at("/matchPropsOn") shouldBe json("""["foo.data.id"]""")
                }

                Then("nothing is appended") {
                    page shouldNotContainKey "mergeProps"
                }
            }
        }

        Given("a page with a merged value whose data and items are appended") {
            When("a browser visits it") {
                val page = pageWithFoo { merge(emptyMap<String, List<Int>>()).appendAt("data").appendAt("items") }

                Then("the data and the items are appended, in order") {
                    page.at("/mergeProps") shouldBe json("""["foo.data","foo.items"]""")
                }

                Then("nothing is prepended or matched on a field") {
                    page shouldNotContainKey "prependProps"
                    page shouldNotContainKey "matchPropsOn"
                }
            }
        }

        Given("a page with a merged value whose data, matched on id, and items, matched on uid, are appended") {
            When("a browser visits it") {
                val page = pageWithFoo {
                    merge(emptyMap<String, List<Int>>())
                        .appendAt("data")
                        .matchOn("data.id")
                        .appendAt("items")
                        .matchOn("items.uid")
                }

                Then("the data and the items are appended, in order") {
                    page.at("/mergeProps") shouldBe json("""["foo.data","foo.items"]""")
                }

                Then("the data is matched on id and the items on uid") {
                    page.at("/matchPropsOn") shouldBe json("""["foo.data.id","foo.items.uid"]""")
                }

                Then("nothing is prepended") {
                    page shouldNotContainKey "prependProps"
                }
            }
        }

        Given("a page with a merged value whose data and items are prepended") {
            When("a browser visits it") {
                val page = pageWithFoo { merge(emptyMap<String, List<Int>>()).prependAt("data").prependAt("items") }

                Then("the data and the items are prepended, in order") {
                    page.at("/prependProps") shouldBe json("""["foo.data","foo.items"]""")
                }

                Then("nothing is appended or matched on a field") {
                    page shouldNotContainKey "mergeProps"
                    page shouldNotContainKey "matchPropsOn"
                }
            }
        }

        Given("a page with a merged value whose data, matched on id, and items, matched on uid, are prepended") {
            When("a browser visits it") {
                val page = pageWithFoo {
                    merge(emptyMap<String, List<Int>>())
                        .prependAt("data")
                        .matchOn("data.id")
                        .prependAt("items")
                        .matchOn("items.uid")
                }

                Then("the data and the items are prepended, in order") {
                    page.at("/prependProps") shouldBe json("""["foo.data","foo.items"]""")
                }

                Then("the data is matched on id and the items on uid") {
                    page.at("/matchPropsOn") shouldBe json("""["foo.data.id","foo.items.uid"]""")
                }

                Then("nothing is appended") {
                    page shouldNotContainKey "mergeProps"
                }
            }
        }

        Given("a page with a merged value that appends four lists and prepends four others, some matched on a field") {
            When("a browser visits it") {
                val page = pageWithFoo {
                    merge(emptyMap<String, List<Int>>())
                        .appendAt("data")
                        .appendAt("users")
                        .matchOn("users.id")
                        .appendAt("items")
                        .matchOn("items.uid")
                        .appendAt("posts")
                        .prependAt("categories")
                        .prependAt("companies")
                        .matchOn("companies.id")
                        .prependAt("tags")
                        .matchOn("tags.name")
                        .prependAt("comments")
                }

                Then("the data, users, items and posts are appended, in order") {
                    page.at("/mergeProps") shouldBe json("""["foo.data","foo.users","foo.items","foo.posts"]""")
                }

                Then("the categories, companies, tags and comments are prepended, in order") {
                    page.at("/prependProps") shouldBe
                        json("""["foo.categories","foo.companies","foo.tags","foo.comments"]""")
                }

                Then("the users, items, companies and tags are matched on their fields, in order") {
                    page.at("/matchPropsOn") shouldBe
                        json("""["foo.users.id","foo.items.uid","foo.companies.id","foo.tags.name"]""")
                }
            }
        }

        Given("a page whose feed of nested props is merged") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(
                        key = "feed",
                        value = merge(
                            props {
                                put(key = "posts", value = listOf(1, 2))
                                put(key = "page", value = 1)
                            },
                        ),
                    )
                }

                Then("the feed holds its props") {
                    page.at("/props/feed") shouldBe json("""{"posts":[1,2],"page":1}""")
                }

                Then("the feed is appended at its root") {
                    page.at("/mergeProps") shouldBe json("""["feed"]""")
                }
            }
        }

        Given("a page that puts a merged lazy prop whose lambda returns nested props") {
            When("a browser visits it") {
                val refusal = refusalWhenPutting {
                    put(key = "foo", value = merge(lazy { props { put(key = "bar", value = 1) } }).appendAt("bar"))
                }

                Then("putting the prop fails with a message that names its key") {
                    refusal shouldBe StringNode.valueOf(
                        "The Inertia prop foo cannot be put: the lambda of lazy { } returns a Prop. " +
                            "Return a serializable value from it, or put the Prop itself.",
                    )
                }
            }
        }

        Given("a page that puts a merge prop whose lambda returns nested props") {
            When("a browser visits it") {
                val refusal = refusalWhenPutting {
                    put(key = "foo", value = merge { props { put(key = "bar", value = 1) } })
                }

                Then("putting the prop fails with a message that names its key") {
                    refusal shouldBe StringNode.valueOf(
                        "The Inertia prop foo cannot be put: the lambda of merge { } returns a Prop. " +
                            "Return a serializable value from it, or put the Prop itself.",
                    )
                }
            }
        }

        Given("a merged value that is loaded once, kept as custom-key and expiring in 60 seconds, at noon") {
            When("a browser visits it") {
                val page = pageOnFirstVisitAtNoon {
                    put(
                        key = "foo",
                        value = merge {
                            emptyList<Int>()
                        }.once().onceKey("custom-key").expiresIn(60.seconds),
                    )
                }

                Then("the value is appended") {
                    page.at("/mergeProps") shouldBe json("""["foo"]""")
                }

                Then("the value is listed as loaded once under custom-key, expiring a minute after noon") {
                    page.at("/onceProps") shouldBe json("""{"custom-key":{"prop":"foo","expiresAt":1796558460000}}""")
                }
            }
        }

        Given("a page with a deeply merged value that a lambda loads, next to other") {
            fun deeplyMergedFooAndOther(loaded: LoadedProps): PropsBuilder.() -> Unit = {
                put(key = "foo", value = deepMerge { loaded.track(name = "foo", value = "A merge prop value") })
                put(key = "other", value = "value")
            }

            When("a browser visits it") {
                val page = pageOnFirstVisit(deeplyMergedFooAndOther(LoadedProps()))

                Then("the value is loaded") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("A merge prop value")
                }

                Then("the value is merged deeply") {
                    page.at("/deepMergeProps") shouldBe json("""["foo"]""")
                }
            }

            When("a partial reload asks only for other") {
                val loaded = LoadedProps()
                val page = pageOnPartialReload(only = "other", props = deeplyMergedFooAndOther(loaded))

                Then("the lambda never runs") {
                    loaded.names.shouldBeEmpty()
                }

                Then("the page holds other but not the value") {
                    page.at("/props") shouldBe json("""{"errors":{},"other":"value"}""")
                }
            }
        }

        Given("a page that puts a deep merge prop whose lambda returns nested props") {
            When("a browser visits it") {
                val refusal = refusalWhenPutting {
                    put(key = "foo", value = deepMerge { props { put(key = "bar", value = 1) } })
                }

                Then("putting the prop fails with a message that names its key") {
                    refusal shouldBe StringNode.valueOf(
                        "The Inertia prop foo cannot be put: the lambda of deepMerge { } returns a Prop. " +
                            "Return a serializable value from it, or put the Prop itself.",
                    )
                }
            }
        }

        Given("a page with a deeply merged value that is loaded lazily") {
            When("a browser visits it") {
                val page = pageOnFirstVisit { put(key = "foo", value = deepMerge(lazy { "A merge prop value" })) }

                Then("the value is loaded") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("A merge prop value")
                }

                Then("the value is merged deeply") {
                    page.at("/deepMergeProps") shouldBe json("""["foo"]""")
                }
            }
        }

        Given("a page with a deeply merged plain map") {
            When("a browser visits it") {
                val page = pageOnFirstVisit { put(key = "foo", value = deepMerge(mapOf("key" to "value"))) }

                Then("the map is sent") {
                    page.at("/props/foo") shouldBe json("""{"key":"value"}""")
                }

                Then("the map is merged deeply, and not appended") {
                    page.at("/deepMergeProps") shouldBe json("""["foo"]""")
                    page shouldNotContainKey "mergeProps"
                }
            }
        }

        Given("a page with a merged map matched on its key") {
            When("a browser visits it") {
                val page = pageOnFirstVisit { put(key = "foo", value = merge(mapOf("key" to "value")).matchOn("key")) }

                Then("the map is matched on its key") {
                    page.at("/matchPropsOn") shouldBe json("""["foo.key"]""")
                }
            }
        }

        Given("a page with a merged map matched on its key and on another key") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(key = "foo", value = merge(mapOf("key" to "value")).matchOn("key", "anotherKey"))
                }

                Then("the map is matched on both keys, in order") {
                    page.at("/matchPropsOn") shouldBe json("""["foo.key","foo.anotherKey"]""")
                }
            }
        }

        Given("a page with a lazily loaded value matched on its id but never merged") {
            When("a browser visits it") {
                val page = pageOnFirstVisit { put(key = "foo", value = lazy { listOf(1) }.matchOn("id")) }

                Then("nothing is matched on a field, because the value is not merged") {
                    page shouldNotContainKey "matchPropsOn"
                }
            }
        }

        Given("a page with a user and merged foo and bar") {
            When("a browser visits it for the first time") {
                val response = pageWithAUser {
                    put(key = "foo", value = merge("foo value"))
                    put(key = "bar", value = merge("bar value"))
                }

                Then("the HTML holds the page with foo and bar appended, in order") {
                    response.body shouldBe
                        """<script data-page="app" type="application/json">""" +
                        """{"component":"User\/Edit","props":{"errors":{},"user":{"name":"Jonathan"},""" +
                        """"foo":"foo value","bar":"bar value"},""" +
                        """"url":"\/user\/123","version":"123","sharedProps":["errors"],"mergeProps":["foo","bar"]}""" +
                        """</script><div id="app"></div>"""
                }
            }
        }

        Given("a page with a user, a prepended foo and a merged bar") {
            When("a browser visits it for the first time") {
                val response = pageWithAUser {
                    put(key = "foo", value = merge("foo value").prepend())
                    put(key = "bar", value = merge("bar value"))
                }

                Then("the HTML holds the page with bar appended and foo prepended") {
                    response.body shouldBe
                        """<script data-page="app" type="application/json">""" +
                        """{"component":"User\/Edit","props":{"errors":{},"user":{"name":"Jonathan"},""" +
                        """"foo":"foo value","bar":"bar value"},""" +
                        """"url":"\/user\/123","version":"123","sharedProps":["errors"],""" +
                        """"mergeProps":["bar"],"prependProps":["foo"]}""" +
                        """</script><div id="app"></div>"""
                }
            }
        }

        Given("a page with a user, a foo whose data is appended and a bar whose data.items are prepended") {
            When("a browser visits it for the first time") {
                val response = pageWithAUser {
                    put(
                        key = "foo",
                        value = merge(mapOf("data" to listOf(mapOf("id" to 1), mapOf("id" to 2)))).appendAt("data"),
                    )
                    put(
                        key = "bar",
                        value = merge(mapOf("data" to mapOf("items" to listOf(mapOf("uuid" to 1), mapOf("uuid" to 2)))))
                            .prependAt("data.items"),
                    )
                }

                Then("the HTML holds the page with foo.data appended and bar.data.items prepended") {
                    response.body shouldBe
                        """<script data-page="app" type="application/json">""" +
                        """{"component":"User\/Edit","props":{"errors":{},"user":{"name":"Jonathan"},""" +
                        """"foo":{"data":[{"id":1},{"id":2}]},"bar":{"data":{"items":[{"uuid":1},{"uuid":2}]}}},""" +
                        """"url":"\/user\/123","version":"123","sharedProps":["errors"],""" +
                        """"mergeProps":["foo.data"],"prependProps":["bar.data.items"]}""" +
                        """</script><div id="app"></div>"""
                }
            }
        }

        Given("a page with a user, a foo appended at data by id and a bar prepended at data.items by uuid") {
            When("a browser visits it for the first time") {
                val response = pageWithAUser {
                    put(
                        key = "foo",
                        value = merge(mapOf("data" to listOf(mapOf("id" to 1), mapOf("id" to 2))))
                            .appendAt("data")
                            .matchOn("data.id"),
                    )
                    put(
                        key = "bar",
                        value = merge(mapOf("data" to mapOf("items" to listOf(mapOf("uuid" to 1), mapOf("uuid" to 2)))))
                            .prependAt("data.items")
                            .matchOn("data.items.uuid"),
                    )
                }

                Then("the HTML holds the page with the merge paths and the fields they are matched on") {
                    response.body shouldBe
                        """<script data-page="app" type="application/json">""" +
                        """{"component":"User\/Edit","props":{"errors":{},"user":{"name":"Jonathan"},""" +
                        """"foo":{"data":[{"id":1},{"id":2}]},"bar":{"data":{"items":[{"uuid":1},{"uuid":2}]}}},""" +
                        """"url":"\/user\/123","version":"123","sharedProps":["errors"],""" +
                        """"mergeProps":["foo.data"],"prependProps":["bar.data.items"],""" +
                        """"matchPropsOn":["foo.data.id","bar.data.items.uuid"]}""" +
                        """</script><div id="app"></div>"""
                }
            }
        }

        Given("a page with a user and deeply merged foo and bar") {
            When("a browser visits it for the first time") {
                val response = pageWithAUser {
                    put(key = "foo", value = deepMerge("foo value"))
                    put(key = "bar", value = merge("bar value").deepMerge())
                }

                Then("the HTML holds the page with foo and bar merged deeply, in order") {
                    response.body shouldBe
                        """<script data-page="app" type="application/json">""" +
                        """{"component":"User\/Edit","props":{"errors":{},"user":{"name":"Jonathan"},""" +
                        """"foo":"foo value","bar":"bar value"},""" +
                        """"url":"\/user\/123","version":"123","sharedProps":["errors"],""" +
                        """"deepMergeProps":["foo","bar"]}""" +
                        """</script><div id="app"></div>"""
                }
            }
        }

        Given("a page with a user, and foo and bar merged deeply and matched on their keys") {
            When("a browser visits it for the first time") {
                val response = pageWithAUser {
                    put(key = "foo", value = merge("foo value").matchOn("foo-key").deepMerge())
                    put(key = "bar", value = merge("bar value").matchOn("bar-key").deepMerge())
                }

                Then("the HTML holds the page with foo and bar merged deeply, and the keys they are matched on") {
                    response.body shouldBe
                        """<script data-page="app" type="application/json">""" +
                        """{"component":"User\/Edit","props":{"errors":{},"user":{"name":"Jonathan"},""" +
                        """"foo":"foo value","bar":"bar value"},""" +
                        """"url":"\/user\/123","version":"123","sharedProps":["errors"],""" +
                        """"deepMergeProps":["foo","bar"],"matchPropsOn":["foo.foo-key","bar.bar-key"]}""" +
                        """</script><div id="app"></div>"""
                }
            }
        }

        Given("a page with a user, a deferred foo that is merged and a merged bar") {
            When("a browser visits it for the first time") {
                val response = pageWithAUser {
                    put(key = "foo", value = deferred(group = "default") { "foo value" }.merge())
                    put(key = "bar", value = merge("bar value"))
                }

                Then("the HTML holds the page without foo, with foo and bar appended and foo deferred") {
                    response.body shouldBe
                        """<script data-page="app" type="application/json">""" +
                        """{"component":"User\/Edit","props":{"errors":{},"user":{"name":"Jonathan"},""" +
                        """"bar":"bar value"},""" +
                        """"url":"\/user\/123","version":"123","sharedProps":["errors"],""" +
                        """"mergeProps":["foo","bar"],"deferredProps":{"default":["foo"]}}""" +
                        """</script><div id="app"></div>"""
                }
            }
        }

        Given("a page with a user, a deferred foo that is merged deeply and a deeply merged bar") {
            When("a browser visits it for the first time") {
                val response = pageWithAUser {
                    put(key = "foo", value = deferred(group = "default") { "foo value" }.deepMerge())
                    put(key = "bar", value = merge("bar value").deepMerge())
                }

                Then("the HTML holds the page without foo, with foo and bar merged deeply and foo deferred") {
                    response.body shouldBe
                        """<script data-page="app" type="application/json">""" +
                        """{"component":"User\/Edit","props":{"errors":{},"user":{"name":"Jonathan"},""" +
                        """"bar":"bar value"},""" +
                        """"url":"\/user\/123","version":"123","sharedProps":["errors"],""" +
                        """"deepMergeProps":["foo","bar"],"deferredProps":{"default":["foo"]}}""" +
                        """</script><div id="app"></div>"""
                }
            }
        }

        Given("a page with a user and merged foo and bar, reloaded partially") {
            fun editUserWithMergedFooAndBar(headers: Map<String, String>) = pageWithAUser(
                headers = headers + ("X-Inertia-Version" to "123"),
            ) {
                put(key = "foo", value = merge("foo value"))
                put(key = "bar", value = merge("bar value"))
            }.page

            When("a partial reload asks for the user") {
                val page = editUserWithMergedFooAndBar(partialReload(component = "User/Edit", only = "user"))

                Then("the page holds the user but neither foo nor bar") {
                    page.at("/props") shouldBe json("""{"errors":{},"user":{"name":"Jonathan"}}""")
                }

                Then("nothing is merged") {
                    page shouldNotContainKey "mergeProps"
                }
            }

            When("a partial reload asks for everything except foo") {
                val page = editUserWithMergedFooAndBar(partialReload(component = "User/Edit", except = "foo"))

                Then("the page holds the user and bar, but not foo") {
                    page.at("/props") shouldBe json("""{"errors":{},"user":{"name":"Jonathan"},"bar":"bar value"}""")
                }

                Then("only bar is appended") {
                    page.at("/mergeProps") shouldBe json("""["bar"]""")
                }
            }

            When("a partial reload asks for foo and resets it") {
                val page = editUserWithMergedFooAndBar(
                    partialReload(component = "User/Edit", only = "foo", reset = "foo"),
                )

                Then("the page holds foo, but not bar") {
                    page.at("/props") shouldBe json("""{"errors":{},"foo":"foo value"}""")
                }

                Then("nothing is merged, so the client replaces foo") {
                    page shouldNotContainKey "mergeProps"
                }
            }
        }
    })
