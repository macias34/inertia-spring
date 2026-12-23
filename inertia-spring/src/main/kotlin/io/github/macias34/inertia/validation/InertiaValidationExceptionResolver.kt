package io.github.macias34.inertia.validation

import io.github.macias34.inertia.InertiaHeaders
import io.github.macias34.inertia.InertiaRequest
import io.github.macias34.inertia.redirectBackWithErrors
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.core.Ordered
import org.springframework.web.servlet.HandlerExceptionResolver
import org.springframework.web.servlet.ModelAndView

public class InertiaValidationExceptionResolver :
    HandlerExceptionResolver,
    Ordered {
    override fun getOrder(): Int = ORDER

    override fun resolveException(
        request: HttpServletRequest,
        response: HttpServletResponse,
        handler: Any?,
        ex: Exception,
    ): ModelAndView? {
        val isInertiaVisit = InertiaRequest(request).isInertia
        val errors = errorsOf(exception = ex, request = request)
        val exceptionCarriesNoValidationErrors = errors == null
        if (!isInertiaVisit || exceptionCarriesNoValidationErrors) return null

        val bag = request.getHeader(InertiaHeaders.ERROR_BAG).orEmpty()
        val redirect = request.redirectBackWithErrors(errors = errors, bag = bag)
        response.status = redirect.statusCode.value()
        redirect.headers.forEach { name, values -> values.forEach { value -> response.addHeader(name, value) } }

        return ModelAndView()
    }

    public companion object {
        public const val ORDER: Int = -1
    }
}
