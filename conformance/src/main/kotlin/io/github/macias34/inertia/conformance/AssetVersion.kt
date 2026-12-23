package io.github.macias34.inertia.conformance

import io.github.macias34.inertia.PropsBuilder
import io.github.macias34.inertia.conformance.routes.Deployment
import io.github.macias34.inertia.inertia
import jakarta.servlet.http.HttpServletRequest
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse

private val pagesOnTheExampleVersion = setOf("/links/headers/version", "/visits/headers/version")

private const val PAGE_VERSION_ATTRIBUTE = "io.github.macias34.inertia.conformance.pageVersion"

class AssetVersion(private val deployment: Deployment) {
    fun of(request: HttpServletRequest): String {
        val path = request.requestURI
        val simulatesANewDeployment = request.getHeader("X-Simulate-Version-Change") != null
        val versionThePageRendersWith = request.getAttribute(PAGE_VERSION_ATTRIBUTE) as? String
        return when {
            simulatesANewDeployment -> "updated-version"
            versionThePageRendersWith != null -> versionThePageRendersWith
            path in pagesOnTheExampleVersion -> "example-version-header"
            path == "/history-version-reload" -> "deploy-${deployment.number}"
            else -> request.getHeader("X-Inertia-Version").orEmpty()
        }
    }
}

fun ServerRequest.inertiaOnVersion(
    version: String,
    component: String,
    props: PropsBuilder.() -> Unit = {},
): ServerResponse {
    servletRequest().setAttribute(PAGE_VERSION_ATTRIBUTE, version)
    return inertia(component = component, props = props)
}
