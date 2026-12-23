package io.github.macias34.inertia.precognition

import io.github.macias34.inertia.validation.errorsOf
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.core.Ordered
import org.springframework.core.PriorityOrdered
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.web.servlet.HandlerExceptionResolver
import org.springframework.web.servlet.ModelAndView
import tools.jackson.databind.json.JsonMapper

public class PrecognitionExceptionResolver :
    HandlerExceptionResolver,
    PriorityOrdered {
    override fun resolveException(
        request: HttpServletRequest,
        response: HttpServletResponse,
        handler: Any?,
        ex: Exception,
    ): ModelAndView? {
        request.handlerEnded()
        val errors = errorsOfPrecognition(request = request, exception = ex) ?: return null

        response.answerPrecognition(request = request, errors = errors)
        return ModelAndView()
    }

    override fun getOrder(): Int = Ordered.HIGHEST_PRECEDENCE
}

private fun errorsOfPrecognition(request: HttpServletRequest, exception: Exception): Map<String, List<String>>? {
    val validationSucceeded = exception is PrecognitionSucceeded
    if (validationSucceeded) return emptyMap()

    return if (request.isPrecognitive) errorsOf(exception = exception, request = request) else null
}

private fun HttpServletResponse.answerPrecognition(request: HttpServletRequest, errors: Map<String, List<String>>) {
    val validatedFields = try {
        ValidatedFields.of(request.getHeader(PRECOGNITION_VALIDATE_ONLY))
    } catch (tooManyFields: TooManyValidatedFields) {
        sendError(HttpStatus.BAD_REQUEST.value(), tooManyFields.message)
        return
    }
    val errorsOfValidatedFields = errors.filterKeys(validatedFields::include)

    val inputIsValid = errorsOfValidatedFields.isEmpty()
    if (inputIsValid) answerSuccess() else answerErrors(errorsOfValidatedFields)
}

private fun HttpServletResponse.answerSuccess() {
    setHeader(PRECOGNITION_SUCCESS, "true")
    status = HttpStatus.NO_CONTENT.value()
}

private fun HttpServletResponse.answerErrors(errors: Map<String, List<String>>) {
    status = HttpStatus.UNPROCESSABLE_CONTENT.value()
    contentType = MediaType.APPLICATION_JSON_VALUE
    outputStream.write(validationErrorJson.writeValueAsBytes(validationError(errors)))
}

private fun validationError(errors: Map<String, List<String>>): Map<String, Any> = mapOf(
    "message" to summaryOf(errors.values.flatten()),
    "errors" to errors,
)

private fun summaryOf(messages: List<String>): String {
    val first = messages.firstOrNull() ?: return "The given data was invalid."
    val more = messages.size - 1

    return when (more) {
        0 -> first
        1 -> "$first (and 1 more error)"
        else -> "$first (and $more more errors)"
    }
}

private val validationErrorJson: JsonMapper = JsonMapper.builder().build()

private const val PRECOGNITION_VALIDATE_ONLY = "Precognition-Validate-Only"

private const val PRECOGNITION_SUCCESS = "Precognition-Success"
