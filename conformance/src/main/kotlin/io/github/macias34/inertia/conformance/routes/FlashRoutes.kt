package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.pageNumber
import io.github.macias34.inertia.conformance.paginateUsers
import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.reloadsTheProps
import io.github.macias34.inertia.inertia
import io.github.macias34.inertia.inertiaFlash
import io.github.macias34.inertia.inertiaLocation
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private const val RELOAD_DELAY = 250L

fun flashRoutes(): RouterFunction<ServerResponse> = router {
    flashEventRoutes()
    GET("/flash/initial") { request ->
        request.inertiaFlash(key = "message", value = "Hello from server")
        request.inertia(component = "Flash/InitialFlash")
    }
    GET("/flash/location-visit") { request -> request.inertiaLocation("/flash/initial") }
    GET("/flash/with-infinite-scroll") { request ->
        if (request.reloadsTheProps()) {
            Thread.sleep(RELOAD_DELAY)
        } else {
            request.inertiaFlash(key = "message", value = "Flash with infinite scroll")
        }
        val pagination = paginateUsers(page = request.pageNumber())
        request.inertia(component = "Flash/WithInfiniteScroll") {
            put(key = "users", value = scroll(value = pagination.users, metadata = pagination.scroll))
        }
    }
    GET("/flash/with-deferred") { request ->
        if (request.reloadsTheProps()) {
            Thread.sleep(RELOAD_DELAY)
        } else {
            request.inertiaFlash(key = "message", value = "Flash with deferred")
        }
        request.inertia(component = "Flash/WithDeferred") {
            put(key = "data", value = deferred { "Deferred data loaded" })
        }
    }
    GET("/flash/partial") { request ->
        val count = request.queryText("count")?.toLongOrNull() ?: 0L
        val flashType = request.queryText("flashType")?.ifEmpty { null } ?: "same"
        val message = when {
            !request.reloadsTheProps() -> "Initial flash"
            flashType == "different" -> "Updated flash $count"
            flashType == "none" -> null
            else -> "Initial flash"
        }
        message?.let { request.inertiaFlash(key = "message", value = it) }
        request.inertia(component = "Flash/Partial") { put(key = "count", value = count) }
    }
}

private fun RouterFunctionDsl.flashEventRoutes() {
    POST("/flash/events/with-data") { request ->
        request.inertiaFlash(key = "foo", value = "bar")
        request.inertia(component = "Flash/Events")
    }
    POST("/flash/events/without-data") { request -> request.inertia(component = "Flash/Events") }
    POST("/flash/events/with-errors") { request ->
        request.inertiaFlash(key = "foo", value = "bar")
        request.inertia(component = "Flash/Events") {
            put(key = "errors", value = mapOf("name" to "The name field is required."))
        }
    }
}
