package io.github.macias34.inertia.conformance

import io.github.macias34.inertia.HttpSsrGateway
import io.github.macias34.inertia.SsrGateway
import io.github.macias34.inertia.SsrResponse
import jakarta.servlet.http.HttpServletRequest
import tools.jackson.databind.node.ObjectNode

private const val SSR_PORT = 13714
private val ssrAutoPorts = mapOf("vue3" to 13718, "react" to 13719, "svelte" to 13720)

class TestAppSsrGateway(packageName: String) : SsrGateway {
    private val main = HttpSsrGateway(url = "http://127.0.0.1:$SSR_PORT")
    private val auto = HttpSsrGateway(url = "http://127.0.0.1:${ssrAutoPorts.getValue(packageName)}")

    override fun dispatch(page: ObjectNode, request: HttpServletRequest): SsrResponse? =
        when (request.ssrServerOfThePage) {
            SsrServer.Main -> main.dispatch(page = page, request = request)
            SsrServer.Auto -> auto.dispatch(page = page, request = request)
            null -> null
        }
}
