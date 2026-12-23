package io.github.macias34.inertia.conformance.routes

import java.util.concurrent.atomic.AtomicReference

private const val REQUIRED_NAME_ERROR = "The name field is required."

class FlashedErrors {
    private val errors = AtomicReference(emptyMap<String, String>())

    fun flashTheNameIsRequired() {
        errors.set(mapOf("name" to REQUIRED_NAME_ERROR))
    }

    fun take(): Map<String, String> = errors.getAndSet(emptyMap())
}
