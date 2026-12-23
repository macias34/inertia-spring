package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.ResponseEntity
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes

public object Inertia {
    public fun render(
        component: String,
        status: HttpStatusCode = HttpStatus.OK,
        props: PropsBuilder.() -> Unit = {},
    ): ResponseEntity<ByteArray> =
        currentRequest("render").inertia(component = component, status = status, props = props)

    public fun share(block: PropsBuilder.() -> Unit) {
        currentRequest("share").inertiaShare(block)
    }

    public fun back(): ResponseEntity<Void> = currentRequest("back").redirectBack()

    public fun location(url: String): ResponseEntity<Void> = currentRequest("location").inertiaLocation(url)

    private fun currentRequest(name: String): HttpServletRequest {
        val attributes = RequestContextHolder.getRequestAttributes() as? ServletRequestAttributes

        return attributes?.request ?: error("Inertia.$name runs inside a request that DispatcherServlet handles")
    }
}
