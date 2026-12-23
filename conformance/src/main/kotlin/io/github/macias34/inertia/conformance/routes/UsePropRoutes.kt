package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.sendsHeader
import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import java.util.UUID

private const val RELOAD_DELAY = 500L
private const val SUFFIX_LENGTH = 8

private fun valueOf(prop: String) = "$prop-${UUID.randomUUID().toString().take(SUFFIX_LENGTH)}"

fun usePropRoutes(): RouterFunction<ServerResponse> = router {
    GET("/use-prop") { request ->
        val requestedDelay = request.queryText("delay")?.toLongOrNull()?.takeIf { it > 0 }
        Thread.sleep(requestedDelay ?: if (request.sendsHeader("X-Inertia-Partial-Component")) RELOAD_DELAY else 0L)
        request.inertia(component = "UseProp") {
            put(key = "users", value = valueOf("users"))
            put(key = "stats", value = valueOf("stats"))
            put(
                key = "user",
                value = props {
                    put(key = "name", value = valueOf("name"))
                    put(key = "email", value = valueOf("email"))
                },
            )
            put(key = "orders", value = deferred { valueOf("orders") })
        }
    }
}
