package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.RequestBody
import io.github.macias34.inertia.conformance.paginateUsers
import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.receiveBody
import io.github.macias34.inertia.conformance.reloadsTheProps
import io.github.macias34.inertia.conformance.sendsHeader
import io.github.macias34.inertia.inertia
import org.springframework.http.HttpMethod
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private const val SLOW_RELOAD_DELAY = 1000L

private fun RouterFunctionDsl.getOrQuery(path: String, respond: ServerRequest.(body: RequestBody?) -> ServerResponse) {
    GET(path) { request -> request.respond(null) }
    (method(HttpMethod.QUERY) and path) { request -> request.respond(request.receiveBody()) }
}

fun queryVisitsRoutes(): RouterFunction<ServerResponse> = router {
    listOf("/query-visits/search", "/query-visits/search-elsewhere").forEach { path ->
        getOrQuery(path) { body -> renderSearch(body?.text("term")) }
    }
    getOrQuery("/query-visits/infinite-scroll") { body ->
        val term = body?.text("term")
        val page = body?.text("page")?.toIntOrNull() ?: queryText("page")?.toIntOrNull() ?: 1
        val pagination = paginateUsers(page = page)
        inertia(component = "QueryVisits/InfiniteScroll") {
            put(key = "term", value = term)
            put(
                key = "users",
                value = scroll(value = pagination.users.prefixedWith(term ?: "Any"), metadata = pagination.scroll),
            )
        }
    }
}

private fun ServerRequest.renderSearch(term: String?): ServerResponse {
    val isSlow = sendsHeader("X-Slow")
    val reloadsTheProps = reloadsTheProps()
    if (reloadsTheProps && isSlow) Thread.sleep(SLOW_RELOAD_DELAY)
    return inertia(component = "QueryVisits/Search") {
        put(key = "term", value = term)
        put(key = "reloadedAt", value = if (reloadsTheProps) System.currentTimeMillis() else null)
        put(key = "results", value = deferred { "Results for: ${term ?: "nothing"}" })
    }
}
