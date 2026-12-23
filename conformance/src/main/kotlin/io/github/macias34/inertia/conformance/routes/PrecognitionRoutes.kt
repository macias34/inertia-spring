package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.Inertia
import io.github.macias34.inertia.conformance.Uploads
import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.receiveBody
import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.inertia
import io.github.macias34.inertia.precognition.isPrecognitive
import io.github.macias34.inertia.validation.InertiaValidationException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

const val VALIDATION_DELAY = 250L
private const val SLOW_VALIDATION_DELAY = 2000L
private const val ERROR_SYNC_DELAY = 100L
private const val CUSTOM_HEADER_VALUE = "custom-value"

private val methodsOfTheDefaultForm = listOf(HttpMethod.POST, HttpMethod.QUERY)

fun precognitionRoutes(): RouterFunction<ServerResponse> = router {
    methodsOfTheDefaultForm.forEach { formMethod ->
        (method(formMethod) and "/precognition/default") { request ->
            if (request.isPrecognitive) {
                val clientAsksForASlowAnswer = request.queryText("slow") != null
                Thread.sleep(if (clientAsksForASlowAnswer) SLOW_VALIDATION_DELAY else VALIDATION_DELAY)
                Inertia.validate(NameAndEmailForm.of(request.receiveBody(Uploads.FieldsAndFiles)))
            }
            request.renderDump()
        }
    }

    POST("/precognition/transform-keys") { request ->
        if (request.isPrecognitive) {
            Thread.sleep(VALIDATION_DELAY)
            Inertia.validate(CustomerForm.of(request.receiveBody(Uploads.FieldsAndFiles)))
        }
        request.renderDump()
    }

    POST("/precognition/with-all-errors") { request ->
        Thread.sleep(VALIDATION_DELAY)
        val form = NameAndEmailForm.of(request.receiveBody())
        val everyError = form.everyErrorAsExpressListsIt()
        val formIsInvalid = everyError.isNotEmpty()
        if (formIsInvalid) throw InertiaValidationException(everyError)
        Inertia.validate(form)
        ServerResponse.noContent().build()
    }

    POST("/precognition/files") { request ->
        Thread.sleep(VALIDATION_DELAY)
        Inertia.validate(NameAndAvatarForm.of(request.receiveBody(Uploads.FieldsAndFiles)))
        ServerResponse.noContent().build()
    }

    POST("/precognition/headers") { request ->
        val customHeaderWasSent = request.headers().firstHeader("X-Custom-Header") == CUSTOM_HEADER_VALUE

        Thread.sleep(VALIDATION_DELAY)
        if (customHeaderWasSent) {
            throw InertiaValidationException(mapOf("name" to listOf("Custom header received: $CUSTOM_HEADER_VALUE")))
        }
        Inertia.validate(NameForm.of(request.receiveBody()))
        ServerResponse.noContent().build()
    }

    POST("/precognition/error-sync") { request ->
        Thread.sleep(ERROR_SYNC_DELAY)
        try {
            Inertia.validate(FilledNameAndEmailForm.of(request.receiveBody(Uploads.FieldsAndFiles)))
            redirectSeeOther("/")
        } catch (invalidInput: InertiaValidationException) {
            if (request.isPrecognitive) throw invalidInput
            request.inertia(component = request.errorSyncComponent()) {
                put(key = "errors", value = invalidInput.errors.mapValues { (_, messages) -> messages.first() })
            }
        }
    }
}

private fun ServerRequest.errorSyncComponent(): String {
    val cameFromTheFormHelper = headers().firstHeader(HttpHeaders.REFERER).orEmpty().contains("/form-helper/")

    return if (cameFromTheFormHelper) "FormHelper/Precognition/ErrorSync" else "FormComponent/Precognition/ErrorSync"
}
