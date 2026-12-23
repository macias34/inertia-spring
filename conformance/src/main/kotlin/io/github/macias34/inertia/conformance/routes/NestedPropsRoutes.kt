package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.delayWhenReloadingTheProps
import io.github.macias34.inertia.conformance.pageNumber
import io.github.macias34.inertia.conformance.sendsHeader
import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private const val WHEN_VISIBLE_DELAY = 250L
private const val DEFERRED_LOAD_DELAY = 300L
private const val VISITORS = 1250
private const val POSTS_PER_PAGE = 3
private const val ITEMS_PER_PAGE = 2

private val notifications = listOf("Notification 1", "Notification 2", "Notification 3")

private data class Post(val id: Int, val title: String)

private data class Item(val id: Int, val name: String)

private fun postsOnPage(page: Int): List<Post> = (1..POSTS_PER_PAGE).map { index ->
    val id = index + (page - 1) * POSTS_PER_PAGE
    Post(id = id, title = "Post $id")
}

private fun itemsOnPage(page: Int): List<Item> = (1..ITEMS_PER_PAGE).map { index ->
    val id = index + (page - 1) * ITEMS_PER_PAGE
    Item(id = id, name = "Item $id")
}

private fun notificationsOrFailure(retries: Boolean): List<String> =
    if (retries) notifications else error("The notifications could not be loaded")

fun nestedPropsRoutes(): RouterFunction<ServerResponse> = router {
    nestedLoadingRoutes()
    nestedRescueRoutes()
    nestedMergeRoutes()
    nestedDotNotationRoutes()
}

private fun RouterFunctionDsl.nestedLoadingRoutes() {
    GET("/nested-props/when-visible") { request ->
        request.delayWhenReloadingTheProps(WHEN_VISIBLE_DELAY)
        request.inertia(component = "NestedProps/WhenVisible") {
            put(key = "stats", value = props { put(key = "visitors", value = optional { VISITORS }) })
        }
    }
    GET("/nested-props/deferred") { request ->
        request.delayWhenReloadingTheProps(DEFERRED_LOAD_DELAY)
        request.inertia(component = "NestedProps/Deferred") {
            put(
                key = "auth",
                value = props {
                    put(key = "user", value = "John Doe")
                    put(key = "notifications", value = deferred { notifications })
                },
            )
        }
    }
    GET("/nested-props/deferred-with-siblings") { request ->
        request.delayWhenReloadingTheProps(DEFERRED_LOAD_DELAY)
        request.inertia(component = "NestedProps/DeferredWithSiblings") {
            put(
                key = "auth",
                value = props {
                    put(key = "user", value = mapOf("name" to "John Doe", "email" to "john@example.com"))
                    put(key = "token", value = "abc-123")
                    put(
                        key = "notifications",
                        value = deferred {
                            listOf("You have a new follower", "Your post was liked")
                        },
                    )
                    put(key = "roles", value = deferred { listOf("admin", "editor") })
                },
            )
        }
    }
    GET("/nested-props/once") { request ->
        request.inertia(component = "NestedProps/Once") {
            put(
                key = "config",
                value = props {
                    put(key = "locale", value = once { "en-${System.currentTimeMillis()}" })
                    put(key = "timezone", value = "UTC")
                },
            )
        }
    }
}

private fun RouterFunctionDsl.nestedRescueRoutes() {
    GET("/nested-props/rescued-deferred") { request ->
        val retries = request.sendsHeader("X-Test-Retry")
        request.delayWhenReloadingTheProps(DEFERRED_LOAD_DELAY)
        request.inertia(component = "NestedProps/RescuedDeferred") {
            put(
                key = "auth",
                value = props {
                    put(key = "user", value = "John Doe")
                    put(key = "notifications", value = deferred { notificationsOrFailure(retries) }.rescue())
                },
            )
        }
    }
    GET("/nested-props/rescued-deferred-except") { request ->
        val retries = request.sendsHeader("X-Test-Retry")
        val reloadsSomeProps = request.sendsHeader("X-Inertia-Partial-Data") ||
            request.sendsHeader("X-Inertia-Partial-Except")
        if (reloadsSomeProps) Thread.sleep(DEFERRED_LOAD_DELAY)
        request.inertia(component = "NestedProps/RescuedDeferredExcept") {
            put(
                key = "auth",
                value = props {
                    put(key = "user", value = "John Doe")
                    put(key = "token", value = if (retries) "rotated-token-456" else "secret-token-123")
                    put(key = "notifications", value = deferred { notificationsOrFailure(retries) }.rescue())
                },
            )
            put(key = "status", value = if (retries) "refreshed" else "pending")
        }
    }
}

private fun RouterFunctionDsl.nestedMergeRoutes() {
    GET("/nested-props/merge") { request ->
        val page = request.pageNumber()
        request.inertia(component = "NestedProps/Merge") {
            put(
                key = "feed",
                value = props {
                    put(key = "posts", value = merge(postsOnPage(page)))
                    put(key = "meta", value = mapOf("page" to page))
                },
            )
        }
    }
    GET("/nested-props/prepend") { request ->
        val page = request.pageNumber()
        request.inertia(component = "NestedProps/Prepend") {
            put(
                key = "feed",
                value = props {
                    put(key = "posts", value = merge(postsOnPage(page).reversed()).prepend())
                    put(key = "meta", value = mapOf("page" to page))
                },
            )
        }
    }
    GET("/nested-props/deep-merge") { request ->
        val page = request.pageNumber()
        request.inertia(component = "NestedProps/DeepMerge") {
            put(
                key = "data",
                value = deepMerge(
                    props {
                        put(key = "items", value = itemsOnPage(page))
                        put(key = "label", value = "Page $page")
                    },
                ),
            )
        }
    }
}

private fun RouterFunctionDsl.nestedDotNotationRoutes() {
    GET("/nested-props/shared-dot-props") { request ->
        request.inertia(component = "NestedProps/SharedDotProps") {
            put(
                key = "auth",
                value = props {
                    put(
                        key = "user",
                        value = props {
                            put(key = "name", value = "John Doe")
                            put(key = "email", value = "john@example.com")
                            put(key = "permissions", value = listOf("edit-posts", "delete-posts", "create-posts"))
                        },
                    )
                },
            )
        }
    }
    GET("/nested-props/except-dot-props") { request ->
        request.inertia(component = "NestedProps/ExceptDotProps") {
            put(
                key = "auth",
                value = props {
                    put(key = "user", value = "John Doe")
                    put(key = "token", value = "secret-token-123")
                    put(key = "sessionId", value = "sess-abc-456")
                },
            )
        }
    }
}
