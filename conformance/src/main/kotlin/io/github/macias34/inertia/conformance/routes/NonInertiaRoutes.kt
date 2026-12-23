package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.query
import io.github.macias34.inertia.conformance.respondText
import io.github.macias34.inertia.conformance.textOrNull
import org.springframework.http.MediaType
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import tools.jackson.databind.node.ObjectNode
import java.net.URLEncoder

private val nonInertiaPage = """
    <!DOCTYPE html>
    <html>
      <head><title>Non-Inertia Page</title></head>
      <body>
        <h1>This is a page that does not have the Inertia app loaded.</h1>
        <p><a href="/navigate-non-inertia">Go to Inertia page</a></p>
      </body>
    </html>
""".trimIndent()

private val xssPage = """
    <!DOCTYPE html>
    <html>
      <head><title>XSS Test Page</title></head>
      <body>
        <script>window.parent.xssExecuted = true;</script>
        <p>XSS test page</p>
      </body>
    </html>
""".trimIndent()

private fun ObjectNode.asSearchParams(): String = properties().joinToString(separator = "&") { (key, value) ->
    val text = value.textOrNull() ?: value.toString()
    URLEncoder.encode(key, Charsets.UTF_8) + "=" + URLEncoder.encode(text, Charsets.UTF_8)
}

fun nonInertiaRoutes(): RouterFunction<ServerResponse> = router {
    "/non-inertia" { _ -> respondText(text = nonInertiaPage, contentType = MediaType.TEXT_HTML) }
    POST("/non-inertia/xss") { _ -> respondText(text = xssPage, contentType = MediaType.TEXT_HTML) }
    GET("/non-inertia/download") { request ->
        respondText(text = "query:${request.query().asSearchParams()}", contentType = MediaType.TEXT_PLAIN)
    }
}
