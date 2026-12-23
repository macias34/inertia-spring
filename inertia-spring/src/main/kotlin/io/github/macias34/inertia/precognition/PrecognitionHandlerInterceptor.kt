package io.github.macias34.inertia.precognition

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.web.method.HandlerMethod
import org.springframework.web.servlet.HandlerInterceptor

internal class PrecognitionHandlerInterceptor : HandlerInterceptor {
    override fun preHandle(request: HttpServletRequest, response: HttpServletResponse, handler: Any): Boolean {
        val aPrecognitiveHandlerRuns = request.isPrecognitive && handler is HandlerMethod && handler.isPrecognitive()
        if (aPrecognitiveHandlerRuns) request.setAttribute(PRECOGNITIVE_HANDLER_RUNS_ATTRIBUTE, true)

        return true
    }
}

internal val HttpServletRequest.precognitiveHandlerRuns: Boolean
    get() = getAttribute(PRECOGNITIVE_HANDLER_RUNS_ATTRIBUTE) != null

internal fun HttpServletRequest.handlerEnded() {
    removeAttribute(PRECOGNITIVE_HANDLER_RUNS_ATTRIBUTE)
}

private const val PRECOGNITIVE_HANDLER_RUNS_ATTRIBUTE =
    "io.github.macias34.inertia.precognition.precognitiveHandlerRuns"
