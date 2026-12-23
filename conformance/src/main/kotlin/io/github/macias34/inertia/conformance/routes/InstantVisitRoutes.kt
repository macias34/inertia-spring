package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.conformance.reloadsTheProps
import io.github.macias34.inertia.inertia
import io.github.macias34.inertia.inertiaShare
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private fun ServerRequest.shareTheSignedInUser() {
    inertiaShare { put(key = "auth", value = mapOf("user" to "John")) }
}

private fun ServerRequest.requestedDelay(): Long = queryText("delay")?.toLongOrNull() ?: 0

fun instantVisitRoutes(): RouterFunction<ServerResponse> = router {
    GET("/instant-visit") { request ->
        request.shareTheSignedInUser()
        request.inertia(component = "InstantVisit/Page1") { put(key = "foo", value = "foo from server") }
    }
    POST("/instant-visit") { request ->
        request.shareTheSignedInUser()
        request.inertia(component = "InstantVisit/Page1") {
            put(key = "foo", value = "foo from server")
            put(key = "errors", value = mapOf("name" to "The name field is required."))
        }
    }
    GET("/instant-visit/target") { request ->
        Thread.sleep(request.requestedDelay())
        request.shareTheSignedInUser()
        request.inertia(component = "InstantVisit/Target") {
            put(key = "greeting", value = "Hello from server")
            put(key = "timestamp", value = System.currentTimeMillis())
        }
    }
    GET("/instant-visit/deferred") { request ->
        if (!request.reloadsTheProps()) Thread.sleep(request.requestedDelay())
        request.inertia(component = "InstantVisit/Deferred") {
            put(key = "title", value = "Deferred Page")
            put(key = "heavyData", value = deferred(group = "slow") { "loaded via deferred" })
        }
    }
    GET("/instant-visit/redirect-target") { request ->
        request.inertia(component = "InstantVisit/RedirectTarget") { put(key = "redirected", value = true) }
    }
    GET("/instant-visit/redirecting") { request ->
        Thread.sleep(request.requestedDelay())
        redirectSeeOther("/instant-visit/redirect-target")
    }
}
