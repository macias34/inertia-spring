package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.PropsBuilder
import io.github.macias34.inertia.conformance.jsonNodes
import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.receiveBody
import io.github.macias34.inertia.inertia
import io.github.macias34.inertia.inertiaEncryptHistory
import io.github.macias34.inertia.inertiaPreserveBigIntegers
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import tools.jackson.databind.JsonNode

private const val SAFE_INTEGER = 42
private const val RELOADED_SAFE_INTEGER = 100
private const val BIG_INTEGER = 900_719_925_474_099_988L
private const val RELOADED_BIG_INTEGER = 123_456_789_012_345_678L
private const val SMALL_INTEGER = 2L

private val markerBuiltByTheApp = mapOf("\$bigint" to "123")

private fun ServerRequest.encryptHistoryUnlessAskedNotTo() {
    inertiaEncryptHistory(enabled = queryText("encrypt") != "false")
}

private fun PropsBuilder.bigIntegersBesidesBig() {
    put(key = "negative", value = -BIG_INTEGER)
    put(key = "nested", value = mapOf("deep" to listOf(BIG_INTEGER, SMALL_INTEGER)))
    put(key = "huge", value = Long.MAX_VALUE)
}

private fun PropsBuilder.smallIntegersWithAMarkerBuiltByTheApp() {
    put(key = "safe", value = SAFE_INTEGER)
    put(key = "big", value = 1)
    put(key = "negative", value = -1)
    put(key = "huge", value = 2)
    put(key = "nested", value = mapOf("deep" to listOf(1, 2)))
    put(key = "collision", value = markerBuiltByTheApp)
}

private fun javaScriptTypeOf(value: JsonNode?): String = when {
    value == null -> "undefined"
    value.isString -> "string"
    value.isBoolean -> "boolean"
    value.isNumber -> "number"
    else -> "object"
}

fun bigIntRoutes(): RouterFunction<ServerResponse> = router {
    GET("/bigint") { request ->
        request.inertiaPreserveBigIntegers()
        request.encryptHistoryUnlessAskedNotTo()
        request.inertia(component = "BigInt") {
            put(key = "safe", value = SAFE_INTEGER)
            put(key = "big", value = BIG_INTEGER)
            bigIntegersBesidesBig()
        }
    }
    GET("/bigint/reload") { request ->
        request.inertiaPreserveBigIntegers()
        request.encryptHistoryUnlessAskedNotTo()
        request.inertia(component = "BigInt") {
            put(key = "safe", value = RELOADED_SAFE_INTEGER)
            put(key = "big", value = RELOADED_BIG_INTEGER)
            bigIntegersBesidesBig()
        }
    }
    GET("/bigint/collision") { request ->
        request.inertiaPreserveBigIntegers()
        request.inertia(component = "BigInt") { smallIntegersWithAMarkerBuiltByTheApp() }
    }
    GET("/bigint/unflagged") { request ->
        request.inertiaEncryptHistory()
        request.inertia(component = "BigInt") { smallIntegersWithAMarkerBuiltByTheApp() }
    }
    POST("/bigint/echo") { request ->
        val echoed = request.receiveBody().field("value")
        request.inertiaPreserveBigIntegers()
        request.inertia(component = "BigInt") {
            put(key = "safe", value = SAFE_INTEGER)
            put(key = "big", value = echoed ?: jsonNodes.nullNode())
            put(key = "echoedType", value = javaScriptTypeOf(echoed))
            bigIntegersBesidesBig()
        }
    }
}
