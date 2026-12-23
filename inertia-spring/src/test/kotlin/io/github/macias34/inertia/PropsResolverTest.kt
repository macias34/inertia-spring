package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.springframework.web.servlet.function.router
import tools.jackson.databind.JsonNode
import tools.jackson.databind.node.BooleanNode
import tools.jackson.databind.node.IntNode
import tools.jackson.databind.node.JsonNodeFactory
import tools.jackson.databind.node.LongNode
import tools.jackson.databind.node.ObjectNode
import tools.jackson.databind.node.StringNode

class PropsResolverTest :
    BehaviorSpec({
        Given("a page whose auth is loaded lazily as a whole") {
            When("a browser visits it") {
                val page = pageOnFirstVisit { put(key = "auth", value = lazy { mapOf("user" to "Jonathan") }) }

                Then("auth holds the loaded user") {
                    page.at("/props/auth") shouldBe json("""{"user":"Jonathan"}""")
                }
            }
        }

        Given("a page whose auth holds a lazily loaded user") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(key = "auth", value = props { put(key = "user", value = lazy { "Jonathan" }) })
                }

                Then("the user is loaded inside auth") {
                    page.at("/props/auth") shouldBe json("""{"user":"Jonathan"}""")
                }
            }
        }

        Given("a page whose auth holds a user that is always sent") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(key = "auth", value = props { put(key = "user", value = always { "Jonathan" }) })
                }

                Then("the user is sent with the page") {
                    page.at("/props/auth") shouldBe json("""{"user":"Jonathan"}""")
                }
            }
        }

        Given("a page whose auth holds a user and optional permissions") {
            fun authWithOptionalPermissions(loaded: LoadedProps): PropsBuilder.() -> Unit = {
                put(
                    key = "auth",
                    value = props {
                        put(key = "user", value = "Jonathan")
                        put(
                            key = "permissions",
                            value = optional {
                                loaded.track(name = "permissions", value = listOf("admin"))
                            },
                        )
                    },
                )
            }

            When("a browser visits it") {
                val loaded = LoadedProps()
                val page = pageOnFirstVisit(authWithOptionalPermissions(loaded))

                Then("auth holds only the user") {
                    page.at("/props/auth") shouldBe json("""{"user":"Jonathan"}""")
                }

                Then("the permissions are never loaded") {
                    loaded.names.shouldBeEmpty()
                }
            }

            When("a partial reload asks for auth.permissions") {
                val page =
                    pageOnPartialReload(only = "auth.permissions", props = authWithOptionalPermissions(LoadedProps()))

                Then("auth holds the loaded permissions and nothing else") {
                    page.at("/props/auth") shouldBe json("""{"permissions":["admin"]}""")
                }
            }
        }

        Given("a page whose auth holds a user and deferred notifications") {
            fun authWithDeferredNotifications(loaded: LoadedProps): PropsBuilder.() -> Unit = {
                put(
                    key = "auth",
                    value = props {
                        put(key = "user", value = "Jonathan")
                        put(
                            key = "notifications",
                            value = deferred { loaded.track(name = "notifications", value = listOf("new message")) },
                        )
                    },
                )
            }

            When("a browser visits it") {
                val loaded = LoadedProps()
                val page = pageOnFirstVisit(authWithDeferredNotifications(loaded))

                Then("auth holds only the user") {
                    page.at("/props/auth") shouldBe json("""{"user":"Jonathan"}""")
                }

                Then("the notifications are listed in the default group by their full path") {
                    page.at("/deferredProps") shouldBe json("""{"default":["auth.notifications"]}""")
                }

                Then("the notifications are never loaded") {
                    loaded.names.shouldBeEmpty()
                }
            }

            When("a partial reload asks for auth.notifications") {
                val page = pageOnPartialReload(
                    only = "auth.notifications",
                    props = authWithDeferredNotifications(LoadedProps()),
                )

                Then("auth holds the loaded notifications") {
                    page.at("/props/auth") shouldBe json("""{"notifications":["new message"]}""")
                }

                Then("nothing is listed as deferred") {
                    page shouldNotContainKey "deferredProps"
                }
            }
        }

        Given("a page whose deferred notifications fail to load and are rescued") {
            When("a partial reload asks for auth.notifications") {
                val page = pageOnPartialReload(only = "auth.notifications") {
                    put(
                        key = "auth",
                        value = props {
                            put(
                                key = "notifications",
                                value = deferred<List<String>> { error("Rescue this deferred prop") }.rescue(),
                            )
                        },
                    )
                }

                Then("the notifications are left out of auth") {
                    page.at("/props/auth") shouldBe json("""{}""")
                }

                Then("the notifications are listed as rescued by their full path") {
                    page.at("/rescuedProps") shouldBe json("""["auth.notifications"]""")
                }
            }
        }

        Given("a page whose deferred notifications are rescued, and whose loading thread is interrupted") {
            When("a partial reload asks for the notifications") {
                val failure = runCatching {
                    pageOnPartialReload(only = "notifications") {
                        put(
                            key = "notifications",
                            value = deferred<List<String>> { throw InterruptedException("Stop loading") }.rescue(),
                        )
                    }
                }.exceptionOrNull()
                val threadWasInterrupted = Thread.interrupted()

                Then("the interruption is not rescued, it reaches the caller") {
                    failure?.causeChain().orEmpty().any { it is InterruptedException } shouldBe true
                }

                Then("the thread stays interrupted") {
                    threadWasInterrupted shouldBe true
                }
            }
        }

        Given("a page with a name, optional permissions and deferred notifications") {
            When("a browser visits it") {
                val loaded = LoadedProps()
                val page = pageOnFirstVisit {
                    put(key = "name", value = "Jonathan")
                    put(
                        key = "permissions",
                        value = optional {
                            loaded.track(name = "permissions", value = listOf("admin"))
                        },
                    )
                    put(
                        key = "notifications",
                        value = deferred {
                            loaded.track(name = "notifications", value = listOf("You have a new follower"))
                        },
                    )
                }

                Then("only the name is sent") {
                    page.at("/props") shouldBe json("""{"errors":{},"name":"Jonathan"}""")
                }

                Then("neither the permissions nor the notifications are loaded") {
                    loaded.names.shouldBeEmpty()
                }
            }
        }

        Given("a page whose auth holds a user and errors that are always sent") {
            When("a partial reload asks for auth.user") {
                val page = pageOnPartialReload(only = "auth.user") {
                    put(
                        key = "auth",
                        value = props {
                            put(key = "user", value = "Jonathan")
                            put(key = "errors", value = always { mapOf("name" to "required") })
                        },
                    )
                }

                Then("auth holds the user and the errors") {
                    page.at("/props/auth") shouldBe json("""{"user":"Jonathan","errors":{"name":"required"}}""")
                }
            }
        }

        Given("a page with other and errors that are always sent") {
            When("a partial reload asks for other") {
                val page = pageOnPartialReload(only = "other") {
                    put(key = "other", value = "value")
                    put(key = "errors", value = always { mapOf("name" to "required") })
                }

                Then("the page holds other and the errors") {
                    page.at("/props") shouldBe json("""{"errors":{"name":"required"},"other":"value"}""")
                }
            }
        }

        Given("a page whose auth is a plain map with a user and a token") {
            val plainAuth: PropsBuilder.() -> Unit = {
                put(key = "auth", value = mapOf("user" to "Jonathan", "token" to "secret"))
            }

            When("a partial reload asks for auth except auth.token") {
                val page = pageOnPartialReload(only = "auth", except = "auth.token", props = plainAuth)

                Then("auth holds only the user") {
                    page.at("/props/auth") shouldBe json("""{"user":"Jonathan"}""")
                }
            }

            When("a partial reload asks for auth.user") {
                val page = pageOnPartialReload(only = "auth.user", props = plainAuth)

                Then("auth holds only the user") {
                    page.at("/props/auth") shouldBe json("""{"user":"Jonathan"}""")
                }
            }

            When("a partial reload asks for auth") {
                val page = pageOnPartialReload(only = "auth", props = plainAuth)

                Then("auth holds the user and the token") {
                    page.at("/props/auth") shouldBe json("""{"user":"Jonathan","token":"secret"}""")
                }
            }
        }

        Given("a page with a plain list of tags") {
            When("a partial reload asks for tags.1") {
                val page = pageOnPartialReload(only = "tags.1") { put(key = "tags", value = listOf("a", "b", "c")) }

                Then("the tags hold only the second tag, under its index") {
                    page.at("/props/tags") shouldBe json("""{"1":"b"}""")
                }
            }
        }

        Given("a page whose auth, with a user and a token, is loaded lazily") {
            When("a partial reload asks for auth.user") {
                val page = pageOnPartialReload(only = "auth.user") {
                    put(key = "auth", value = lazy { mapOf("user" to "Jonathan", "token" to "secret") })
                }

                Then("auth is sent whole, as it was loaded") {
                    page.at("/props/auth") shouldBe json("""{"user":"Jonathan","token":"secret"}""")
                }
            }
        }

        Given("a page with errors on name and email that are always sent as a plain map") {
            When("a partial reload asks for errors.name") {
                val page = pageOnPartialReload(only = "errors.name") {
                    put(key = "errors", value = always(mapOf("name" to "required", "email" to "required")))
                }

                Then("the errors are sent whole") {
                    page.at("/props/errors") shouldBe json("""{"name":"required","email":"required"}""")
                }
            }
        }

        Given("a page with deferred stats loaded as a map with a total and an average") {
            When("a partial reload asks for stats.total") {
                val page = pageOnPartialReload(only = "stats.total") {
                    put(key = "stats", value = deferred { mapOf("total" to 3, "average" to 2) })
                }

                Then("the stats are sent whole, as they were loaded") {
                    page.at("/props/stats") shouldBe json("""{"total":3,"average":2}""")
                }
            }
        }

        Given("a dashboard with stats, a merged feed, deferred notifications and optional settings") {
            val dashboard: PropsBuilder.() -> Unit = {
                put(
                    key = "dashboard",
                    value = props {
                        put(key = "stats", value = "visible")
                        put(key = "feed", value = merge(listOf(Post(id = 1))))
                        put(key = "notifications", value = deferred { listOf("msg") })
                        put(key = "settings", value = optional { mapOf("theme" to "dark") })
                    },
                )
            }

            When("a browser visits it") {
                val page = pageOnFirstVisit(dashboard)

                Then("the dashboard holds the stats and the feed") {
                    page.at("/props/dashboard") shouldBe json("""{"stats":"visible","feed":[{"id":1}]}""")
                }

                Then("the feed is appended") {
                    page.at("/mergeProps") shouldBe json("""["dashboard.feed"]""")
                }

                Then("the notifications are listed as deferred") {
                    page.at("/deferredProps") shouldBe json("""{"default":["dashboard.notifications"]}""")
                }
            }

            When("Inertia visits it without asking for a partial reload") {
                val page = pageOnInertiaVisit(dashboard)

                Then("the dashboard holds the stats and the feed") {
                    page.at("/props/dashboard") shouldBe json("""{"stats":"visible","feed":[{"id":1}]}""")
                }

                Then("the feed is appended") {
                    page.at("/mergeProps") shouldBe json("""["dashboard.feed"]""")
                }

                Then("the notifications are listed as deferred") {
                    page.at("/deferredProps") shouldBe json("""{"default":["dashboard.notifications"]}""")
                }
            }

            When("a partial reload asks for the dashboard") {
                val page = pageOnPartialReload(only = "dashboard", props = dashboard)

                Then("the dashboard holds every prop inside it, loaded") {
                    page.at("/props/dashboard") shouldBe json(
                        """{"stats":"visible","feed":[{"id":1}],"notifications":["msg"],"settings":{"theme":"dark"}}""",
                    )
                }

                Then("nothing is listed as deferred") {
                    page shouldNotContainKey "deferredProps"
                }
            }
        }

        Given("a page whose auth holds deferred notifications and messages in the sidebar group") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(
                        key = "auth",
                        value = props {
                            put(key = "notifications", value = deferred(group = "sidebar") { emptyList<String>() })
                            put(key = "messages", value = deferred(group = "sidebar") { emptyList<String>() })
                        },
                    )
                }

                Then("both are listed in the sidebar group, in order") {
                    page.at("/deferredProps") shouldBe json("""{"sidebar":["auth.notifications","auth.messages"]}""")
                }
            }
        }

        Given("a page with a feed of merged posts and other") {
            When("a partial reload asks for feed and other, except feed") {
                val page = pageOnPartialReload(only = "feed,other", except = "feed") {
                    put(key = "feed", value = props { put(key = "posts", value = merge(listOf(Post(id = 1)))) })
                    put(key = "other", value = "value")
                }

                Then("the page holds other but not the feed") {
                    page.at("/props") shouldBe json("""{"errors":{},"other":"value"}""")
                }

                Then("nothing is merged") {
                    page shouldNotContainKey "mergeProps"
                }
            }
        }

        Given("a page whose app.auth holds deferred notifications in the alerts group") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(
                        key = "app",
                        value = props {
                            put(
                                key = "auth",
                                value = props {
                                    put(
                                        key = "notifications",
                                        value = deferred(group = "alerts") {
                                            emptyList<String>()
                                        },
                                    )
                                },
                            )
                        },
                    )
                }

                Then("app.auth is sent empty") {
                    page.at("/props/app") shouldBe json("""{"auth":{}}""")
                }

                Then("the notifications are listed in the alerts group by their full path") {
                    page.at("/deferredProps") shouldBe json("""{"alerts":["app.auth.notifications"]}""")
                }
            }
        }

        Given("a page whose app.auth holds optional permissions") {
            When("a partial reload asks for app.auth.permissions") {
                val page = pageOnPartialReload(only = "app.auth.permissions") {
                    put(
                        key = "app",
                        value = props {
                            put(
                                key = "auth",
                                value = props {
                                    put(key = "permissions", value = optional { listOf("admin") })
                                },
                            )
                        },
                    )
                }

                Then("the permissions are loaded deep inside app") {
                    page.at("/props/app") shouldBe json("""{"auth":{"permissions":["admin"]}}""")
                }
            }
        }

        Given("a page with a deferred foo and a nested a next to a deferred c") {
            val mixedDepths: PropsBuilder.() -> Unit = {
                put(key = "foo", value = deferred { "bar" })
                put(
                    key = "nested",
                    value = props {
                        put(key = "a", value = "b")
                        put(key = "c", value = deferred { "d" })
                    },
                )
            }

            When("a browser visits it") {
                val page = pageOnFirstVisit(mixedDepths)

                Then("the page holds only nested.a") {
                    page.at("/props") shouldBe json("""{"errors":{},"nested":{"a":"b"}}""")
                }

                Then("foo and nested.c are listed as deferred, in order") {
                    page.at("/deferredProps") shouldBe json("""{"default":["foo","nested.c"]}""")
                }
            }

            When("a partial reload asks for foo and nested.c") {
                val page = pageOnPartialReload(only = "foo,nested.c", props = mixedDepths)

                Then("foo and nested.c are loaded, and nested.a is left out") {
                    page.at("/props/foo") shouldBe StringNode.valueOf("bar")
                    page.at("/props/nested") shouldBe json("""{"c":"d"}""")
                }

                Then("nothing is listed as deferred") {
                    page shouldNotContainKey "deferredProps"
                }
            }
        }

        Given("a page whose auth holds a user, and lazily loaded permissions under auth.user.permissions") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(
                        key = "auth",
                        value = mapOf("user" to mapOf("name" to "Jonathan Reinink", "email" to "jonathan@example.com")),
                    )
                    put(key = "auth.user.permissions", value = lazy { listOf("edit-posts", "delete-posts") })
                }

                Then("the permissions join the user") {
                    page.at("/props/auth") shouldBe json(
                        """{"user":{"name":"Jonathan Reinink","email":"jonathan@example.com",""" +
                            """"permissions":["edit-posts","delete-posts"]}}""",
                    )
                }

                Then("the dotted key is not sent as a prop of its own") {
                    page.at("/props") shouldNotContainKey "auth.user.permissions"
                }
            }
        }

        Given("a page whose auth is loaded lazily, and lazily loaded permissions under auth.user.permissions") {
            val lazyAuthWithPermissions: PropsBuilder.() -> Unit = {
                put(
                    key = "auth",
                    value = lazy {
                        mapOf("user" to mapOf("name" to "Jonathan Reinink", "email" to "jonathan@example.com"))
                    },
                )
                put(key = "auth.user.permissions", value = lazy { listOf("edit-posts", "delete-posts") })
            }

            When("a browser visits it") {
                val page = pageOnFirstVisit(lazyAuthWithPermissions)

                Then("the permissions join the loaded user") {
                    page.at("/props/auth") shouldBe json(
                        """{"user":{"name":"Jonathan Reinink","email":"jonathan@example.com",""" +
                            """"permissions":["edit-posts","delete-posts"]}}""",
                    )
                }
            }

            When("a partial reload asks for auth.user.permissions") {
                val page = pageOnPartialReload(only = "auth.user.permissions", props = lazyAuthWithPermissions)

                Then("auth is filtered like a plain map, so the user holds only the permissions") {
                    page.at("/props/auth") shouldBe json("""{"user":{"permissions":["edit-posts","delete-posts"]}}""")
                }
            }
        }

        Given("a page whose auth holds a user, and optional permissions under auth.user.permissions") {
            val authWithOptionalPermissions: PropsBuilder.() -> Unit = {
                put(
                    key = "auth",
                    value = mapOf("user" to mapOf("name" to "Jonathan Reinink", "email" to "jonathan@example.com")),
                )
                put(key = "auth.user.permissions", value = optional { listOf("edit-posts", "delete-posts") })
            }

            When("a browser visits it") {
                val page = pageOnFirstVisit(authWithOptionalPermissions)

                Then("the user is sent without the permissions") {
                    page.at("/props/auth") shouldBe
                        json("""{"user":{"name":"Jonathan Reinink","email":"jonathan@example.com"}}""")
                }

                Then("the dotted key is not sent as a prop of its own") {
                    page.at("/props") shouldNotContainKey "auth.user.permissions"
                }
            }

            When("a partial reload asks for auth.user.permissions") {
                val page = pageOnPartialReload(only = "auth.user.permissions", props = authWithOptionalPermissions)

                Then("the user holds only the loaded permissions") {
                    page.at("/props/auth") shouldBe json("""{"user":{"permissions":["edit-posts","delete-posts"]}}""")
                }

                Then("the dotted key is not sent as a prop of its own") {
                    page.at("/props") shouldNotContainKey "auth.user.permissions"
                }
            }
        }

        Given("a page with a, b and c.d, a lazy e with e.f under it, and lazily shared props, all tracked") {
            When("a partial reload asks for a") {
                val loaded = LoadedProps()
                val response = inertiaApp(
                    config = InertiaConfig(
                        rootView = bodyOnlyRootView,
                        share = {
                            put(
                                key = "sharedByTheApp",
                                value = lazy {
                                    loaded.track(name = "sharedByTheApp", value = 1)
                                },
                            )
                        },
                    ),
                    routes = router {
                        GET("/") { request ->
                            request.inertiaShare {
                                put(
                                    key = "sharedByTheRoute",
                                    value = lazy {
                                        loaded.track(name = "sharedByTheRoute", value = 2)
                                    },
                                )
                            }
                            request.inertia(component = COMPONENT) {
                                put(key = "a", value = lazy { loaded.track(name = "a", value = "A") })
                                put(key = "b", value = lazy { loaded.track(name = "b", value = "B") })
                                put(
                                    key = "c",
                                    value = props {
                                        put(key = "d", value = lazy { loaded.track(name = "c.d", value = "D") })
                                    },
                                )
                                put(key = "e", value = lazy { loaded.track(name = "e", value = mapOf("x" to 1)) })
                                put(key = "e.f", value = lazy { loaded.track(name = "e.f", value = "F") })
                            }
                        }
                    },
                    visit = { get(path = "/", headers = partialReload(component = COMPONENT, only = "a")) },
                )

                Then("only a is loaded") {
                    loaded.names shouldBe listOf("a")
                }

                Then("the page holds a and the errors") {
                    response.page.at("/props") shouldBe json("""{"errors":{},"a":"A"}""")
                }
            }
        }

        Given("a deferred stats prop, and an extra count under stats.extra") {
            fun deferredStats(loaded: LoadedProps): PropsBuilder.() -> Unit = {
                put(key = "stats", value = deferred { loaded.track(name = "stats", value = mapOf("total" to 3)) })
                put(key = "stats.extra", value = 1)
            }

            When("a browser visits it") {
                val loaded = LoadedProps()
                val page = pageOnFirstVisit(deferredStats(loaded))

                Then("the stats are not sent") {
                    page.at("/props") shouldNotContainKey "stats"
                }

                Then("the stats stay deferred") {
                    page.at("/deferredProps") shouldBe json("""{"default":["stats"]}""")
                }

                Then("the stats are never loaded") {
                    loaded.names.shouldBeEmpty()
                }
            }

            When("a partial reload asks for the stats") {
                val page = pageOnPartialReload(only = "stats", props = deferredStats(LoadedProps()))

                Then("the extra count joins the loaded stats") {
                    page.at("/props/stats") shouldBe json("""{"total":3,"extra":1}""")
                }
            }
        }

        Given("optional permissions, and an admin flag under permissions.admin") {
            When("a browser visits it") {
                val loaded = LoadedProps()
                val page = pageOnFirstVisit {
                    put(
                        key = "permissions",
                        value = optional {
                            loaded.track(name = "permissions", value = mapOf("edit" to true))
                        },
                    )
                    put(key = "permissions.admin", value = true)
                }

                Then("the permissions are not sent") {
                    page.at("/props") shouldNotContainKey "permissions"
                }

                Then("the permissions are never loaded") {
                    loaded.names.shouldBeEmpty()
                }
            }
        }

        Given("tags loaded lazily as a list, and a third tag under tags.2") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(key = "tags", value = lazy { listOf("a", "b") })
                    put(key = "tags.2", value = "c")
                }

                Then("the tags stay a list, with the third tag at its end") {
                    page.at("/props/tags") shouldBe json("""["a","b","c"]""")
                }
            }
        }

        Given("a list of tags, and an extra tag under tags.extra") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(key = "tags", value = listOf("a", "b"))
                    put(key = "tags.extra", value = "c")
                }

                Then("the tags keep their items under their indexes, next to the extra tag") {
                    page.at("/props/tags") shouldBe json("""{"0":"a","1":"b","extra":"c"}""")
                }
            }
        }

        Given("a page with a user and a deferred foo") {
            When("a partial reload of another component asks for foo") {
                val page = pageOnPartialReload(component = "Other/Component", only = "foo") {
                    put(key = "user", value = "Jonathan")
                    put(key = "foo", value = deferred { "bar" })
                }

                Then("the partial headers are ignored, so the page holds the user and not foo") {
                    page.at("/props") shouldBe json("""{"errors":{},"user":"Jonathan"}""")
                }

                Then("foo is listed as deferred") {
                    page.at("/deferredProps") shouldBe json("""{"default":["foo"]}""")
                }
            }
        }

        Given("a page whose feed holds merged posts") {
            val feedWithMergedPosts: PropsBuilder.() -> Unit = {
                put(key = "feed", value = props { put(key = "posts", value = merge(listOf(Post(id = 1)))) })
            }

            When("a browser visits it") {
                val page = pageOnFirstVisit(feedWithMergedPosts)

                Then("the feed holds the posts") {
                    page.at("/props/feed") shouldBe json("""{"posts":[{"id":1}]}""")
                }

                Then("the posts are appended, by their full path") {
                    page.at("/mergeProps") shouldBe json("""["feed.posts"]""")
                }
            }

            When("a partial reload asks for feed.posts") {
                val page = pageOnPartialReload(only = "feed.posts", props = feedWithMergedPosts)

                Then("the feed holds the posts") {
                    page.at("/props/feed") shouldBe json("""{"posts":[{"id":1}]}""")
                }

                Then("the posts are appended") {
                    page.at("/mergeProps") shouldBe json("""["feed.posts"]""")
                }
            }

            When("a partial reload asks for the feed") {
                val page = pageOnPartialReload(only = "feed", props = feedWithMergedPosts)

                Then("the feed holds the posts") {
                    page.at("/props/feed") shouldBe json("""{"posts":[{"id":1}]}""")
                }

                Then("the posts are appended") {
                    page.at("/mergeProps") shouldBe json("""["feed.posts"]""")
                }
            }

            When("a partial reload asks for feed.posts and resets them") {
                val page = pageOnPartialReload(only = "feed.posts", reset = "feed.posts", props = feedWithMergedPosts)

                Then("the feed holds the posts") {
                    page.at("/props/feed") shouldBe json("""{"posts":[{"id":1}]}""")
                }

                Then("nothing is merged, so the client replaces the posts") {
                    page shouldNotContainKey "mergeProps"
                }
            }

            When("a partial reload asks only for the first post") {
                val page = pageOnPartialReload(only = "feed.posts.0", props = feedWithMergedPosts)

                Then("the posts are sent whole, as Laravel sends a merge prop") {
                    page.at("/props/feed") shouldBe json("""{"posts":[{"id":1}]}""")
                }

                Then("nothing is merged, because the reload did not ask for all of the posts") {
                    page shouldNotContainKey "mergeProps"
                }
            }
        }

        Given("a page whose feed holds prepended posts") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(
                        key = "feed",
                        value = props { put(key = "posts", value = merge(listOf(Post(id = 1))).prepend()) },
                    )
                }

                Then("the posts are prepended, by their full path") {
                    page.at("/prependProps") shouldBe json("""["feed.posts"]""")
                }
            }
        }

        Given("a page whose settings hold deeply merged preferences") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(
                        key = "settings",
                        value = props { put(key = "preferences", value = deepMerge(mapOf("theme" to "dark"))) },
                    )
                }

                Then("the preferences are merged deeply, by their full path") {
                    page.at("/deepMergeProps") shouldBe json("""["settings.preferences"]""")
                }
            }
        }

        Given("a page whose feed holds posts whose data is appended") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(
                        key = "feed",
                        value = props {
                            put(key = "posts", value = merge(mapOf("data" to listOf(Post(id = 1)))).appendAt("data"))
                        },
                    )
                }

                Then("the posts' data is appended, by its full path") {
                    page.at("/mergeProps") shouldBe json("""["feed.posts.data"]""")
                }
            }
        }

        Given("a page whose feed holds posts that are matched on their id and merged deeply") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(
                        key = "feed",
                        value = props {
                            put(key = "posts", value = merge(listOf(Post(id = 1))).matchOn("id").deepMerge())
                        },
                    )
                }

                Then("the posts are merged deeply") {
                    page.at("/deepMergeProps") shouldBe json("""["feed.posts"]""")
                }

                Then("the posts are matched on their id, by its full path") {
                    page.at("/matchPropsOn") shouldBe json("""["feed.posts.id"]""")
                }
            }
        }

        Given("a page whose feed holds deferred posts that are merged") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(
                        key = "feed",
                        value = props { put(key = "posts", value = deferred { listOf(Post(id = 1)) }.merge()) },
                    )
                }

                Then("the posts are listed as deferred") {
                    page.at("/deferredProps") shouldBe json("""{"default":["feed.posts"]}""")
                }

                Then("the posts are appended") {
                    page.at("/mergeProps") shouldBe json("""["feed.posts"]""")
                }
            }
        }

        Given("a page whose feed holds merged posts and merged comments") {
            When("a partial reload asks for feed.posts and feed.comments, except feed.posts") {
                val page = pageOnPartialReload(only = "feed.posts,feed.comments", except = "feed.posts") {
                    put(
                        key = "feed",
                        value = props {
                            put(key = "posts", value = merge(listOf(Post(id = 1))))
                            put(key = "comments", value = merge(listOf(Post(id = 2))))
                        },
                    )
                }

                Then("the feed holds only the comments") {
                    page.at("/props/feed") shouldBe json("""{"comments":[{"id":2}]}""")
                }

                Then("only the comments are appended") {
                    page.at("/mergeProps") shouldBe json("""["feed.comments"]""")
                }
            }
        }

        Given("a page whose app.feed holds merged posts") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(
                        key = "app",
                        value = props {
                            put(key = "feed", value = props { put(key = "posts", value = merge(listOf(Post(id = 1)))) })
                        },
                    )
                }

                Then("the posts are appended, by their full path") {
                    page.at("/mergeProps") shouldBe json("""["app.feed.posts"]""")
                }
            }
        }

        Given("a page whose feed holds posts for infinite scroll, on the first page") {
            val feedWithScrolledPosts: PropsBuilder.() -> Unit = {
                put(
                    key = "feed",
                    value = props {
                        put(
                            key = "posts",
                            value = scroll(
                                value = mapOf("data" to listOf(Post(id = 1))),
                                metadata = ScrollMetadata(
                                    pageName = "page",
                                    previousPage = null,
                                    nextPage = 2,
                                    currentPage = 1,
                                ),
                            ),
                        )
                    },
                )
            }
            val firstPageOfPosts =
                """{"feed.posts":{"pageName":"page","previousPage":null,"nextPage":2,"currentPage":1,"reset":false}}"""

            When("a browser visits it") {
                val page = pageOnFirstVisit(feedWithScrolledPosts)

                Then("the posts' scroll metadata is listed by their full path") {
                    page.at("/scrollProps") shouldBe json(firstPageOfPosts)
                }
            }

            When("a partial reload asks for feed.posts") {
                val page = pageOnPartialReload(only = "feed.posts", props = feedWithScrolledPosts)

                Then("the feed holds the posts") {
                    page.at("/props/feed") shouldBe json("""{"posts":{"data":[{"id":1}]}}""")
                }

                Then("the posts' scroll metadata is listed by their full path") {
                    page.at("/scrollProps") shouldBe json(firstPageOfPosts)
                }
            }

            When("a browser visits it and resets feed.posts") {
                val page = testComponentPage(
                    headers = mapOf("X-Inertia-Reset" to "feed.posts"),
                    props = feedWithScrolledPosts,
                ).pageInHtml

                Then("the posts' scroll metadata asks the client to reset them") {
                    page.at("/scrollProps/feed.posts/reset") shouldBe BooleanNode.TRUE
                }
            }
        }

        Given("a page whose feed holds posts deferred for infinite scroll") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(
                        key = "feed",
                        value = props {
                            put(
                                key = "posts",
                                value = scroll(
                                    value = deferred { mapOf("data" to listOf(Post(id = 1))) },
                                    metadata = ScrollMetadata(
                                        pageName = "page",
                                        previousPage = null,
                                        nextPage = 2,
                                        currentPage = 1,
                                    ),
                                ),
                            )
                        },
                    )
                }

                Then("the feed is sent without the posts") {
                    page.at("/props/feed") shouldBe json("""{}""")
                }

                Then("the posts are listed as deferred") {
                    page.at("/deferredProps") shouldBe json("""{"default":["feed.posts"]}""")
                }
            }
        }

        Given("a page whose merged feed holds posts and a page number") {
            When("a partial reload asks for feed.posts") {
                val page = pageOnPartialReload(only = "feed.posts") {
                    put(
                        key = "feed",
                        value = props {
                            put(key = "posts", value = listOf(Post(id = 1)))
                            put(key = "page", value = 1)
                        }.merge(),
                    )
                }

                Then("the feed is sent whole, as Laravel sends a merge prop") {
                    page.at("/props/feed") shouldBe json("""{"posts":[{"id":1}],"page":1}""")
                }

                Then("nothing is merged, because the reload did not ask for all of the feed") {
                    page shouldNotContainKey "mergeProps"
                }
            }
        }

        Given("a page with a name, and stats rescued as a whole with deferred details and a total that fails") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(key = "name", value = "Jonathan")
                    put(
                        key = "stats",
                        value = props {
                            put(key = "details", value = deferred { "details" })
                            put(key = "total", value = lazy<Int> { error("Failed to count") })
                        }.rescue(),
                    )
                }

                Then("the page is sent without the stats") {
                    page.at("/props") shouldBe json("""{"errors":{},"name":"Jonathan"}""")
                }

                Then("the stats are listed as rescued") {
                    page.at("/rescuedProps") shouldBe json("""["stats"]""")
                }

                Then("the deferred details inside the stats are not listed") {
                    page shouldNotContainKey "deferredProps"
                }
            }
        }

        Given("a page with stats rescued as a whole that load, with merged posts inside") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(
                        key = "stats",
                        value = props {
                            put(key = "total", value = lazy { 3 })
                            put(key = "posts", value = merge(listOf(Post(id = 1))))
                        }.rescue(),
                    )
                }

                Then("the stats are sent") {
                    page.at("/props/stats") shouldBe json("""{"total":3,"posts":[{"id":1}]}""")
                }

                Then("nothing is listed as rescued") {
                    page shouldNotContainKey "rescuedProps"
                }

                Then("the posts inside the stats are appended") {
                    page.at("/mergeProps") shouldBe json("""["stats.posts"]""")
                }
            }
        }

        Given("a page whose auth, always sent and rescued as a whole, holds a user that fails to load") {
            When("a partial reload asks for other") {
                val page = pageOnPartialReload(only = "other") {
                    put(key = "other", value = "value")
                    put(
                        key = "auth",
                        value = always(props { put(key = "user", value = lazy<String> { error("No user") }) }).rescue(),
                    )
                }

                Then("the page holds other but not auth") {
                    page.at("/props") shouldBe json("""{"errors":{},"other":"value"}""")
                }

                Then("auth is listed as rescued") {
                    page.at("/rescuedProps") shouldBe json("""["auth"]""")
                }
            }
        }

        Given("a page with an account put as a serializable class") {
            When("a partial reload asks for account.name") {
                val page = pageOnPartialReload(only = "account.name") {
                    put(key = "account", value = Account(name = "Jonathan", email = "jonathan@example.com"))
                }

                Then("the account is sent whole, as Laravel sends an object") {
                    page.at("/props/account") shouldBe json("""{"name":"Jonathan","email":"jonathan@example.com"}""")
                }
            }
        }

        Given("a page with a plain map of an owner and an admin account") {
            When("a partial reload asks for accounts.owner.name") {
                val page = pageOnPartialReload(only = "accounts.owner.name") {
                    put(
                        key = "accounts",
                        value = mapOf(
                            "owner" to Account(name = "Jonathan", email = "jonathan@example.com"),
                            "admin" to Account(name = "Taylor", email = "taylor@example.com"),
                        ),
                    )
                }

                Then("the accounts hold only the owner, sent whole") {
                    page.at("/props/accounts") shouldBe
                        json("""{"owner":{"name":"Jonathan","email":"jonathan@example.com"}}""")
                }
            }
        }

        Given("a page with settings as a plain map of plain maps") {
            When("a partial reload asks for settings.theme.color") {
                val page = pageOnPartialReload(only = "settings.theme.color") {
                    put(
                        key = "settings",
                        value = mapOf(
                            "theme" to mapOf("color" to "dark", "font" to "serif"),
                            "locale" to mapOf("language" to "en"),
                        ),
                    )
                }

                Then("the settings hold only the theme, with only its color") {
                    page.at("/props/settings") shouldBe json("""{"theme":{"color":"dark"}}""")
                }
            }
        }

        Given("a page with config as a JSON object, whose theme is a JSON object too") {
            val config = JsonNodeFactory.instance.objectNode().apply {
                putObject("theme").apply {
                    put("color", "dark")
                    put("font", "serif")
                }
                put("language", "en")
            }

            When("a partial reload asks for config.theme.color") {
                val page = pageOnPartialReload(only = "config.theme.color") { put(key = "config", value = config) }

                Then("the config holds only the theme, with only its color") {
                    page.at("/props/config") shouldBe json("""{"theme":{"color":"dark"}}""")
                }
            }

            When("a partial reload asks for config.theme.color, with the config put as a nullable JSON element") {
                val page = pageOnPartialReload(only = "config.theme.color") {
                    put<JsonNode?>(key = "config", value = config)
                }

                Then("the config holds only the theme, with only its color") {
                    page.at("/props/config") shouldBe json("""{"theme":{"color":"dark"}}""")
                }
            }

            When("a partial reload asks for config.theme.color, with the config put as any JSON element") {
                val page = pageOnPartialReload(only = "config.theme.color") {
                    put<JsonNode>(key = "config", value = config)
                }

                Then("the config holds only the theme, with only its color") {
                    page.at("/props/config") shouldBe json("""{"theme":{"color":"dark"}}""")
                }
            }
        }

        Given("a page with tags as a JSON array of JSON objects") {
            val tags = JsonNodeFactory.instance.arrayNode().apply {
                addObject().apply {
                    put("name", "a")
                    put("color", "red")
                }
                addObject().apply {
                    put("name", "b")
                    put("color", "blue")
                }
            }

            When("a partial reload asks for tags.1.name") {
                val page = pageOnPartialReload(only = "tags.1.name") { put(key = "tags", value = tags) }

                Then("the tags hold only the second tag, under its index, with only its name") {
                    page.at("/props/tags") shouldBe json("""{"1":{"name":"b"}}""")
                }
            }
        }

        Given("a page whose config holds a locale that is loaded once") {
            val configWithOnceLocale: PropsBuilder.() -> Unit = {
                put(key = "config", value = props { put(key = "locale", value = once { "en" }) })
            }

            When("a browser visits it") {
                val page = pageOnFirstVisit(configWithOnceLocale)

                Then("the locale is loaded inside config") {
                    page.at("/props/config/locale") shouldBe StringNode.valueOf("en")
                }

                Then("the locale is listed as loaded once, by its full path") {
                    page.at("/onceProps") shouldBe
                        json("""{"config.locale":{"prop":"config.locale","expiresAt":null}}""")
                }
            }

            When("a partial reload asks for exactly config.locale") {
                val page = pageOnPartialReload(only = "config.locale", props = configWithOnceLocale)

                Then("the locale is loaded inside config") {
                    page.at("/props/config/locale") shouldBe StringNode.valueOf("en")
                }

                Then("the locale is listed as loaded once") {
                    page.at("/onceProps") shouldBe
                        json("""{"config.locale":{"prop":"config.locale","expiresAt":null}}""")
                }
            }

            When("a partial reload asks for config") {
                val page = pageOnPartialReload(only = "config", props = configWithOnceLocale)

                Then("the locale is loaded inside config") {
                    page.at("/props/config/locale") shouldBe StringNode.valueOf("en")
                }

                Then("the locale is listed as loaded once") {
                    page.at("/onceProps") shouldBe
                        json("""{"config.locale":{"prop":"config.locale","expiresAt":null}}""")
                }
            }
        }

        Given("a page whose config holds a locale that is loaded once and kept as app-locale") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(
                        key = "config",
                        value = props {
                            put(key = "locale", value = once { "en" }.onceKey("app-locale"))
                        },
                    )
                }

                Then("the locale is listed as loaded once under app-locale") {
                    page.at("/onceProps") shouldBe json("""{"app-locale":{"prop":"config.locale","expiresAt":null}}""")
                }
            }
        }

        Given("a page whose config holds a locale that is loaded once, and a timezone") {
            When("Inertia visits it and the client already holds config.locale") {
                val page = testComponentPage(
                    headers = inertiaVisit + holdingOnceProps("config.locale"),
                ) {
                    put(
                        key = "config",
                        value = props {
                            put(key = "locale", value = once { "en" })
                            put(key = "timezone", value = "UTC")
                        },
                    )
                }.page

                Then("config holds the timezone but not the locale") {
                    page.at("/props/config") shouldBe json("""{"timezone":"UTC"}""")
                }

                Then("the locale is still listed as loaded once") {
                    page.at("/onceProps") shouldBe
                        json("""{"config.locale":{"prop":"config.locale","expiresAt":null}}""")
                }
            }
        }

        Given("a page whose feed holds deferred posts that are loaded once") {
            val feedWithDeferredOncePosts: PropsBuilder.() -> Unit = {
                put(key = "feed", value = props { put(key = "posts", value = deferred { emptyList<Post>() }.once()) })
            }

            When("a browser visits it for the first time") {
                val page = pageOnFirstVisit(feedWithDeferredOncePosts)

                Then("the posts are listed as deferred") {
                    page.at("/deferredProps") shouldBe json("""{"default":["feed.posts"]}""")
                }

                Then("the posts are listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"feed.posts":{"prop":"feed.posts","expiresAt":null}}""")
                }
            }

            When("a browser visits it while saying the client already holds feed.posts") {
                val page = testComponentPage(
                    headers = holdingOnceProps("feed.posts"),
                    props = feedWithDeferredOncePosts,
                ).pageInHtml

                Then("the posts are not listed as deferred") {
                    page shouldNotContainKey "deferredProps"
                }
            }
        }

        Given("a page with config loaded once as a whole, holding a locale and a timezone") {
            When("a partial reload asks for config.locale") {
                val page = pageOnPartialReload(only = "config.locale") {
                    put(key = "config", value = once { mapOf("locale" to "en", "timezone" to "UTC") })
                }

                Then("config is sent whole, as Laravel sends a once prop") {
                    page.at("/props/config") shouldBe json("""{"locale":"en","timezone":"UTC"}""")
                }

                Then("config is not listed as loaded once, because the reload asked only for a part of it") {
                    page shouldNotContainKey "onceProps"
                }
            }
        }

        Given("a page with config as nested props that are loaded once, holding a locale and a timezone") {
            val onceConfig: PropsBuilder.() -> Unit = {
                put(
                    key = "config",
                    value = props {
                        put(key = "locale", value = "en")
                        put(key = "timezone", value = "UTC")
                    }.once(),
                )
            }

            When("a partial reload asks for config.locale") {
                val page = pageOnPartialReload(only = "config.locale", props = onceConfig)

                Then("config is sent whole, as a once prop is") {
                    page.at("/props/config") shouldBe json("""{"locale":"en","timezone":"UTC"}""")
                }
            }

            When("Inertia visits it and the client already holds config") {
                val page = testComponentPage(
                    headers = inertiaVisit + holdingOnceProps("config"),
                    props = onceConfig,
                ).page

                Then("config is not sent again") {
                    page.at("/props") shouldBe json("""{"errors":{}}""")
                }

                Then("config is still listed as loaded once") {
                    page.at("/onceProps") shouldBe json("""{"config":{"prop":"config","expiresAt":null}}""")
                }
            }
        }

        Given("a page with integers around JavaScript's safe range") {
            val integers: PropsBuilder.() -> Unit = {
                put(key = "safe", value = 42)
                put(key = "boundary", value = 9007199254740991L)
                put(key = "negativeBoundary", value = -9007199254740991L)
                put(key = "big", value = 900719925474099988L)
                put(key = "negative", value = -900719925474099988L)
                put(key = "nested", value = mapOf("deep" to listOf(900719925474099988L, 2L)))
            }

            When("Inertia visits it while big integers are preserved") {
                val props = pageWithBigIntegersPreserved(integers).at("/props")

                Then("integers within the safe range stay numbers") {
                    props.at("/safe") shouldBe IntNode.valueOf(42)
                    props.at("/boundary") shouldBe LongNode.valueOf(9007199254740991L)
                    props.at("/negativeBoundary") shouldBe LongNode.valueOf(-9007199254740991L)
                }

                Then("integers beyond it become ${'$'}bigint markers holding their digits") {
                    props.at("/big") shouldBe json("""{"${'$'}bigint":"900719925474099988"}""")
                    props.at("/negative") shouldBe json("""{"${'$'}bigint":"-900719925474099988"}""")
                }

                Then("inside nested values, the big integer becomes a marker and the small one stays a number") {
                    props.at("/nested/deep") shouldBe json("""[{"${'$'}bigint":"900719925474099988"},2]""")
                }
            }

            When("Inertia visits it while big integers are not preserved") {
                val response = testComponentPage(headers = inertiaVisit, props = integers)

                Then("the big integer stays a number") {
                    response.body shouldContain """"big":900719925474099988,"""
                }
            }
        }

        Given("a page with an object and a map that hold a big id") {
            When("Inertia visits it while big integers are preserved") {
                val page = pageWithBigIntegersPreserved {
                    put(key = "object", value = Identified(id = 900719925474099988L))
                    put(key = "dto", value = mapOf("id" to 900719925474099988L))
                }

                Then("both ids become markers") {
                    page.at("/props/object/id") shouldBe json("""{"${'$'}bigint":"900719925474099988"}""")
                    page.at("/props/dto/id") shouldBe json("""{"${'$'}bigint":"900719925474099988"}""")
                }
            }
        }

        Given("a page with money in big cents, nested in a map, wrapped in an object, and a map with a big id") {
            When("Inertia visits it while big integers are preserved") {
                val money = Money(cents = 900719925474099988L)
                val page = pageWithBigIntegersPreserved {
                    put(key = "money", value = money)
                    put(key = "nested", value = mapOf("money" to money))
                    put(key = "wrapped", value = WrappedMoney(money = money))
                    put(key = "collection", value = mapOf("id" to 900719925474099988L))
                }

                Then("every big integer becomes a marker, at every depth") {
                    val marker = json("""{"${'$'}bigint":"900719925474099988"}""")
                    page.at("/props/money/cents") shouldBe marker
                    page.at("/props/nested/money/cents") shouldBe marker
                    page.at("/props/wrapped/money/cents") shouldBe marker
                    page.at("/props/collection/id") shouldBe marker
                }
            }
        }

        Given("a page whose first and second props are the same object with a big id") {
            When("Inertia visits it while big integers are preserved") {
                val shared = Identified(id = 900719925474099988L)
                val page = pageWithBigIntegersPreserved {
                    put(key = "first", value = shared)
                    put(key = "second", value = shared)
                }

                Then("the id becomes a marker in both") {
                    page.at("/props/first/id") shouldBe json("""{"${'$'}bigint":"900719925474099988"}""")
                    page.at("/props/second/id") shouldBe json("""{"${'$'}bigint":"900719925474099988"}""")
                }
            }
        }

        Given("a page with a map keyed by numbers that holds big integers, and an empty map") {
            When("Inertia visits it while big integers are preserved") {
                val response = testComponentPage(
                    config = InertiaConfig(rootView = bodyOnlyRootView, preserveBigIntegers = true),
                    headers = inertiaVisit,
                ) {
                    put(key = "list", value = mapOf("0" to 900719925474099988L, "1" to -900719925474099988L))
                    put(key = "empty", value = emptyMap<String, Long>())
                }

                Then("the map keeps its keys, and each big integer becomes a marker") {
                    response.body shouldContain
                        """"list":{"0":{"${'$'}bigint":"900719925474099988"},"1":{"${'$'}bigint":"-900719925474099988"}}"""
                }

                Then("the empty map stays an empty object") {
                    response.body shouldContain """"empty":{}"""
                }
            }
        }

        Given("a page with a plain list of rows, each a plain map") {
            When("a partial reload asks for rows.0.a") {
                val page = pageOnPartialReload(only = "rows.0.a") {
                    put(key = "rows", value = listOf(mapOf("a" to 1, "b" to 2), mapOf("a" to 3, "b" to 4)))
                }

                Then("the rows hold only the first row, with only a") {
                    page.at("/props/rows") shouldBe json("""[{"a":1}]""")
                }
            }
        }
    })

private fun pageWithBigIntegersPreserved(props: PropsBuilder.() -> Unit): ObjectNode = testComponentPage(
    config = InertiaConfig(rootView = bodyOnlyRootView, preserveBigIntegers = true),
    headers = inertiaVisit,
    props = props,
).page

private class Identified(val id: Long)

private class Money(val cents: Long)

private class WrappedMoney(val money: Money)

private class Post(val id: Int)

private class Account(val name: String, val email: String)

private fun Throwable.causeChain(): List<Throwable> = generateSequence(this) { it.cause }.toList()
