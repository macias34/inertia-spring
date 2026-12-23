package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpHeaders
import java.net.URI
import java.net.URISyntaxException

internal object InertiaHeaders {
    const val INERTIA = "X-Inertia"
    const val VERSION = "X-Inertia-Version"
    const val LOCATION = "X-Inertia-Location"
    const val REDIRECT = "X-Inertia-Redirect"
}

internal class InertiaRequest(private val request: HttpServletRequest) {
    val isInertia: Boolean get() = !request.getHeader(InertiaHeaders.INERTIA).isNullOrEmpty()

    val version: String get() = request.getHeader(InertiaHeaders.VERSION).orEmpty()

    val isPrefetch: Boolean
        get() {
            val secPurpose = request.getHeader("Sec-Purpose").orEmpty().substringBefore(';').trim()
            return listOf(request.getHeader("X-Moz"), request.getHeader("Purpose"), secPurpose)
                .any { it.equals(other = "prefetch", ignoreCase = true) }
        }

    val isXmlHttpRequest: Boolean get() = request.getHeader("X-Requested-With") == "XMLHttpRequest"

    val root: String
        get() {
            val portIsTheSchemeDefault = defaultPorts[request.scheme.lowercase()] == request.serverPort
            val port = if (portIsTheSchemeDefault) "" else ":${request.serverPort}"
            return "${request.scheme}://${request.serverName}$port"
        }

    val fullUrl: String get() = "$root${request.pathAndQuery()}"

    val refererOnThisSite: String?
        get() {
            val referer = request.getHeader(HttpHeaders.REFERER) ?: return null
            val refererUrl = uriOrNull(referer) ?: return null
            val sameScheme = refererUrl.scheme.equals(other = request.scheme, ignoreCase = true)
            val sameHost = refererUrl.host.equals(other = request.serverName, ignoreCase = true)
            val samePort = refererUrl.portOrTheSchemeDefault() == request.serverPort

            return referer.takeIf { sameScheme && sameHost && samePort }
        }
}

private fun uriOrNull(text: String): URI? = try {
    URI(text)
} catch (_: URISyntaxException) {
    null
}

private fun URI.portOrTheSchemeDefault(): Int? = if (port == PORT_NOT_GIVEN) defaultPorts[scheme?.lowercase()] else port

internal fun HttpServletRequest.pathAndQuery(): String {
    val query = queryString ?: return requestURI
    return "$requestURI?$query"
}

private const val HTTP_DEFAULT_PORT = 80

private const val HTTPS_DEFAULT_PORT = 443

private const val PORT_NOT_GIVEN = -1

private val defaultPorts = mapOf("http" to HTTP_DEFAULT_PORT, "https" to HTTPS_DEFAULT_PORT)
