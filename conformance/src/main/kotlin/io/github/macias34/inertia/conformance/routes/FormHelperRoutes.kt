package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.receiveBody
import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private const val MINIMUM_LENGTH = 3
private const val EVENTS_DELAY = 250L

private fun String?.isTooShort(): Boolean = this == null || length < MINIMUM_LENGTH

fun formHelperRoutes(): RouterFunction<ServerResponse> = router {
    POST("/form-helper/data") { request ->
        request.inertia(component = "FormHelper/Data") { put(key = "errors", value = nameAndHandleErrors) }
    }
    POST("/form-helper/data/redirect-back") { _ -> redirectSeeOther("/form-helper/data") }
    POST("/form-helper/effect-count") { request -> request.inertia(component = "FormHelper/EffectCount") }
    POST("/form-helper/dirty") { _ -> redirectSeeOther("/form-helper/dirty") }
    POST("/form-helper/dirty/redirect-back") { _ -> redirectSeeOther("/form-helper/dirty") }
    POST("/form-helper/errors") { request ->
        request.inertia(component = "FormHelper/Errors") { put(key = "errors", value = nameAndHandleErrors) }
    }
    GET("/form-helper/errors/clear-on-resubmit") { request ->
        request.inertia(component = "FormHelper/ErrorsClearOnResubmit")
    }
    POST("/form-helper/errors/clear-on-resubmit") { request ->
        val body = request.receiveBody()
        val errors = buildMap {
            if (body.text("name").isTooShort()) put(key = "name", value = "The name must be at least 3 characters.")
            if (body.text("handle").isTooShort()) {
                put(key = "handle", value = "The handle must be at least 3 characters.")
            }
        }
        request.inertia(component = "FormHelper/ErrorsClearOnResubmit") { put(key = "errors", value = errors) }
    }
    POST("/form-helper/events/errors") { request ->
        Thread.sleep(EVENTS_DELAY)
        request.inertia(component = "FormHelper/Events") { put(key = "errors", value = nameAndHandleErrors) }
    }
}
