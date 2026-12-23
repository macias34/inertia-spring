package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.Uploads
import io.github.macias34.inertia.conformance.inertiaAt
import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.receiveBody
import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.inertia
import io.github.macias34.inertia.inertiaFlash
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import java.util.concurrent.atomic.AtomicReference

private const val MINIMUM_NAME_LENGTH = 10
private const val SLOW_SUBMIT_DELAY = 500L

private val resetAttributePages = listOf(
    "reset-on-error" to "ResetOnError",
    "reset-on-success" to "ResetOnSuccess",
    "reset-on-error-fields" to "ResetOnErrorFields",
    "reset-on-success-fields" to "ResetOnSuccessFields",
)

fun formComponentRoutes(optimisticSessions: OptimisticSessions): RouterFunction<ServerResponse> = router {
    defaultValueRoutes()
    submitRoutes()
    eventRoutes()
    resetAttributeRoutes()
    optimisticFormRoutes(optimisticSessions)
}

private fun RouterFunctionDsl.defaultValueRoutes() {
    val defaultValueErrors = AtomicReference(emptyMap<String, String>())

    GET("/form-component/default-value") { request ->
        val errors = defaultValueErrors.getAndSet(emptyMap())
        request.inertia(component = "FormComponent/DefaultValue") {
            put(key = "user", value = mapOf("name" to "John Doe"))
            put(key = "errors", value = errors)
        }
    }
    PATCH("/form-component/default-value") { request ->
        val name = request.receiveBody().text("name")
        val nameIsTooShort = name == null || name.length < MINIMUM_NAME_LENGTH
        if (nameIsTooShort) {
            defaultValueErrors.set(mapOf("user.name" to "The name must be at least 10 characters."))
            redirectSeeOther("/form-component/default-value")
        } else {
            redirectSeeOther("/")
        }
    }
}

private fun RouterFunctionDsl.submitRoutes() {
    GET("/form-component/elements") { request ->
        request.inertia(component = "FormComponent/Elements") {
            put(key = "queryStringArrayFormat", value = request.queryText("queryStringArrayFormat") ?: "brackets")
        }
    }
    POST("/form-component/errors") { request ->
        request.inertia(component = "FormComponent/Errors") { put(key = "errors", value = nameAndHandleErrors) }
    }
    POST("/form-component/errors/bag") { request ->
        request.inertia(component = "FormComponent/Errors") {
            put(key = "errors", value = mapOf("bag" to nameAndHandleErrors))
        }
    }
    GET("/form-component/url/with/segements") { request -> request.inertia(component = "FormComponent/EmptyAction") }
    POST("/form-component/url/with/segements") { request ->
        request.inertia(component = "FormComponent/EmptyAction") {
            put(key = "errors", value = mapOf("name" to "Something went wrong"))
        }
    }
    POST("/form-component/submit-complete/redirect") { _ -> redirectSeeOther("/") }
    POST("/form-component/wayfinder") { request -> request.inertia(component = "FormComponent/Wayfinder") }
    GET("/form-component/invalidate-tags/{propType}") { request ->
        request.inertia(component = "FormComponent/InvalidateTags") {
            put(key = "lastLoaded", value = System.currentTimeMillis())
            put(key = "propType", value = request.pathVariable("propType"))
        }
    }
    POST("/form-component/view-transition") { request -> request.inertia(component = "ViewTransition/PageB") }
    POST("/view-transition/form-errors") { request ->
        request.inertia(component = "ViewTransition/FormErrors") {
            put(key = "errors", value = mapOf("name" to "The name field is required."))
        }
    }
}

private fun RouterFunctionDsl.eventRoutes() {
    POST("/form-component/events/delay") { request ->
        Thread.sleep(SLOW_SUBMIT_DELAY)
        request.inertia(component = "FormComponent/Events")
    }
    GET("/form-component/unmount-cancel/{cancelOnUnmount}") { request ->
        request.inertia(component = "FormComponent/UnmountCancel") {
            put(key = "cancelOnUnmount", value = request.pathVariable("cancelOnUnmount") == "yes")
        }
    }
    POST("/form-component/unmount-cancel/{cancelOnUnmount}") { request ->
        Thread.sleep(SLOW_SUBMIT_DELAY)
        request.inertia(component = "FormComponent/UnmountCancel") {
            put(key = "cancelOnUnmount", value = request.pathVariable("cancelOnUnmount") == "yes")
        }
    }
    GET("/form-component/disable-while-processing/{disable}") { request ->
        request.inertia(component = "FormComponent/DisableWhileProcessing") {
            put(key = "disable", value = request.pathVariable("disable") == "yes")
        }
    }
    POST("/form-component/disable-while-processing/{disable}/submit") { request ->
        Thread.sleep(SLOW_SUBMIT_DELAY)
        request.inertia(component = "FormComponent/DisableWhileProcessing") {
            put(key = "disable", value = request.pathVariable("disable") == "yes")
        }
    }
    GET("/form-component/async-on-success") { request -> request.inertia(component = "FormComponent/AsyncOnSuccess") }
    POST("/form-component/async-on-success/submit") { request ->
        request.inertia(component = "FormComponent/AsyncOnSuccess")
    }
    POST("/form-component/events/success") { request -> request.inertia(component = "FormComponent/Events") }
    POST("/form-component/events/errors") { request ->
        request.inertia(component = "FormComponent/Events") {
            put(key = "errors", value = mapOf("field" to "Something went wrong"))
        }
    }
    POST("/form-component/events/flash") { request ->
        request.inertiaFlash(key = "message", value = "Form was submitted")
        request.inertia(component = "FormComponent/Events")
    }
    POST("/form-component/progress") { request ->
        Thread.sleep(SLOW_SUBMIT_DELAY)
        request.inertia(component = "FormComponent/Progress")
    }
}

private fun RouterFunctionDsl.resetAttributeRoutes() {
    resetAttributePages.forEach { (path, page) ->
        val component = "FormComponent/ResetAttributes/$page"
        val failsValidation = path.startsWith("reset-on-error")
        GET("/form-component/$path") { request -> request.inertia(component = component) }
        POST("/form-component/$path") { request ->
            request.inertia(component = component) {
                if (failsValidation) put(key = "errors", value = mapOf("name" to "Some name error"))
            }
        }
    }
}

private fun RouterFunctionDsl.optimisticFormRoutes(optimisticSessions: OptimisticSessions) {
    GET("/form-component/optimistic") { request ->
        val session = optimisticSessions.of(request)
        request.inertia(component = "FormComponent/Optimistic") { put(key = "todos", value = session.todos()) }
    }
    POST("/form-component/optimistic") { request ->
        val name = request.receiveBody(Uploads.FieldsOnly).text("name")?.trim()
        Thread.sleep(SLOW_SUBMIT_DELAY)
        val session = optimisticSessions.of(request)
        val error = todoNameError(name)
        if (error == null) {
            session.addTodo(name.orEmpty())
            redirectSeeOther("/form-component/optimistic")
        } else {
            request.inertiaAt(url = "/form-component/optimistic", component = "FormComponent/Optimistic") {
                put(key = "todos", value = session.todos())
                put(key = "errors", value = mapOf("name" to error))
            }
        }
    }
}
