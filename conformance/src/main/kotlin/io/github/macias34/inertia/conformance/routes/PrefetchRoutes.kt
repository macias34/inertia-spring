package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.receiveBody
import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.inertia
import org.springframework.http.HttpMethod
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import kotlin.random.Random

private const val RANDOM_VALUE_BOUND = 1_000_000
private const val SLOW_SWR_DELAY = 1500L
private val slowSwrPages = setOf("4", "5")

fun prefetchRoutes(): RouterFunction<ServerResponse> = router {
    GET("/prefetch/form") { request ->
        request.inertia(component = "Prefetch/Form") {
            put(key = "randomValue", value = Random.nextInt(RANDOM_VALUE_BOUND))
        }
    }
    POST("/prefetch/form") { _ -> redirectSeeOther("/prefetch/form") }
    POST("/prefetch/redirect-back") { _ -> redirectSeeOther("/prefetch/form") }
    GET("/prefetch/preserve-state") { request ->
        val page = request.queryText("page")?.toIntOrNull() ?: 1
        request.inertia(component = "Prefetch/PreserveState") {
            put(key = "page", value = page)
            put(key = "timestamp", value = System.currentTimeMillis())
        }
    }
    GET("/prefetch/after-error") { request -> request.inertia(component = "Prefetch/AfterError") }
    GET("/prefetch/cancelled") { request -> request.inertia(component = "Prefetch/Cancelled") }
    GET("/prefetch/test-page") { request -> request.inertia(component = "Prefetch/TestPage") }
    GET("/prefetch/wayfinder") { request -> request.inertia(component = "Prefetch/Wayfinder") }
    GET("/prefetch/navigate-event") { request -> request.inertia(component = "Prefetch/NavigateEvent") }
    GET("/prefetch/query") { request ->
        request.inertia(component = "Prefetch/Query") { put<String?>(key = "term", value = null) }
    }
    (method(HttpMethod.QUERY) and "/prefetch/query") { request ->
        val term = request.receiveBody().text("term")
        request.inertia(component = "Prefetch/Query") { put(key = "term", value = term) }
    }
    GET("/prefetch/navigate-event/cached") { request ->
        request.inertia(component = "Prefetch/NavigateEventTarget") { put(key = "label", value = "cached") }
    }
    GET("/prefetch/navigate-event/fresh") { request ->
        request.inertia(component = "Prefetch/NavigateEventTarget") { put(key = "label", value = "fresh") }
    }
    GET("/prefetch/{pageNumber}") { request ->
        request.inertia(component = "Prefetch/Page") {
            put(key = "pageNumber", value = request.pathVariable("pageNumber"))
            put(key = "lastLoaded", value = System.currentTimeMillis())
        }
    }
    GET("/prefetch/swr/{pageNumber}") { request ->
        val pageNumber = request.pathVariable("pageNumber")
        val opensASlowPage = pageNumber in slowSwrPages
        if (opensASlowPage) Thread.sleep(SLOW_SWR_DELAY)
        request.inertia(component = "Prefetch/SWR") {
            put(key = "pageNumber", value = pageNumber)
            put(key = "lastLoaded", value = System.currentTimeMillis())
        }
    }
    listOf("/prefetch/tags/{pageNumber}", "/prefetch/tags/{pageNumber}/{propType}").forEach { pattern ->
        GET(pattern) { request ->
            val propType = request.pathVariables()["propType"] ?: "array"
            request.inertia(component = "Prefetch/Tags") {
                put(key = "pageNumber", value = request.pathVariable("pageNumber"))
                put(key = "lastLoaded", value = System.currentTimeMillis())
                put(key = "propType", value = propType)
            }
        }
    }
}
