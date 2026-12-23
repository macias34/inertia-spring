package io.github.macias34.inertia.precognition

import io.github.macias34.inertia.validation.InertiaValidationException
import jakarta.servlet.http.HttpServletRequest

@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)
public annotation class Precognitive

internal class PrecognitionSucceeded : RuntimeException("A precognitive request stops once its input is validated")

internal fun HttpServletRequest.stopPrecognitively(errors: Map<String, List<String>> = emptyMap()): Nothing {
    setAttribute(STOPPED_ATTRIBUTE, true)

    val inputIsInvalid = errors.isNotEmpty()
    throw if (inputIsInvalid) InertiaValidationException(errors) else PrecognitionSucceeded()
}

internal val HttpServletRequest.wasStoppedPrecognitively: Boolean
    get() = getAttribute(STOPPED_ATTRIBUTE) != null

private const val STOPPED_ATTRIBUTE = "io.github.macias34.inertia.precognition.stopped"
