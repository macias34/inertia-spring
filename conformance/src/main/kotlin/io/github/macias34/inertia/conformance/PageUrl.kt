package io.github.macias34.inertia.conformance

import io.github.macias34.inertia.PropsBuilder
import io.github.macias34.inertia.inertia
import jakarta.servlet.ServletRequest
import jakarta.servlet.ServletRequestWrapper
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpHeaders
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse

private const val PAGE_URL_ATTRIBUTE = "io.github.macias34.inertia.conformance.pageUrl"

private val HttpServletRequest.sentByTheBrowser: HttpServletRequest
    get() = generateSequence<ServletRequest>(this) {
        (it as? ServletRequestWrapper)?.request
    }.last() as HttpServletRequest

fun HttpServletRequest.pathAndQuery(): String {
    val path = sentByTheBrowser.requestURI
    val query = queryString ?: return path
    return "$path?$query"
}

fun pageUrlOf(request: HttpServletRequest): String =
    request.getAttribute(PAGE_URL_ATTRIBUTE) as? String ?: request.pathAndQuery()

fun ServerRequest.absoluteUrl(): String {
    val request = servletRequest()
    return "${request.scheme}://${request.getHeader(HttpHeaders.HOST)}${request.pathAndQuery()}"
}

fun ServerRequest.inertiaAt(url: String, component: String, props: PropsBuilder.() -> Unit = {}): ServerResponse {
    servletRequest().setAttribute(PAGE_URL_ATTRIBUTE, url)
    return inertia(component = component, props = props)
}
