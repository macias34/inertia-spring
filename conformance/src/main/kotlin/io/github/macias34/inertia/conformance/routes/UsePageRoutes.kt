package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

fun usePageRoutes(): RouterFunction<ServerResponse> = router {
    GET("/use-page/page1") { request ->
        request.inertia(component = "UsePage/Page1") { put(key = "name", value = "Alice") }
    }
    GET("/use-page/page2") { request ->
        request.inertia(component = "UsePage/Page2") { put(key = "title", value = "Dashboard") }
    }
}
