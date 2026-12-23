package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import tools.jackson.databind.node.StringNode

class ScrollPropsTest :
    BehaviorSpec({
        val firstPage = ScrollMetadata(pageName = "page", previousPage = null, nextPage = 2, currentPage = 1)

        Given("a page with users on page 11 of usersPage") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(
                        key = "users",
                        value = scroll(
                            value = UsersPage(data = listOf(User(name = "Jonathan"))),
                            metadata = ScrollMetadata(
                                pageName = "usersPage",
                                previousPage = 10,
                                nextPage = 12,
                                currentPage = 11,
                            ),
                        ),
                    )
                }

                Then("the users' scroll metadata names the page parameter and the pages around page 11") {
                    page.at("/scrollProps") shouldBe json(
                        """{"users":{"pageName":"usersPage","previousPage":10,"nextPage":12,"currentPage":11,""" +
                            """"reset":false}}""",
                    )
                }
            }
        }

        Given("a page with users on the first page") {
            fun usersOnTheFirstPage(intent: String?) = testComponentPage(
                headers = inertiaVisit + listOfNotNull(
                    intent?.let { "X-Inertia-Infinite-Scroll-Merge-Intent" to it },
                ),
            ) {
                put(key = "users", value = scroll(value = UsersPage(data = emptyList()), metadata = firstPage))
            }.page

            When("Inertia visits it without a merge intent") {
                val page = usersOnTheFirstPage(intent = null)

                Then("the users' data is appended") {
                    page.at("/mergeProps") shouldBe json("""["users.data"]""")
                }

                Then("nothing is prepended") {
                    page shouldNotContainKey "prependProps"
                }
            }

            When("Inertia visits it with the intent to append") {
                val page = usersOnTheFirstPage(intent = "append")

                Then("the users' data is appended") {
                    page.at("/mergeProps") shouldBe json("""["users.data"]""")
                }

                Then("nothing is prepended") {
                    page shouldNotContainKey "prependProps"
                }
            }

            When("Inertia visits it with the intent to prepend") {
                val page = usersOnTheFirstPage(intent = "prepend")

                Then("the users' data is prepended") {
                    page.at("/prependProps") shouldBe json("""["users.data"]""")
                }

                Then("nothing is appended") {
                    page shouldNotContainKey "mergeProps"
                }
            }
        }

        Given("a page with users on the first page, whose items sit under items") {
            When("Inertia visits it with the intent to prepend") {
                val page = testComponentPage(
                    headers = inertiaVisit + ("X-Inertia-Infinite-Scroll-Merge-Intent" to "prepend"),
                ) {
                    put(
                        key = "users",
                        value = scroll(
                            value = mapOf("items" to emptyList<User>()),
                            metadata = firstPage,
                            wrapper = "items",
                        ),
                    )
                }.page

                Then("the users' items are prepended") {
                    page.at("/prependProps") shouldBe json("""["users.items"]""")
                }

                Then("nothing is appended") {
                    page shouldNotContainKey "mergeProps"
                }
            }
        }

        Given("a page with items loaded lazily for infinite scroll") {
            When("a browser visits it") {
                val loaded = LoadedProps()
                val page = pageOnFirstVisit {
                    put(
                        key = "items",
                        value = scroll(
                            value = lazy { loaded.track(name = "items", value = listOf("item1", "item2", "item3")) },
                            metadata = firstPage,
                        ),
                    )
                }

                Then("the items are loaded once") {
                    loaded.names shouldBe listOf("items")
                }

                Then("the page holds the items") {
                    page.at("/props/items") shouldBe json("""["item1","item2","item3"]""")
                }
            }
        }

        Given("a page with users for infinite scroll that a lambda loads, next to other") {
            fun scrolledUsersAndOther(loaded: LoadedProps): PropsBuilder.() -> Unit = {
                put(
                    key = "users",
                    value = scroll(
                        value = { loaded.track(name = "users", value = UsersPage(data = listOf(User(name = "Ada")))) },
                        metadata = firstPage,
                    ),
                )
                put(key = "other", value = "value")
            }

            When("a browser visits it") {
                val page = pageOnFirstVisit(scrolledUsersAndOther(LoadedProps()))

                Then("the users are loaded") {
                    page.at("/props/users") shouldBe json("""{"data":[{"name":"Ada"}]}""")
                }

                Then("the users' data is appended") {
                    page.at("/mergeProps") shouldBe json("""["users.data"]""")
                }

                Then("the users' scroll metadata is listed") {
                    page.at("/scrollProps") shouldBe json(
                        """{"users":{"pageName":"page","previousPage":null,"nextPage":2,"currentPage":1,""" +
                            """"reset":false}}""",
                    )
                }
            }

            When("a partial reload asks only for other") {
                val loaded = LoadedProps()
                val page = pageOnPartialReload(only = "other", props = scrolledUsersAndOther(loaded))

                Then("the lambda never runs") {
                    loaded.names.shouldBeEmpty()
                }

                Then("the page holds other but not the users") {
                    page.at("/props") shouldBe json("""{"errors":{},"other":"value"}""")
                }
            }
        }

        Given("a page that puts a scroll prop whose lambda returns nested props") {
            When("a browser visits it") {
                val refusal = refusalWhenPutting {
                    put(
                        key = "users",
                        value = scroll(value = {
                            props { put(key = "data", value = emptyList<User>()) }
                        }, metadata = firstPage),
                    )
                }

                Then("putting the prop fails with a message that names its key") {
                    refusal shouldBe StringNode.valueOf(
                        "The Inertia prop users cannot be put: the lambda of scroll { } returns a Prop. " +
                            "Return a serializable value from it, or put the Prop itself.",
                    )
                }
            }
        }

        Given("a page with users deferred for infinite scroll") {
            val deferredUsers: PropsBuilder.() -> Unit = {
                put(
                    key = "users",
                    value = scroll(
                        value = deferred { UsersPage(data = listOf(User(name = "Jonathan"), User(name = "Taylor"))) },
                        metadata = firstPage,
                    ),
                )
            }

            When("a browser visits it") {
                val page = pageOnFirstVisit(deferredUsers)

                Then("the users are not sent") {
                    page.at("/props") shouldNotContainKey "users"
                }

                Then("the users are listed in the default group") {
                    page.at("/deferredProps") shouldBe json("""{"default":["users"]}""")
                }

                Then("no scroll metadata is sent") {
                    page shouldNotContainKey "scrollProps"
                }

                Then("the users are appended at their root, as Laravel lists a scroll prop it has not loaded yet") {
                    page.at("/mergeProps") shouldBe json("""["users"]""")
                }
            }

            When("a partial reload asks for the users") {
                val page = pageOnPartialReload(only = "users", props = deferredUsers)

                Then("the users are loaded") {
                    page.at("/props/users") shouldBe json("""{"data":[{"name":"Jonathan"},{"name":"Taylor"}]}""")
                }

                Then("the users' scroll metadata names the page parameter") {
                    page.at("/scrollProps/users/pageName") shouldBe StringNode.valueOf("page")
                }

                Then("the users' data is appended") {
                    page.at("/mergeProps") shouldBe json("""["users.data"]""")
                }
            }
        }

        Given("a page with users deferred for infinite scroll in the custom-group group") {
            When("a browser visits it") {
                val page = pageOnFirstVisit {
                    put(
                        key = "users",
                        value = scroll(
                            value = deferred(group = "custom-group") { UsersPage(data = emptyList()) },
                            metadata = firstPage,
                        ),
                    )
                }

                Then("the users are not sent") {
                    page.at("/props") shouldNotContainKey "users"
                }

                Then("the users are listed in the custom-group group") {
                    page.at("/deferredProps") shouldBe json("""{"custom-group":["users"]}""")
                }
            }
        }

        fun scrollMetadataOfUsersOn(metadata: ScrollMetadata) = pageOnFirstVisit {
            put(key = "users", value = scroll(value = UsersPage(data = emptyList()), metadata = metadata))
        }.at("/scrollProps/users")

        Given("users on the first of three pages") {
            When("a browser visits their page") {
                val metadata = scrollMetadataOfUsersOn(
                    ScrollMetadata(pageName = "page", previousPage = null, nextPage = 2, currentPage = 1),
                )

                Then("there is no previous page, and the next page is 2") {
                    metadata shouldBe json(
                        """{"pageName":"page","previousPage":null,"nextPage":2,"currentPage":1,"reset":false}""",
                    )
                }
            }
        }

        Given("users on the second of three pages") {
            When("a browser visits their page") {
                val metadata = scrollMetadataOfUsersOn(
                    ScrollMetadata(pageName = "page", previousPage = 1, nextPage = 3, currentPage = 2),
                )

                Then("the previous page is 1 and the next page is 3") {
                    metadata shouldBe json(
                        """{"pageName":"page","previousPage":1,"nextPage":3,"currentPage":2,"reset":false}""",
                    )
                }
            }
        }

        Given("users on the last of three pages") {
            When("a browser visits their page") {
                val metadata = scrollMetadataOfUsersOn(
                    ScrollMetadata(pageName = "page", previousPage = 2, nextPage = null, currentPage = 3),
                )

                Then("the previous page is 2, and there is no next page") {
                    metadata shouldBe json(
                        """{"pageName":"page","previousPage":2,"nextPage":null,"currentPage":3,"reset":false}""",
                    )
                }
            }
        }

        Given("a page with users for infinite scroll, on the first page") {
            fun usersPage(headers: Map<String, String>) = pageWithAUser(component = "User/Index", headers = headers) {
                put(
                    key = "users",
                    value = scroll(
                        value = mapOf("data" to listOf(mapOf("id" to 1))),
                        metadata = ScrollMetadata(
                            pageName = "page",
                            previousPage = null,
                            nextPage = 2,
                            currentPage = 1,
                        ),
                    ),
                )
            }.pageInHtml

            When("a browser visits it") {
                val page = usersPage(emptyMap())

                Then("the page holds the users") {
                    page.at("/props/users") shouldBe json("""{"data":[{"id":1}]}""")
                }

                Then("the users' scroll metadata names the pages around the first page") {
                    page.at("/scrollProps") shouldBe json(
                        """{"users":{"pageName":"page","previousPage":null,"nextPage":2,"currentPage":1,""" +
                            """"reset":false}}""",
                    )
                }

                Then("the users' data is appended") {
                    page.at("/mergeProps") shouldBe json("""["users.data"]""")
                }
            }

            When("a browser visits it and resets the users") {
                val page = usersPage(mapOf("X-Inertia-Reset" to "users"))

                Then("the users' scroll metadata asks the client to reset them") {
                    page.at("/scrollProps") shouldBe json(
                        """{"users":{"pageName":"page","previousPage":null,"nextPage":2,"currentPage":1,""" +
                            """"reset":true}}""",
                    )
                }

                Then("the users' data is not merged, so the client replaces it") {
                    page shouldNotContainKey "mergeProps"
                }
            }
        }
    })

class UsersPage(val data: List<User>)
