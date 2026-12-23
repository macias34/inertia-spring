package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.inertia
import io.github.macias34.inertia.inertiaFlash
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

fun eventsRoutes(): RouterFunction<ServerResponse> = router {
    POST("/events/errors") { request ->
        request.inertia(component = "Events") { put(key = "errors", value = mapOf("foo" to "bar")) }
    }
    POST("/events/flash") { request ->
        request.inertiaFlash(key = "foo", value = "bar")
        request.inertia(component = "Events")
    }
}
