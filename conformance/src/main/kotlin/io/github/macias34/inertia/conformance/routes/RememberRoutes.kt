package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private data class RememberedUser(val id: Int, val name: String, val email: String)

private val rememberedUsers = listOf(
    RememberedUser(id = 1, name = "User One", email = "user1@example.com"),
    RememberedUser(id = 2, name = "User Two", email = "user2@example.com"),
    RememberedUser(id = 3, name = "User Three", email = "user3@example.com"),
)

val nameAndHandleErrors = mapOf("name" to "Some name error", "handle" to "The Handle was invalid")

fun rememberRoutes(): RouterFunction<ServerResponse> = router {
    POST("/remember/form-helper/default") { request ->
        request.inertia(component = "Remember/FormHelper/Default") { put(key = "errors", value = nameAndHandleErrors) }
    }
    POST("/remember/form-helper/remember") { request ->
        request.inertia(component = "Remember/FormHelper/Remember") {
            put(key = "errors", value = nameAndHandleErrors)
        }
    }
    GET("/remember/users") { request ->
        request.inertia(component = "FormHelper/RememberIndex") { put(key = "users", value = rememberedUsers) }
    }
    GET("/remember/users/{id}/edit") { request ->
        val user = rememberedUsers.find { it.id.toString() == request.pathVariable("id") }
        request.inertia(component = "FormHelper/RememberEdit") { user?.let { put(key = "user", value = it) } }
    }
}
