package io.github.macias34.inertia.conformance.routes

import com.fasterxml.jackson.annotation.JsonProperty
import org.springframework.web.servlet.function.ServerRequest
import java.util.concurrent.ConcurrentHashMap

private const val MINIMUM_TODO_LENGTH = 3
private const val FIRST_NEW_TODO_ID = 3

data class Todo(val id: Int, val name: String, val done: Boolean)

data class Contact(val id: Int, val name: String, @get:JsonProperty("is_favorite") val isFavorite: Boolean)

private fun defaultTodos() = listOf(
    Todo(id = 1, name = "Learn Inertia.js", done = true),
    Todo(id = 2, name = "Build something awesome", done = false),
)

private fun defaultContacts() = listOf(
    Contact(id = 1, name = "John", isFavorite = false),
    Contact(id = 2, name = "Jane", isFavorite = false),
    Contact(id = 3, name = "Bob", isFavorite = false),
)

fun todoNameError(name: String?): String? = when {
    name.isNullOrEmpty() -> "The name field is required."
    name.length < MINIMUM_TODO_LENGTH -> "The name must be at least 3 characters."
    else -> null
}

class OptimisticSession {
    private var nextTodoId = FIRST_NEW_TODO_ID
    private var todos = defaultTodos()
    private var contacts: List<Contact>? = null
    var likes = 0
        private set
    val foo = "bar"

    @Synchronized
    fun todos(): List<Todo> = todos

    @Synchronized
    fun addTodo(name: String) {
        todos = todos + Todo(id = nextTodoId++, name = name, done = false)
    }

    @Synchronized
    fun markTodo(id: Int?, done: Boolean) {
        todos = todos.map { if (it.id == id) Todo(id = it.id, name = it.name, done = done) else it }
    }

    @Synchronized
    fun removeTodo(id: Int?) {
        todos = todos.filterNot { it.id == id }
    }

    @Synchronized
    fun clearTodos() {
        nextTodoId = FIRST_NEW_TODO_ID
        todos = defaultTodos()
    }

    @Synchronized
    fun like() {
        likes += 1
    }

    @Synchronized
    fun resetLikes() {
        likes = 0
    }

    @Synchronized
    fun contacts(): List<Contact> = contacts ?: defaultContacts().also { contacts = it }

    @Synchronized
    fun toggleFavorite(id: Int?) {
        contacts = contacts().map {
            if (it.id == id) Contact(id = it.id, name = it.name, isFavorite = !it.isFavorite) else it
        }
    }

    @Synchronized
    fun resetContacts() {
        contacts = defaultContacts()
    }
}

class OptimisticSessions {
    private val sessions = ConcurrentHashMap<String, OptimisticSession>()

    fun of(request: ServerRequest): OptimisticSession {
        val sessionId = request.cookies().getFirst("optimistic-session")?.value ?: "default"
        return sessions.computeIfAbsent(sessionId) { OptimisticSession() }
    }
}
