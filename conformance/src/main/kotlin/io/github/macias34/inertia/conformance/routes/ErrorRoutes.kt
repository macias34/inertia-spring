package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.jsonObject
import io.github.macias34.inertia.conformance.respondJson
import io.github.macias34.inertia.conformance.respondText
import io.github.macias34.inertia.conformance.sendsHeader
import io.github.macias34.inertia.inertia
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private const val SLEEP = 2000L
private const val SERVER_ERROR = 500
private const val PROMISED_BYTES = 1L

private fun answerThatBreaksOff(): ServerResponse = ServerResponse.ok()
    .contentLength(PROMISED_BYTES)
    .header(HttpHeaders.CONNECTION, "close")
    .build { _, response ->
        response.flushBuffer()
        null
    }

fun errorRoutes(): RouterFunction<ServerResponse> = router {
    "/sleep" { _ ->
        Thread.sleep(SLEEP)
        respondText(text = "", contentType = MediaType.TEXT_PLAIN)
    }
    POST("/disconnect") { _ -> answerThatBreaksOff() }
    POST("/json") { _ -> respondJson(jsonObject { put("foo", "bar") }) }
    GET("/inertia-error-page") { request ->
        val isInertiaVisit = request.sendsHeader("X-Inertia")
        val status = if (isInertiaVisit) HttpStatus.INTERNAL_SERVER_ERROR else HttpStatus.OK
        request.inertia(component = "ErrorPage", status = status) { put(key = "status", value = SERVER_ERROR) }
    }
    GET("/http-handlers/error") { _ ->
        respondText(
            text = "Internal Server Error",
            contentType = MediaType.TEXT_HTML,
            status = HttpStatus.INTERNAL_SERVER_ERROR,
        )
    }
}
