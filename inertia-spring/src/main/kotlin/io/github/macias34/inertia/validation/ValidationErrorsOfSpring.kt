package io.github.macias34.inertia.validation

import jakarta.servlet.http.HttpServletRequest
import org.springframework.core.MethodParameter
import org.springframework.validation.BindException
import org.springframework.validation.Errors
import org.springframework.validation.FieldError
import org.springframework.validation.ObjectError
import org.springframework.validation.method.MethodValidationResult
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.CookieValue
import org.springframework.web.bind.annotation.MatrixVariable
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.method.annotation.HandlerMethodValidationException

internal fun errorsOf(exception: Throwable, request: HttpServletRequest): Map<String, List<String>>? =
    when (exception) {
        is InertiaValidationException -> exception.errors

        is MethodArgumentNotValidException -> errorsOf(errors = exception.bindingResult, request = request)

        is BindException -> errorsOf(errors = exception.bindingResult, request = request)

        is HandlerMethodValidationException ->
            errorsOfMethodValidation(result = exception, messages = MessagesOfTheApp(request))

        else -> null
    }

internal fun errorsOf(errors: Errors, request: HttpServletRequest): Map<String, List<String>> =
    errorsOf(errors = errors, messages = MessagesOfTheApp(request))

private fun errorsOf(errors: Errors, messages: MessagesOfTheApp): Map<String, List<String>> =
    errors.allErrors.groupBy(keySelector = { error -> error.key() }, valueTransform = messages::of)

private fun errorsOfMethodValidation(
    result: MethodValidationResult,
    messages: MessagesOfTheApp,
): Map<String, List<String>> {
    val ofBeans = result.beanResults.map { beanResult -> errorsOf(errors = beanResult, messages = messages) }
    val ofValues = result.valueResults.map { valueResult ->
        mapOf(valueResult.methodParameter.nameInTheRequest() to valueResult.resolvableErrors.map(messages::of))
    }

    return (ofBeans + ofValues).fold(emptyMap()) { all, next ->
        (all.keys + next.keys).associateWith { key -> all[key].orEmpty() + next[key].orEmpty() }
    }
}

private fun MethodParameter.nameInTheRequest(): String {
    val nameInItsAnnotation = parameterAnnotations.firstNotNullOfOrNull { it.requestName() }?.ifEmpty { null }

    return nameInItsAnnotation ?: parameterName ?: "arg$parameterIndex"
}

private fun Annotation.requestName(): String? = when (this) {
    is RequestParam -> name.ifEmpty { value }
    is PathVariable -> name.ifEmpty { value }
    is RequestHeader -> name.ifEmpty { value }
    is CookieValue -> name.ifEmpty { value }
    is MatrixVariable -> name.ifEmpty { value }
    is RequestPart -> name.ifEmpty { value }
    else -> null
}

private fun ObjectError.key(): String = if (this is FieldError) field.asDottedKey() else objectName

private fun String.asDottedKey(): String = replace(regex = indexBrackets, replacement = ".$1")

private val indexBrackets = Regex("""\[([^\]]*)]""")
