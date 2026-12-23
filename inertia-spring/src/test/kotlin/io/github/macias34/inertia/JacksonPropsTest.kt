package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.web.servlet.function.router
import tools.jackson.databind.PropertyNamingStrategies
import tools.jackson.databind.json.JsonMapper

class JacksonPropsTest :
    BehaviorSpec({
        Given("a page with a data class prop without annotations") {
            When("Inertia visits it") {
                val page = pageOnInertiaVisit { put(key = "note", value = NoteView(id = 1, title = "A")) }

                Then("the prop is sent as its properties") {
                    page.at("/props/note") shouldBe json("""{"id":1,"title":"A"}""")
                }
            }
        }

        Given("an app whose JsonMapper uses snake case, and a page with a dated note and a deferred one") {
            val snakeCase = JsonMapper.builder().propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE).build()

            When("Inertia visits the page") {
                val page = testComponentPage(
                    config = InertiaConfig(rootView = bodyOnlyRootView, jsonMapper = snakeCase),
                    headers = inertiaVisit,
                ) {
                    put(key = "later", value = deferred { DatedNote(createdAt = "x") })
                    put(key = "note", value = DatedNote(createdAt = "y"))
                }.page

                Then("the mapper names the properties of the props") {
                    page.at("/props") shouldBe json("""{"errors":{},"note":{"created_at":"y"}}""")
                }

                Then("the page keeps the names of the protocol") {
                    page.at("/deferredProps") shouldBe json("""{"default":["later"]}""")
                    page["deferred_props"] shouldBe null
                }
            }
        }

        Given("a page with a note typed by its interface, whose class adds a body") {
            When("Inertia visits it") {
                val page = pageOnInertiaVisit { put(key = "note", value = aTitled()) }

                Then("the note is sent with every property of its class, as Spring MVC writes it") {
                    page.at("/props/note") shouldBe json("""{"title":"A","body":"B"}""")
                }
            }

            When("Inertia visits it while the note is loaded lazily") {
                val page = pageOnInertiaVisit { put(key = "note", value = lazy { aTitled() }) }

                Then("the note is sent with every property of its class") {
                    page.at("/props/note") shouldBe json("""{"title":"A","body":"B"}""")
                }
            }
        }

        Given("a page with a state typed by its sealed interface, loaded with a count") {
            When("Inertia visits it") {
                val page = pageOnInertiaVisit { put(key = "state", value = aLoadState()) }

                Then("the state is sent with the count of its class") {
                    page.at("/props/state") shouldBe json("""{"count":3}""")
                }
            }
        }

        Given("a page with a prop typed Any that holds a list of maps") {
            When("a partial reload asks for notes.0.title") {
                val page = pageOnPartialReload(only = "notes.0.title") {
                    put<Any>(key = "notes", value = listOf(mapOf("title" to "A", "body" to "B")))
                }

                Then("the prop is sent whole, not filtered inside") {
                    page.at("/props/notes") shouldBe json("""[{"title":"A","body":"B"}]""")
                }
            }
        }

        Given("a page with a list of shapes, a sealed type whose subtypes are named by a kind") {
            val shapes = listOf<Shape>(Circle(radius = 1))

            When("Inertia visits it") {
                val page = pageOnInertiaVisit { put(key = "shapes", value = shapes) }

                Then("each shape keeps its kind, as the app's JsonMapper writes a list of shapes") {
                    page.at("/props/shapes") shouldBe json("""[{"kind":"circle","radius":1}]""")
                }
            }

            When("Inertia visits it while the shapes are loaded lazily") {
                val page = pageOnInertiaVisit { put(key = "shapes", value = lazy { shapes }) }

                Then("each shape keeps its kind") {
                    page.at("/props/shapes") shouldBe json("""[{"kind":"circle","radius":1}]""")
                }
            }
        }

        Given("a page with a Long above 2^53 whose route preserves big integers") {
            When("Inertia visits it") {
                val page = inertiaApp(
                    routes = router {
                        GET("/") { request ->
                            request.inertiaPreserveBigIntegers()
                            request.inertia(component = COMPONENT) { put(key = "id", value = 9007199254740993L) }
                        }
                    },
                    visit = { get(path = "/", headers = inertiaVisit) },
                ).page

                Then("the Long is sent as a \$bigint marker holding its digits") {
                    page.at("/props/id") shouldBe json("""{"${'$'}bigint":"9007199254740993"}""")
                }
            }
        }
    })

private data class NoteView(val id: Long, val title: String)

private data class DatedNote(val createdAt: String)

private sealed interface LoadState

private data class Loaded(val count: Int) : LoadState

private fun aLoadState(): LoadState = Loaded(count = 3)
