package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.inertiaAt
import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.receiveBody
import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.conformance.respondText
import io.github.macias34.inertia.conformance.textOrNull
import io.github.macias34.inertia.inertia
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private const val SLOW_WRITE_DELAY = 500L

private fun ServerRequest.delayFromQuery(default: Long = 0): Long =
    (queryText("delay")?.toLongOrNull() ?: default).coerceAtLeast(0)

private fun ServerRequest.renderOptimistic(session: OptimisticSession): ServerResponse =
    inertia(component = "Optimistic") {
        put(key = "todos", value = session.todos())
        put(key = "likes", value = session.likes)
        put(key = "foo", value = session.foo)
    }

fun optimisticRoutes(optimisticSessions: OptimisticSessions): RouterFunction<ServerResponse> = router {
    GET("/optimistic") { request -> request.renderOptimistic(optimisticSessions.of(request)) }
    optimisticTodoRoutes(optimisticSessions)
    optimisticLikeRoutes(optimisticSessions)
    optimisticRollbackRoutes(optimisticSessions)
}

private fun RouterFunctionDsl.optimisticTodoRoutes(optimisticSessions: OptimisticSessions) {
    POST("/optimistic/todos") { request ->
        val name = request.receiveBody().text("name")?.trim()
        Thread.sleep(SLOW_WRITE_DELAY)
        val session = optimisticSessions.of(request)
        val error = todoNameError(name)
        if (error == null) {
            session.addTodo(name.orEmpty())
            redirectSeeOther("/optimistic")
        } else {
            request.inertiaAt(url = "/optimistic", component = "Optimistic") {
                put(key = "todos", value = session.todos())
                put(key = "errors", value = mapOf("name" to error))
                put(key = "serverTimestamp", value = System.currentTimeMillis())
            }
        }
    }
    PATCH("/optimistic/todos/{id}") { request ->
        val done = request.receiveBody().field("done").textOrNull()
        Thread.sleep(SLOW_WRITE_DELAY)
        if (done != null) {
            val isDone = done == "true"
            optimisticSessions.of(request).markTodo(id = request.pathVariable("id").toIntOrNull(), done = isDone)
        }
        redirectSeeOther("/optimistic")
    }
    DELETE("/optimistic/todos/{id}") { request ->
        Thread.sleep(SLOW_WRITE_DELAY)
        optimisticSessions.of(request).removeTodo(request.pathVariable("id").toIntOrNull())
        redirectSeeOther("/optimistic")
    }
    POST("/optimistic/clear") { request ->
        optimisticSessions.of(request).clearTodos()
        redirectSeeOther("/optimistic")
    }
    POST("/optimistic/server-error") { _ ->
        Thread.sleep(SLOW_WRITE_DELAY)
        respondText(
            text = "Internal Server Error",
            contentType = MediaType.TEXT_HTML,
            status = HttpStatus.INTERNAL_SERVER_ERROR,
        )
    }
}

private fun RouterFunctionDsl.optimisticLikeRoutes(optimisticSessions: OptimisticSessions) {
    POST("/optimistic/like") { request ->
        Thread.sleep(request.delayFromQuery())
        optimisticSessions.of(request).like()
        redirectSeeOther("/optimistic")
    }
    POST("/optimistic/like-controlled") { request ->
        val session = optimisticSessions.of(request)
        Thread.sleep(request.delayFromQuery())
        request.inertiaAt(url = "/optimistic", component = "Optimistic") {
            put(key = "todos", value = session.todos())
            put(key = "likes", value = request.queryText("likes")?.toIntOrNull() ?: 0)
            put(key = "foo", value = request.queryText("foo")?.ifEmpty { null } ?: session.foo)
        }
    }
    POST("/optimistic/like-error") { request ->
        val session = optimisticSessions.of(request)
        Thread.sleep(request.delayFromQuery())
        request.inertiaAt(url = "/optimistic", component = "Optimistic") {
            put(key = "todos", value = session.todos())
            put(key = "likes", value = session.likes)
            put(key = "foo", value = session.foo)
            put(key = "errors", value = mapOf("likes" to "Something went wrong"))
        }
    }
    POST("/optimistic") { request ->
        Thread.sleep(request.delayFromQuery())
        optimisticSessions.of(request).like()
        redirectSeeOther("/optimistic")
    }
    POST("/optimistic/like-and-redirect") { request ->
        Thread.sleep(request.delayFromQuery())
        optimisticSessions.of(request).like()
        redirectSeeOther("/dump/get")
    }
    POST("/optimistic/reset-likes") { request ->
        optimisticSessions.of(request).resetLikes()
        redirectSeeOther("/optimistic")
    }
}

private const val DEFAULT_ROLLBACK_DELAY = 500L

private fun RouterFunctionDsl.optimisticRollbackRoutes(optimisticSessions: OptimisticSessions) {
    GET("/optimistic/rollback") { request ->
        val contacts = optimisticSessions.of(request).contacts()
        request.inertia(component = "Optimistic/Rollback") { put(key = "contacts", value = contacts) }
    }
    POST("/optimistic/rollback/toggle/{id}") { request ->
        val session = optimisticSessions.of(request)
        val id = request.pathVariable("id").toIntOrNull()
        val hold = request.queryText("hold")?.toLongOrNull() ?: 0
        val holdsTheResponse = hold > 0
        val simulatesAnError = request.queryText("error") == "1"
        when {
            holdsTheResponse -> {
                session.toggleFavorite(id)
                val contacts = session.contacts()
                Thread.sleep(hold)
                request.inertiaAt(url = "/optimistic/rollback", component = "Optimistic/Rollback") {
                    put(key = "contacts", value = contacts)
                }
            }

            simulatesAnError -> {
                Thread.sleep(request.delayFromQuery(DEFAULT_ROLLBACK_DELAY))
                request.inertiaAt(url = "/optimistic/rollback", component = "Optimistic/Rollback") {
                    put(key = "contacts", value = session.contacts())
                    put(key = "errors", value = mapOf("toggle" to "Something went wrong"))
                }
            }

            else -> {
                Thread.sleep(request.delayFromQuery(DEFAULT_ROLLBACK_DELAY))
                session.toggleFavorite(id)
                redirectSeeOther("/optimistic/rollback")
            }
        }
    }
    POST("/optimistic/rollback/reset") { request ->
        optimisticSessions.of(request).resetContacts()
        redirectSeeOther("/optimistic/rollback")
    }
}
