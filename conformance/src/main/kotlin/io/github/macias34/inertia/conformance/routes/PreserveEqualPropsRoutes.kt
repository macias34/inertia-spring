package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

fun preserveEqualPropsRoutes(): RouterFunction<ServerResponse> = router {
    GET("/preserve-equal-props") { request ->
        request.inertia(component = "PreserveEqualProps") {
            put(key = "nestedA", value = mapOf("count" to 1))
            put(key = "nestedB", value = mapOf("date" to System.currentTimeMillis()))
        }
    }
    POST("/preserve-equal-props/back") { _ -> redirectSeeOther("/preserve-equal-props") }
}
