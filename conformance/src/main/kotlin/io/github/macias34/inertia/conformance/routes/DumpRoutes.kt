package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.Uploads
import io.github.macias34.inertia.conformance.headersDump
import io.github.macias34.inertia.conformance.pathAndQuery
import io.github.macias34.inertia.conformance.query
import io.github.macias34.inertia.conformance.receiveBody
import io.github.macias34.inertia.inertia
import org.springframework.http.HttpMethod
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private val dumpedMethods = listOf(
    HttpMethod.GET,
    HttpMethod.POST,
    HttpMethod.PUT,
    HttpMethod.PATCH,
    HttpMethod.DELETE,
    HttpMethod.QUERY,
)

fun ServerRequest.renderDump(uploads: Uploads = Uploads.FieldsAndFiles): ServerResponse {
    val body = receiveBody(uploads)
    val headers = headersDump()
    val method = method().name().lowercase()
    val query = query()
    val url = servletRequest().pathAndQuery()
    return inertia(component = "Dump") {
        put(key = "headers", value = headers)
        put(key = "method", value = method)
        put(key = "form", value = body.fieldsOrEmpty())
        put(key = "query", value = query)
        body.files?.let { put(key = "files", value = it) }
        put(key = "url", value = url)
    }
}

fun dumpRoutes(): RouterFunction<ServerResponse> = router {
    dumpedMethods.forEach { dumpedMethod ->
        (method(dumpedMethod) and "/dump/${dumpedMethod.name().lowercase()}") { request -> request.renderDump() }
    }
}
