package io.github.macias34.inertia

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.util.WebUtils

public class InertiaFilter(private val config: InertiaConfig) : OncePerRequestFilter() {
    override fun shouldNotFilterAsyncDispatch(): Boolean = false

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        request.setAttribute(CONFIG_ATTRIBUTE, config)

        val versionToReloadOn = if (isAsyncDispatch(request)) null else versionToReloadOn(request)
        if (versionToReloadOn != null) {
            answerThatTheAssetsChanged(request = request, response = response, currentVersion = versionToReloadOn)
            return
        }

        val wrapperOfTheFirstDispatch = WebUtils.getNativeResponse(response, InertiaResponse::class.java)
        val answer = wrapperOfTheFirstDispatch ?: InertiaResponse(request = request, response = response)
        val responseForTheRoute = if (wrapperOfTheFirstDispatch != null) response else answer

        filterChain.doFilter(request, responseForTheRoute)

        if (!isAsyncStarted(request)) answer.finish()
    }

    private fun versionToReloadOn(request: HttpServletRequest): String? {
        val visit = InertiaRequest(request)
        val isInertiaGet = visit.isInertia && request.method == HttpMethod.GET.name()
        if (!isInertiaGet) return null

        val currentVersion = config.version(request)
        val clientHasOtherAssets = visit.version != currentVersion

        return if (clientHasOtherAssets) currentVersion else null
    }

    private fun answerThatTheAssetsChanged(
        request: HttpServletRequest,
        response: HttpServletResponse,
        currentVersion: String,
    ) {
        response.status = HttpStatus.CONFLICT.value()
        response.setHeader(InertiaHeaders.LOCATION, InertiaRequest(request).fullUrl)
        response.setHeader(InertiaHeaders.VERSION, currentVersion)
        response.varyOnInertia()
    }

    public companion object {
        public const val ORDER: Int = -104
    }
}

internal val HttpServletRequest.inertiaConfig: InertiaConfig
    get() = getAttribute(CONFIG_ATTRIBUTE) as? InertiaConfig
        ?: error("Register InertiaFilter to render Inertia pages: FilterRegistrationBean(InertiaFilter(config))")

private const val CONFIG_ATTRIBUTE = "io.github.macias34.inertia.InertiaFilter.config"
