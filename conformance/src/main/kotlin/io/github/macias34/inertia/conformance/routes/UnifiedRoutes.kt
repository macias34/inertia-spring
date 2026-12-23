package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.renderAuto
import io.github.macias34.inertia.conformance.renderUnified
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

fun unifiedRoutes(): RouterFunction<ServerResponse> = router {
    GET("/unified") { request -> request.renderUnified(component = "Home") { put(key = "example", value = "FooBar") } }
    GET("/unified/navigate") { request ->
        request.renderUnified(component = "Home") { put(key = "example", value = "Navigated") }
    }
    GET("/unified/props") { request ->
        request.renderUnified(component = "Unified/Props") {
            put(key = "foo", value = "bar")
            put(key = "count", value = 42)
            put(key = "items", value = listOf("a", "b", "c"))
        }
    }
    GET("/unified/strict-mode") { request -> request.renderUnified(component = "Unified/StrictMode") }
    GET("/unified/with-app") { request ->
        request.renderUnified(component = "SSR/WithApp") { put(key = "locale", value = "en-CA") }
    }
}

fun autoRoutes(): RouterFunction<ServerResponse> = router {
    GET("/auto") { request -> request.renderAuto(component = "Home") { put(key = "example", value = "AutoTransform") } }
    GET("/auto/props") { request ->
        request.renderAuto(component = "Props") {
            put(key = "foo", value = "vite-bar")
            put(key = "count", value = 123)
            put(key = "items", value = listOf("vite", "plugin", "test"))
        }
    }
}
