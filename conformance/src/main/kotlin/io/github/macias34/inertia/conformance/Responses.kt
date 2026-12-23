package io.github.macias34.inertia.conformance

import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import tools.jackson.databind.JsonNode

fun redirectSeeOther(url: String): ServerResponse =
    ServerResponse.status(HttpStatus.SEE_OTHER).header(HttpHeaders.LOCATION, url).build()

fun respondJson(json: JsonNode, status: HttpStatusCode = HttpStatus.OK): ServerResponse =
    respondText(text = json.toString(), contentType = MediaType.APPLICATION_JSON, status = status)

fun respondText(text: String, contentType: MediaType, status: HttpStatusCode = HttpStatus.OK): ServerResponse =
    ServerResponse.status(status).contentType(MediaType(contentType, Charsets.UTF_8)).body(text)

private fun String.capitalized(): String = replaceFirstChar { it.uppercaseChar() }

fun ServerRequest.componentFromPath(): String = path()
    .drop(1)
    .split('/')
    .joinToString(separator = "/") { it.capitalized() }
    .split('-')
    .joinToString(separator = "") { it.capitalized() }

fun ServerRequest.sendsHeader(name: String): Boolean = servletRequest().getHeader(name) != null

fun ServerRequest.queryText(name: String): String? = query()[name].textOrNull()

fun ServerRequest.pageNumber(parameter: String = "page"): Int = queryText(parameter)?.toIntOrNull() ?: 1

fun ServerRequest.reloadsTheProps(): Boolean = sendsHeader("X-Inertia-Partial-Data")

fun ServerRequest.reloadsTheProp(name: String): Boolean =
    servletRequest().getHeader("X-Inertia-Partial-Data")?.split(',')?.contains(name) == true

fun ServerRequest.delayWhenReloadingTheProps(millis: Long) {
    if (reloadsTheProps()) Thread.sleep(millis)
}
