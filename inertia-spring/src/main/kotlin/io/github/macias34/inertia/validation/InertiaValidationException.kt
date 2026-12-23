package io.github.macias34.inertia.validation

import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.ProblemDetail
import org.springframework.web.ErrorResponse

public class InertiaValidationException(public val errors: Map<String, List<String>>) :
    RuntimeException("The data was invalid: ${errors.keys.joinToString()}"),
    ErrorResponse {
    private val problemDetail: ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "The given data was invalid.").apply {
            setProperty(ERRORS_PROPERTY, errors)
        }

    override fun getStatusCode(): HttpStatusCode = HttpStatus.BAD_REQUEST

    override fun getBody(): ProblemDetail = problemDetail

    private companion object {
        const val ERRORS_PROPERTY = "errors"
    }
}
