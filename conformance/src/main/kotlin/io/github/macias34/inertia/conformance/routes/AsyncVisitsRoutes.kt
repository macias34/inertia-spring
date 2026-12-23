package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.conformance.sendsHeader
import io.github.macias34.inertia.inertia
import org.springframework.http.HttpStatus
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private const val SLOW_PAGE_DELAY = 600L

fun asyncVisitsRoutes(): RouterFunction<ServerResponse> = router {
    GET("/async-visits/page-a") { request -> request.inertia(component = "AsyncVisits/PageA") }
    GET("/async-visits/page-b") { request ->
        Thread.sleep(SLOW_PAGE_DELAY)
        request.inertia(component = "AsyncVisits/PageB")
    }
    GET("/async-visits/page-c") { request -> request.inertia(component = "AsyncVisits/PageC") }
    GET("/async-visits/reload-origin") { request ->
        val reproducesTheDelay = request.sendsHeader("X-Repro-Delay")
        if (reproducesTheDelay) Thread.sleep(SLOW_PAGE_DELAY)
        request.inertia(component = "AsyncVisits/ReloadOrigin")
    }
    POST("/async-visits/reload-origin") { _ -> redirectSeeOther("/async-visits/page-c") }
    POST("/async-visits/reload-origin/like") { _ -> redirectSeeOther("/async-visits/reload-origin") }
    GET("/async-visits/reload-origin/redirect") { _ ->
        ServerResponse.status(HttpStatus.CONFLICT)
            .header("X-Inertia-Redirect", "/async-visits/reload-origin")
            .build()
    }
}
