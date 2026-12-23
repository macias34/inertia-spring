package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.inertiaLocation
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private const val FRAGMENT_TARGET = "/links/url-fragments#target"

fun redirectRoutes(): RouterFunction<ServerResponse> = router {
    POST("/redirect") { _ -> redirectSeeOther("/dump/get") }
    GET("/redirect-hash") { _ ->
        ServerResponse.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, FRAGMENT_TARGET).build()
    }
    POST("/redirect-hash") { _ -> redirectSeeOther(FRAGMENT_TARGET) }
    GET("/location") { request -> request.inertiaLocation("/dump/get") }
    POST("/redirect-external") { request -> request.inertiaLocation("/non-inertia") }
}
