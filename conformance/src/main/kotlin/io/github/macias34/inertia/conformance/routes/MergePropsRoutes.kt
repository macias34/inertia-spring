package io.github.macias34.inertia.conformance.routes

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.macias34.inertia.Prop
import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.reloadsTheProps
import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import java.util.UUID

private const val ITEMS = 5
private const val USERS_PER_PAGE = 3
private const val MATCHED_PER_PAGE = 5
private const val OVERLAP_START = 4
private const val LATER_START = 4
private const val SHORT_UUID_LENGTH = 6
private val labels = listOf("first", "second", "third", "fourth", "fifth")

private data class Row(val id: Int, val name: String)

private data class Meta(val label: String?)

private data class DeepMergedFoo(
    val data: List<Int>,
    val page: Int,
    @get:JsonProperty("per_page") val perPage: Int,
    val meta: Meta,
)

private data class MatchedFoo(
    val data: List<Row>,
    val companies: List<Company>,
    val teams: List<Team>,
    val page: Int,
    @get:JsonProperty("per_page") val perPage: Int,
    val meta: Meta,
)

private data class Company(val otherId: Int, val name: String)

private data class Team(val uuid: String, val name: String)

private data class UsersMeta(val perPage: Int, val page: Int)

private fun Prop.prependingUnless(shouldAppend: Boolean): Prop = if (shouldAppend) this else prepend()

private fun numbersFrom(first: Int, count: Int): List<Int> = List(count) { first + it }

private fun ones(): List<Int> = List(ITEMS) { 1 }

fun mergePropsRoutes(): RouterFunction<ServerResponse> = router {
    GET("/merge-props") { request ->
        request.inertia(component = "MergeProps") {
            put(key = "bar", value = ones())
            put(key = "foo", value = merge(ones()))
        }
    }
    mergeNestedPropsRoutes()
    GET("/deep-merge-props") { request ->
        val page = (request.queryText("page")?.toIntOrNull() ?: -1) + 1
        request.inertia(component = "DeepMergeProps") {
            put(key = "bar", value = ones())
            put(key = "baz", value = deepMerge(ones()))
            put(
                key = "foo",
                value = deepMerge(
                    DeepMergedFoo(
                        data = ones(),
                        page = page,
                        perPage = ITEMS,
                        meta = Meta(label = labels.getOrNull(page)),
                    ),
                ),
            )
        }
    }
    GET("/complex-merge-selective") { request -> request.renderComplexMerge() }
    GET("/match-props-on-key") { request -> request.renderMatchPropsOnKey() }
}

private fun RouterFunctionDsl.mergeNestedPropsRoutes() {
    GET("/merge-nested-props/{strategy}") { request ->
        val page = request.queryText("page")?.toIntOrNull() ?: 1
        val shouldAppend = request.pathVariable("strategy") == "append"
        val users = List(USERS_PER_PAGE) { index ->
            val id = index + 1 + (page - 1) * USERS_PER_PAGE
            Row(id = id, name = "User $id")
        }
        request.inertia(component = "MergeNestedProps") {
            put(
                key = "users",
                value = props {
                    val rows = if (shouldAppend) users else users.reversed()
                    put(key = "data", value = merge(rows).prependingUnless(shouldAppend))
                    put(key = "meta", value = UsersMeta(perPage = USERS_PER_PAGE, page = page))
                },
            )
        }
    }
    GET("/merge-nested-props-with-match/{strategy}") { request ->
        val page = request.queryText("page")?.toIntOrNull() ?: 1
        val shouldAppend = request.pathVariable("strategy") == "append"
        val onFirstPage = page == 1
        val ids = when {
            onFirstPage == shouldAppend -> numbersFrom(first = 1, count = MATCHED_PER_PAGE)
            else -> numbersFrom(first = OVERLAP_START, count = MATCHED_PER_PAGE)
        }
        val kind = if (onFirstPage) "initial" else "subsequent"
        val users = ids.map { Row(id = it, name = "User $it - $kind") }
        request.inertia(component = "MergeNestedProps") {
            put(
                key = "users",
                value = props {
                    put(key = "data", value = merge(users).prependingUnless(shouldAppend).matchOn("id"))
                    put(key = "meta", value = UsersMeta(perPage = MATCHED_PER_PAGE, page = page))
                },
            )
        }
    }
}

private fun ServerRequest.renderComplexMerge(): ServerResponse {
    val isReload = reloadsTheProps()
    return inertia(component = "ComplexMergeSelective") {
        put(
            key = "mixed",
            value = props {
                put(key = "name", value = if (isReload) "Jane" else "John")
                put(key = "users", value = if (isReload) listOf("d", "e", "f") else listOf("a", "b", "c"))
                put(
                    key = "chat",
                    value = props {
                        put(
                            key = "data",
                            value = merge(
                                if (isReload) {
                                    numbersFrom(
                                        first = LATER_START,
                                        count = USERS_PER_PAGE,
                                    )
                                } else {
                                    numbersFrom(first = 1, count = USERS_PER_PAGE)
                                },
                            ),
                        )
                    },
                )
                put(
                    key = "post",
                    value = props {
                        put(key = "id", value = 1)
                        put(
                            key = "comments",
                            value = props {
                                put(key = "allowed", value = !isReload)
                                put(
                                    key = "data",
                                    value = merge(if (isReload) listOf("D", "E", "F") else listOf("A", "B", "C")),
                                )
                            },
                        )
                    },
                )
            },
        )
    }
}

private fun ServerRequest.renderMatchPropsOnKey(): ServerResponse {
    val page = (queryText("page")?.toIntOrNull() ?: -1) + 1
    val users = List(ITEMS) { Row(id = it + 1, name = "User ${it + 1}") }
    val companies = List(ITEMS) { Company(otherId = it + 1, name = "Company ${it + 1}") }
    val teams = List(ITEMS) {
        Team(uuid = UUID.randomUUID().toString().take(SHORT_UUID_LENGTH), name = "Team ${ITEMS * page + it + 1}")
    }
    return inertia(component = "MatchPropsOnKey") {
        put(key = "bar", value = ones())
        put(key = "baz", value = deepMerge(ones()))
        put(
            key = "foo",
            value = deepMerge(
                MatchedFoo(
                    data = users,
                    companies = companies,
                    teams = teams,
                    page = page,
                    perPage = ITEMS,
                    meta = Meta(label = labels.getOrNull(page)),
                ),
            ).matchOn("data.id", "companies.otherId", "teams.uuid"),
        )
    }
}
