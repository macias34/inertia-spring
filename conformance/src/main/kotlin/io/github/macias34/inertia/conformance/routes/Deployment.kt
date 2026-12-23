package io.github.macias34.inertia.conformance.routes

import java.util.concurrent.atomic.AtomicReference

class Deployment {
    private val current = AtomicReference("1")

    val number: String get() = current.get()

    fun deploy(number: String) {
        current.set(number)
    }
}
