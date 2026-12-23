package io.github.macias34.inertia.conformance.routes

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.macias34.inertia.conformance.headersDump
import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private const val SLOW_PAGE = "3"
private const val SLOW_PAGE_DELAY = 500L

fun ServerRequest.renderPartialReloads(component: String): ServerResponse {
    val foo = (queryText("foo")?.toIntOrNull() ?: 0) + 1
    val headers = headersDump()
    return inertia(component = component) {
        put(key = "headers", value = headers)
        put(key = "foo", value = foo)
        put(key = "bar", value = lazy { foo + 1 })
        put(key = "baz", value = lazy { foo + 2 })
    }
}

fun ServerRequest.renderWithQueryFoo(component: String): ServerResponse {
    val foo = queryText("foo")
    return inertia(component = component) { foo?.let { put(key = "foo", value = it) } }
}

private const val ITEMS_PER_PAGE = 3
private const val TOTAL_ITEMS = 20

private class Items(val data: List<String>, @get:JsonProperty("next_page_url") val nextPageUrl: String?)

private fun ServerRequest.renderPreserveUrl(): ServerResponse {
    val page = queryText("page")?.toIntOrNull() ?: 1
    val foo = queryText("foo") ?: "default"
    val startIndex = (page - 1) * ITEMS_PER_PAGE
    val data = (1..TOTAL_ITEMS).map { "Item $it" }.drop(startIndex).take(ITEMS_PER_PAGE)
    val hasNextPage = startIndex + ITEMS_PER_PAGE < TOTAL_ITEMS
    return inertia(component = "Links/PreserveUrl") {
        put(key = "foo", value = foo)
        put(
            key = "items",
            value = deepMerge(
                Items(data = data, nextPageUrl = if (hasNextPage) "/links/preserve-url?page=${page + 1}" else null),
            ),
        )
    }
}

fun linksRoutes(): RouterFunction<ServerResponse> = router {
    GET("/links/partial-reloads") { request -> request.renderPartialReloads("Links/PartialReloads") }
    "/links/preserve-state-page-two" { request -> request.renderWithQueryFoo("Links/PreserveState") }
    "/links/preserve-scroll-page-two" { request -> request.renderWithQueryFoo("Links/PreserveScroll") }
    "/links/preserve-scroll-false-page-two" { request -> request.renderWithQueryFoo("Links/PreserveScrollFalse") }
    GET("/links/preserve-url") { request -> request.renderPreserveUrl() }
    "/links/preserve-url-page-two" { request -> request.renderWithQueryFoo("Links/PreserveUrl") }
    GET("/links/as-warning/{method}") { request ->
        request.inertia(component = "Links/AsWarning") { put(key = "method", value = request.pathVariable("method")) }
    }
    GET("/links/as-warning-false/{method}") { request ->
        request.inertia(component = "Links/AsWarningFalse") {
            put(key = "method", value = request.pathVariable("method"))
        }
    }
    GET("/links/headers/version") { request -> request.inertia(component = "Links/Headers") }
    GET("/links/sub") { request -> request.inertia(component = "Links/PathTraversal") }
    GET("/links/sub/sub") { request -> request.inertia(component = "Links/PathTraversal") }
    GET("/links/as-component/{page}") { request ->
        request.inertia(component = "Links/AsComponent") { put(key = "page", value = request.pathVariable("page")) }
    }
    GET("/links/as-element/{page}") { request ->
        request.inertia(component = "Links/AsElement") { put(key = "page", value = request.pathVariable("page")) }
    }
    GET("/links/cancel-sync-request/{page}") { request ->
        val page = request.pathVariable("page")
        val opensTheSlowPage = page == SLOW_PAGE
        if (opensTheSlowPage) Thread.sleep(SLOW_PAGE_DELAY)
        request.inertia(component = "Links/CancelSyncRequest") { put(key = "page", value = page) }
    }
    GET("/links/scroll-region-list") { request ->
        val userId = request.queryText("user_id")
        request.inertia(component = "Links/ScrollRegionList") { userId?.let { put(key = "user_id", value = it) } }
    }
    GET("/links/scroll-region-list/user/{id}") { request ->
        redirectSeeOther("/links/scroll-region-list?user_id=${request.pathVariable("id")}")
    }
}
