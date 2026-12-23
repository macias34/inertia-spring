package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.inertia
import io.github.macias34.inertia.inertiaEncryptHistory
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private fun ServerRequest.renderHome(): ServerResponse =
    inertia(component = "Home") { put(key = "example", value = "FooBar") }

fun homeRoutes(): RouterFunction<ServerResponse> = router {
    GET("/plugin/{*enabled}") { request -> request.renderHome() }
    GET("/") { request -> request.renderHome() }
    GET("/article") { request ->
        request.inertiaEncryptHistory()
        request.inertia(component = "Article")
    }
    GET("/scroll-after-render/{page}") { request ->
        request.inertia(component = "ScrollAfterRender") {
            put(key = "page", value = request.pathVariable("page").toIntOrNull())
        }
    }
    GET("/scroll-smooth/{page}") { request ->
        request.inertia(component = "ScrollSmooth") { put(key = "page", value = request.pathVariable("page")) }
    }
    GET("/scroll-region-preserve-url/{page}") { request ->
        request.inertia(component = "ScrollRegionPreserveUrl") {
            put(key = "page", value = request.pathVariable("page").toIntOrNull())
        }
    }
    GET("/when-mounted") { request -> request.inertia(component = "WhenMounted") }
}
