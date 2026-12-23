package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.Prop
import io.github.macias34.inertia.PropsBuilder
import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.reloadsTheProp
import io.github.macias34.inertia.inertia
import io.github.macias34.inertia.inertiaShare
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import kotlin.time.Duration.Companion.seconds

private const val DEFERRED_LOAD_DELAY = 250L
private const val SLOW_DEFERRED_LOAD_DELAY = 1000L
private const val SLOW_INSTANT_PAGE_DELAY = 500L
private const val MERGED_ITEM_COUNT = 3
private val FOO_TIME_TO_LIVE = 2.seconds

private fun now(): Long = System.currentTimeMillis()

private fun ServerRequest.page(): String = pathVariable("page")

fun oncePropsRoutes(): RouterFunction<ServerResponse> = router {
    listOf("a", "b", "d", "e").forEach { page ->
        GET("/once-props/page-$page") { request ->
            request.inertia(component = "OnceProps/Page${page.uppercase()}") {
                put(key = "foo", value = once { "foo-$page-${now()}" })
                put(key = "bar", value = "bar-$page")
            }
        }
    }
    GET("/once-props/partial-reload/{page}") { request ->
        val page = request.page()
        request.inertia(component = "OnceProps/PartialReload${page.uppercase()}") {
            put(key = "foo", value = once { "foo-$page-${now()}" })
            put(key = "bar", value = once { "bar-$page-${now()}" })
        }
    }
    GET("/once-props/client-side-visit") { request ->
        request.inertia(component = "OnceProps/ClientSideVisit") {
            put(key = "foo", value = once { "foo-initial" })
            put(key = "bar", value = "bar-initial")
        }
    }
    deferredOncePropsRoutes()
    onceModifierRoutes()
    instantOncePropsRoutes()
}

private fun RouterFunctionDsl.deferredOncePropsRoutes() {
    GET("/once-props/deferred/{page}") { request ->
        val page = request.page()
        if (request.reloadsTheProp("foo")) Thread.sleep(DEFERRED_LOAD_DELAY)
        request.inertia(component = "OnceProps/DeferredPage${page.uppercase()}") {
            put(key = "foo", value = deferred { mapOf("text" to "foo-$page-${now()}") }.once())
            put(key = "bar", value = "bar-$page")
        }
    }
    GET("/once-props/slow-deferred/{page}") { request ->
        val page = request.page()
        if (request.reloadsTheProp("foo")) Thread.sleep(SLOW_DEFERRED_LOAD_DELAY)
        request.inertia(component = "OnceProps/SlowDeferredPage${page.uppercase()}") {
            put(key = "foo", value = deferred { "foo-$page-${now()}" }.once())
            put(key = "bar", value = once { "bar-$page-${now()}" })
        }
    }
}

private fun RouterFunctionDsl.onceModifierRoutes() {
    GET("/once-props/ttl/{page}") { request ->
        val page = request.page()
        request.inertia(component = "OnceProps/TtlPage${page.uppercase()}") {
            put(key = "foo", value = once { "foo-$page-${now()}" }.expiresIn(FOO_TIME_TO_LIVE))
            put(key = "bar", value = "bar-$page")
        }
    }
    GET("/once-props/optional/{page}") { request ->
        val page = request.page()
        request.inertia(component = "OnceProps/OptionalPage${page.uppercase()}") {
            put(key = "foo", value = optional { "foo-$page-${now()}" }.once())
            put(key = "bar", value = "bar-$page")
        }
    }
    GET("/once-props/merge/{page}") { request ->
        val page = request.page()
        request.inertia(component = "OnceProps/MergePage${page.uppercase()}") {
            put(key = "items", value = once { List(MERGED_ITEM_COUNT) { page } }.merge())
            put(key = "bar", value = "bar-$page")
        }
    }
    GET("/once-props/custom-key/{page}") { request ->
        val page = request.page()
        val propName = if (page == "a") "userPermissions" else "permissions"
        request.inertia(component = "OnceProps/CustomKeyPage${page.uppercase()}") {
            put(key = propName, value = once { "perms-$page-${now()}" }.onceKey("user-permissions"))
            put(key = "bar", value = "bar-$page")
        }
    }
}

private fun RouterFunctionDsl.instantOncePropsRoutes() {
    GET("/once-props/instant/{page}") { request ->
        val page = request.page()
        val defersFoo = request.queryText("deferred") == "1"
        val sharesFoo = request.queryText("shared") == "1"
        val isTheSlowPage = page == "b" && !request.reloadsTheProp("foo")
        if (isTheSlowPage) Thread.sleep(SLOW_INSTANT_PAGE_DELAY)

        if (sharesFoo) {
            request.inertiaShare {
                put(key = "foo", value = fooOfTheInstantPage(page = page, defersFoo = defersFoo))
            }
        }
        request.inertia(component = "OnceProps/InstantPage${page.uppercase()}") {
            if (!sharesFoo) put(key = "foo", value = fooOfTheInstantPage(page = page, defersFoo = defersFoo))
            put(key = "bar", value = "bar-$page")
        }
    }
}

private fun PropsBuilder.fooOfTheInstantPage(page: String, defersFoo: Boolean): Prop =
    if (defersFoo) deferred { "foo-$page-${now()}" }.once() else once { "foo-$page-${now()}" }
