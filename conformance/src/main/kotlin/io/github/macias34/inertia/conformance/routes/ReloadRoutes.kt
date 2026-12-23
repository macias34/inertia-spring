package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.reloadsTheProps
import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private const val RELOAD_DELAY = 600L

fun reloadRoutes(): RouterFunction<ServerResponse> = router {
    GET("/reload/concurrent") { request ->
        val reloadsTheProps = request.reloadsTheProps()
        if (reloadsTheProps) Thread.sleep(RELOAD_DELAY)
        request.inertia(component = "Reload/Concurrent") {
            put(
                key = "foo",
                value = lazy {
                    if (reloadsTheProps) "foo reloaded at ${System.currentTimeMillis()}" else "initial foo"
                },
            )
            put(
                key = "bar",
                value = lazy {
                    if (reloadsTheProps) "bar reloaded at ${System.currentTimeMillis()}" else "initial bar"
                },
            )
        }
    }
    GET("/reload/concurrent-with-data") { request ->
        val reloadsTheProps = request.reloadsTheProps()
        val timeframe = request.queryText("timeframe") ?: "day"
        if (reloadsTheProps) Thread.sleep(RELOAD_DELAY)
        request.inertia(component = "Reload/ConcurrentWithData") {
            put(
                key = "foo",
                value = lazy {
                    if (reloadsTheProps) "foo reloaded ($timeframe) at ${System.currentTimeMillis()}" else "initial foo"
                },
            )
            put(
                key = "bar",
                value = lazy {
                    if (reloadsTheProps) "bar reloaded ($timeframe) at ${System.currentTimeMillis()}" else "initial bar"
                },
            )
            put(key = "timeframe", value = timeframe)
        }
    }
}
