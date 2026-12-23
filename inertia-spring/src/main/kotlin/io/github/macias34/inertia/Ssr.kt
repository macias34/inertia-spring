package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest
import org.springframework.web.servlet.function.ServerRequest
import tools.jackson.databind.node.ObjectNode

public fun interface SsrGateway {
    public fun dispatch(page: ObjectNode, request: HttpServletRequest): SsrResponse?
}

public data class SsrResponse(public val head: String, public val body: String)

public fun HttpServletRequest.inertiaWithoutSsr() {
    inertiaOptions.rendersWithoutSsr = true
}

public fun ServerRequest.inertiaWithoutSsr() {
    servletRequest().inertiaWithoutSsr()
}
