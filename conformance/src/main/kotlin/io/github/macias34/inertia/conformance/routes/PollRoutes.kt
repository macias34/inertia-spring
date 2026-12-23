package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.inertia
import io.github.macias34.inertia.inertiaEncryptHistory
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private const val OVERLAP_DELAY = 600L

fun pollRoutes(): RouterFunction<ServerResponse> = router {
    val flashedErrors = FlashedErrors()

    GET("/poll/overlap/{mode}") { request ->
        Thread.sleep(request.queryText("delay")?.toLongOrNull()?.takeIf { it > 0 } ?: OVERLAP_DELAY)
        request.inertia(component = "Poll/Overlap") {
            put(key = "mode", value = request.pathVariable("mode"))
            put(key = "time", value = System.currentTimeMillis())
        }
    }
    GET("/poll/hook/manual") { request -> request.inertia(component = "Poll/HookManual") }
    GET("/poll/router/manual") { request -> request.inertia(component = "Poll/RouterManual") }
    GET("/poll/unchanged-data") { request ->
        request.inertia(component = "Poll/UnchangedData") { put(key = "custom_prop", value = "unchanged") }
    }
    GET("/poll/unchanged-data/encrypted") { request ->
        request.inertiaEncryptHistory()
        request.inertia(component = "Poll/UnchangedData") { put(key = "custom_prop", value = "unchanged") }
    }
    GET("/poll/preserve-errors") { request ->
        val errors = flashedErrors.take()
        request.inertia(component = "Poll/PreserveErrors") {
            put(key = "time", value = System.currentTimeMillis())
            put(key = "errors", value = always(errors))
        }
    }
    POST("/poll/preserve-errors") { _ ->
        flashedErrors.flashTheNameIsRequired()
        redirectSeeOther("/poll/preserve-errors")
    }
    GET("/poll/dynamic-data") { request ->
        request.inertia(component = "Poll/DynamicData") {
            put(key = "counter", value = request.queryText("bump")?.toIntOrNull() ?: 0)
            put(
                key = "last_received",
                value = request.queryText("counter_seen")?.let { it.ifBlank { "0" }.toIntOrNull() },
            )
        }
    }
}
