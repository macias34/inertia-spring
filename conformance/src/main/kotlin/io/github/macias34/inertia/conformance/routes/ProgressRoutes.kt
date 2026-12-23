package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private const val PROGRESS_DELAY = 500L

fun progressRoutes(): RouterFunction<ServerResponse> = router {
    GET("/progress/{pageNumber}") { request ->
        Thread.sleep(PROGRESS_DELAY)
        request.inertia(component = "Progress") { put(key = "pageNumber", value = request.pathVariable("pageNumber")) }
    }
}
