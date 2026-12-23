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
    const val PARTIAL_COMPONENT = "X-Inertia-Partial-Component"
    const val PARTIAL_DATA = "X-Inertia-Partial-Data"
    const val PARTIAL_EXCEPT = "X-Inertia-Partial-Except"
    const val RESET = "X-Inertia-Reset"
    const val INFINITE_SCROLL_MERGE_INTENT = "X-Inertia-Infinite-Scroll-Merge-Intent"
    const val EXCEPT_ONCE_PROPS = "X-Inertia-Except-Once-Props"
    const val ERROR_BAG = "X-Inertia-Error-Bag"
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

    fun propsRequestOf(component: String): PropsRequest = PropsRequest(
        isInertia = isInertia,
        partialReload = partialReloadOf(component),
        resetPaths = pathsIn(InertiaHeaders.RESET),
        scrollItemsArePrepended = request.getHeader(InertiaHeaders.INFINITE_SCROLL_MERGE_INTENT) == "prepend",
        loadedOnceProps = pathsIn(InertiaHeaders.EXCEPT_ONCE_PROPS),
    )

    fun reloadsPartially(component: String): Boolean = request.getHeader(InertiaHeaders.PARTIAL_COMPONENT) == component

    private fun partialReloadOf(component: String): PartialReload? {
        if (!reloadsPartially(component)) return null

        return PartialReload(
            only = pathsIn(InertiaHeaders.PARTIAL_DATA),
            except = pathsIn(InertiaHeaders.PARTIAL_EXCEPT),
        )
    }

    private fun pathsIn(header: String): List<String> =
        request.getHeader(header).orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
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

internal class PropsRequest(
    val isInertia: Boolean,
    val partialReload: PartialReload?,
    val resetPaths: List<String>,
    val scrollItemsArePrepended: Boolean,
    private val loadedOnceProps: List<String>,
) {
    fun clientAlreadyLoaded(path: String, once: Once): Boolean =
        once.letsTheClientKeepIt() && once.keyAt(path) in loadedOnceProps
}

internal class PartialReload(private val only: List<String>, private val except: List<String>) {
    fun wants(path: String): Boolean {
        val asksForEverything = only.isEmpty()
        val asksForItOrWhatHoldsIt = only.any { path.isSameOrInside(it) }
        val asksForSomethingInsideIt = only.any { it.isInside(path) }
        val excludesIt = except.any { path.isSameOrInside(it) }

        return (asksForEverything || asksForItOrWhatHoldsIt || asksForSomethingInsideIt) && !excludesIt
    }

    fun describes(path: String): Boolean {
        val excludesIt = except.any { path.isSameOrInside(it) }

        return asksForAllOf(path) && !excludesIt
    }

    fun mayLeaveOutSomethingInside(path: String): Boolean {
        val excludesSomethingInsideIt = except.any { it.isInside(path) }

        return !asksForAllOf(path) || excludesSomethingInsideIt
    }

    private fun asksForAllOf(path: String): Boolean = only.isEmpty() || only.any { path.isSameOrInside(it) }
}

private fun String.isInside(parent: String): Boolean = startsWith("$parent.")

private fun String.isSameOrInside(parent: String): Boolean = this == parent || isInside(parent)
