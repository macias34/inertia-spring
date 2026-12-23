package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.componentFromPath
import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

fun catchAllRoutes(): RouterFunction<ServerResponse> = router {
    val routeOfTheController = POST(DYNAMIC_ARRAY_INPUTS_PATH)
    (!routeOfTheController and path("/**")) { request -> request.inertia(component = request.componentFromPath()) }
}
