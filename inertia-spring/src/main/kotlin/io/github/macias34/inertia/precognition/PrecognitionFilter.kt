package io.github.macias34.inertia.precognition

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.servlet.function.ServerRequest

public class PrecognitionFilter : OncePerRequestFilter() {
    override fun shouldNotFilterAsyncDispatch(): Boolean = false

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val attemptsPrecognition = request.getHeader(PRECOGNITION_HEADER) == "true"
        if (attemptsPrecognition) request.setAttribute(PRECOGNITIVE_ATTRIBUTE, true)

        val answer = PrecognitionResponse(request = request, response = response, log = logger)
        try {
            filterChain.doFilter(request, answer)
        } finally {
            if (!isAsyncStarted(request)) answer.finish()
        }
    }

    public companion object {
        public const val ORDER: Int = -110
    }
}

public val HttpServletRequest.isPrecognitive: Boolean
    get() = getAttribute(PRECOGNITIVE_ATTRIBUTE) != null

public val ServerRequest.isPrecognitive: Boolean
    get() = servletRequest().isPrecognitive

internal const val PRECOGNITION_HEADER = "Precognition"

private const val PRECOGNITIVE_ATTRIBUTE = "io.github.macias34.inertia.precognition.precognitive"
