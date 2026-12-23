package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private data class Tag(val id: Int, val name: String)

private data class AgedUser(val name: String, val age: Int)

private data class Label(val label: String)

private data class Profile(val name: String, val avatar: Label)

private const val JOHNS_AGE = 30
private const val ITEM_COUNT = 5

fun clientSideVisitRoutes(): RouterFunction<ServerResponse> = router {
    GET("/client-side-visit") { request ->
        request.inertia(component = "ClientSideVisit/Page1") {
            put(key = "foo", value = "foo from server")
            put(key = "bar", value = "bar from server")
        }
    }
    POST("/client-side-visit") { request ->
        request.inertia(component = "ClientSideVisit/Page1") {
            put(key = "foo", value = "foo from server")
            put(key = "bar", value = "bar from server")
            put(key = "errors", value = mapOf("foo" to "The foo field is required."))
        }
    }
    GET("/client-side-visit/props") { request ->
        request.inertia(component = "ClientSideVisit/Props") {
            put(key = "items", value = listOf("item1", "item2"))
            put(key = "tags", value = listOf(Tag(id = 1, name = "tag1"), Tag(id = 2, name = "tag2")))
            put(key = "user", value = AgedUser(name = "John Doe", age = JOHNS_AGE))
            put(key = "count", value = ITEM_COUNT)
            put(key = "singleValue", value = "hello")
        }
    }
    GET("/client-side-visit/replace-prop-rerender") { request ->
        request.inertia(component = "ClientSideVisit/ReplacePropRerender") {
            put(key = "user", value = mapOf("name" to "John Doe"))
            put(key = "other", value = Label("untouched"))
            put(key = "profile", value = Profile(name = "John Doe", avatar = Label("avatar.png")))
        }
    }
    GET("/client-side-visit/sequential") { request ->
        request.inertia(component = "ClientSideVisit/Sequential") {
            put(key = "foo", value = "foo")
            put(key = "bar", value = "bar")
        }
    }
}
