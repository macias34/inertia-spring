package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.RequestBody
import io.github.macias34.inertia.conformance.Uploads
import io.github.macias34.inertia.conformance.jsonArray
import io.github.macias34.inertia.conformance.jsonObject
import io.github.macias34.inertia.conformance.query
import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.receiveBody
import io.github.macias34.inertia.conformance.respondJson
import io.github.macias34.inertia.inertia
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import tools.jackson.databind.JsonNode
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode

private const val CREATED_USER_ID = 123
private const val SLOW_RESPONSE_DELAY = 2000L
private const val OPTIMISTIC_TODO_DELAY = 500L
private const val LIFECYCLE_DELAY = 100L

private val dataItems = listOf("apple", "banana", "cherry")

internal fun ObjectNode.putWhenPresent(key: String, element: JsonNode?) {
    if (element != null) set(key, element)
}

private fun ObjectNode.putUser(body: RequestBody) {
    putObject("user").apply {
        putWhenPresent(key = "name", element = body.field("name"))
        putWhenPresent(key = "email", element = body.field("email"))
    }
}

private fun ServerRequest.respondWithChangedUser(): ServerResponse {
    val body = receiveBody(Uploads.FieldsOnly)
    return respondJson(
        jsonObject {
            put("success", true)
            put("id", pathVariable("id").toIntOrNull())
            putUser(body)
        },
    )
}

private val nameIsRequired = listOf("The name field is required.")
private val emailMustBeValid = listOf("The email field must be a valid email address.")

fun apiRoutes(): RouterFunction<ServerResponse> = router {
    GET("/use-http") { request -> request.inertia(component = "UseHttp/Index") }
    userApiRoutes()
    userChangeApiRoutes()
    validationApiRoutes()
    timedApiRoutes()
    apiUploadRoutes()
    apiEchoRoutes()
}

private fun RouterFunctionDsl.userApiRoutes() {
    GET("/api/data") { request ->
        respondJson(
            jsonObject {
                set("items", jsonArray { dataItems.forEach { add(it) } })
                put("total", dataItems.size)
                put("query", request.queryText("query")?.ifEmpty { null })
            },
        )
    }
    POST("/api/users") { request ->
        val body = request.receiveBody(Uploads.FieldsOnly)
        respondJson(
            jsonObject {
                put("success", true)
                put("id", CREATED_USER_ID)
                putUser(body)
            },
        )
    }
}

private fun RouterFunctionDsl.validationApiRoutes() {
    POST("/api/validate") { request ->
        val body = request.receiveBody(Uploads.FieldsOnly)
        val nameIsMissing = body.text("name").isNullOrBlank()
        val emailIsInvalid = body.text("email")?.contains('@') != true
        val errors = buildMap {
            if (nameIsMissing) put(key = "name", value = nameIsRequired)
            if (emailIsInvalid) put(key = "email", value = emailMustBeValid)
        }
        if (errors.isEmpty()) {
            respondJson(jsonObject { put("success", true) })
        } else {
            respondJson(json = errorsJson(errors), status = HttpStatus.UNPROCESSABLE_CONTENT)
        }
    }
    POST("/api/validate-multiple") { _ ->
        val errors = mapOf(
            "name" to listOf("The name field is required.", "The name must be at least 3 characters."),
            "email" to listOf("The email field is required.", "The email must be a valid email address."),
        )
        respondJson(json = errorsJson(errors), status = HttpStatus.UNPROCESSABLE_CONTENT)
    }
    POST("/api/lifecycle-error") { _ ->
        Thread.sleep(LIFECYCLE_DELAY)
        respondJson(
            json = errorsJson(mapOf("field" to listOf("Validation error for lifecycle test"))),
            status = HttpStatus.UNPROCESSABLE_CONTENT,
        )
    }
    POST("/api/error") { _ ->
        respondJson(
            json = jsonObject { put("message", "Internal server error") },
            status = HttpStatus.INTERNAL_SERVER_ERROR,
        )
    }
}

private fun RouterFunctionDsl.userChangeApiRoutes() {
    (method(HttpMethod.QUERY) and "/api/users/search") { request ->
        val body = request.receiveBody()
        respondJson(
            jsonObject {
                put("method", request.method().name())
                putWhenPresent(key = "name", element = body.field("name"))
                set("query", request.query())
            },
        )
    }
    DELETE("/api/users/{id}") { request ->
        respondJson(
            jsonObject {
                put("success", true)
                put("deleted", request.pathVariable("id").toIntOrNull())
            },
        )
    }
    PUT("/api/users/{id}") { request -> request.respondWithChangedUser() }
    PATCH("/api/users/{id}") { request -> request.respondWithChangedUser() }
}

private fun RouterFunctionDsl.timedApiRoutes() {
    GET("/api/slow") { _ ->
        Thread.sleep(SLOW_RESPONSE_DELAY)
        respondJson(jsonObject { put("result", "slow response") })
    }
    GET("/api/delayed") { request ->
        Thread.sleep((request.queryText("delay")?.toLongOrNull() ?: 0).coerceAtLeast(0))
        respondJson(jsonObject { putWhenPresent(key = "result", element = request.query()["name"]) })
    }
    POST("/api/optimistic-todo") { request ->
        val name = request.receiveBody(Uploads.FieldsOnly).text("name")?.trim()
        Thread.sleep(OPTIMISTIC_TODO_DELAY)
        if (name.isNullOrEmpty()) {
            respondJson(
                json = jsonObject { putObject("errors").put("name", "The name field is required.") },
                status = HttpStatus.UNPROCESSABLE_CONTENT,
            )
        } else {
            respondJson(
                jsonObject {
                    put("success", true)
                    put("id", System.currentTimeMillis())
                    put("name", name)
                },
            )
        }
    }
    POST("/api/lifecycle") { request ->
        Thread.sleep(LIFECYCLE_DELAY)
        request.respondWithReceivedBody(message = "Lifecycle test complete")
    }
}

private fun errorsJson(errors: Map<String, List<String>>): ObjectNode = jsonObject {
    set("errors", jsonObject { errors.forEach { (field, messages) -> set(field, messages.toJsonArray()) } })
}

private fun List<String>.toJsonArray(): ArrayNode = jsonArray { this@toJsonArray.forEach { add(it) } }
