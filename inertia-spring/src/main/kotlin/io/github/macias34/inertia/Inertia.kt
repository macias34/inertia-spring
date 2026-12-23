package io.github.macias34.inertia

import io.github.macias34.inertia.precognition.isPrecognitive
import io.github.macias34.inertia.precognition.stopPrecognitively
import io.github.macias34.inertia.validation.InertiaValidationException
import io.github.macias34.inertia.validation.errorsOf
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.ResponseEntity
import org.springframework.validation.BeanPropertyBindingResult
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes

public object Inertia {
    public fun render(
        component: String,
        status: HttpStatusCode = HttpStatus.OK,
        props: PropsBuilder.() -> Unit = {},
    ): ResponseEntity<ByteArray> =
        currentRequest("render").inertia(component = component, status = status, props = props)

    public inline fun <reified T> flash(key: String, value: T) {
        currentRequest("flash").inertiaFlash(key = key, value = value)
    }

    public fun share(block: PropsBuilder.() -> Unit) {
        currentRequest("share").inertiaShare(block)
    }

    public fun back(): ResponseEntity<Void> = currentRequest("back").redirectBack()

    public fun location(url: String): ResponseEntity<Void> = currentRequest("location").inertiaLocation(url)

    public fun validate(target: Any, vararg groups: Class<*>) {
        val request = currentRequest("validate")
        val validator = request.inertiaConfig.validator ?: error("Inertia.validate needs InertiaConfig.validator")
        val result = BeanPropertyBindingResult(target, target.javaClass.simpleName.replaceFirstChar { it.lowercase() })
        validator.validate(target, result, *groups)
        val errors = errorsOf(errors = result, request = request)

        if (request.isPrecognitive) request.stopPrecognitively(errors)
        val targetIsInvalid = errors.isNotEmpty()
        if (targetIsInvalid) throw InertiaValidationException(errors)
    }

    @PublishedApi
    internal fun currentRequest(name: String): HttpServletRequest {
        val attributes = RequestContextHolder.getRequestAttributes() as? ServletRequestAttributes

        return attributes?.request ?: error("Inertia.$name runs inside a request that DispatcherServlet handles")
    }
}
