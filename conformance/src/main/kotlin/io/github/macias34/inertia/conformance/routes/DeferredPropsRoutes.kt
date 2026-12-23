package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.PropsBuilder
import io.github.macias34.inertia.conformance.delayWhenReloadingTheProps
import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.conformance.sendsHeader
import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import java.time.Instant

private const val SHORT_DELAY = 100L
private const val QUICK_DELAY = 250L
private const val MEDIUM_DELAY = 300L
private const val STANDARD_DELAY = 400L
private const val DELAY = 500L
private const val SLOW_DELAY = 600L
private const val SLOWEST_DELAY = 750L
private const val MANY_GROUPS_FIRST_DELAY = 3
private const val MANY_GROUPS_STEP = 100L
private const val ITEMS_PER_PAGE = 3

private val manyGroups = listOf("foo", "bar", "baz", "qux", "quux")

private data class User(val id: Int, val name: String)

private data class Results(val data: List<String>, val page: Int)

private fun text(value: String) = mapOf("text" to value)

private const val PARTIAL_DATA = "X-Inertia-Partial-Data"

fun deferredPropsRoutes(): RouterFunction<ServerResponse> = router {
    basicDeferredRoutes()
    groupedDeferredRoutes()
    reloadingDeferredRoutes()
    errorDeferredRoutes()
    backButtonDeferredRoutes()
}

private fun RouterFunctionDsl.basicDeferredRoutes() {
    GET("/deferred-props/page-1") { request ->
        request.delayWhenReloadingTheProps(DELAY)
        request.inertia(component = "DeferredProps/Page1") {
            put(key = "foo", value = deferred { text("foo value") })
            put(key = "bar", value = deferred { text("bar value") })
        }
    }
    GET("/deferred-props/page-3") { request ->
        request.delayWhenReloadingTheProps(DELAY)
        request.inertia(component = "DeferredProps/Page3") {
            put(key = "alpha", value = deferred { "alpha value" })
            put(key = "beta", value = deferred { "beta value" })
        }
    }
    GET("/deferred-props/partial-reloads") { request ->
        request.delayWhenReloadingTheProps(DELAY)
        request.inertia(component = "DeferredProps/PartialReloads") {
            put(key = "foo", value = deferred { mapOf("timestamp" to Instant.now().toString()) })
            put(key = "bar", value = deferred { mapOf("timestamp" to Instant.now().toString()) })
        }
    }
    GET("/deferred-props/with-query-params") { request ->
        val filter = request.queryText("filter")?.ifEmpty { null } ?: "none"
        request.delayWhenReloadingTheProps(DELAY)
        request.inertia(component = "DeferredProps/WithQueryParams") {
            put(key = "filter", value = filter)
            put(key = "users", value = deferred { text("users data for $filter") })
        }
    }
}

private fun RouterFunctionDsl.groupedDeferredRoutes() {
    GET("/deferred-props/with-partial-reload/{mode}") { request ->
        val mode = request.pathVariable("mode")
        val isAPartialReload = request.sendsHeader("X-Inertia-Partial-Component")
        if (isAPartialReload) Thread.sleep(DELAY)
        request.inertia(component = "DeferredProps/WithPartialReload") {
            put(key = "withOnly", value = namesFor(mode = mode, kind = "only"))
            put(key = "withExcept", value = namesFor(mode = mode, kind = "except"))
            put(key = "users", value = deferred { listOf(User(id = 1, name = "John Doe")) })
        }
    }
    GET("/deferred-props/page-2") { request ->
        val asksForQux = request.headers().firstHeader(PARTIAL_DATA)?.contains("qux") == true
        request.delayWhenReloadingTheProps(if (asksForQux) SLOWEST_DELAY else DELAY)
        request.inertia(component = "DeferredProps/Page2") {
            put(key = "baz", value = deferred { "baz value" })
            put(key = "qux", value = deferred(group = "other") { "qux value" })
        }
    }
    GET("/deferred-props/many-groups") { request ->
        val requested = request.headers().firstHeader(PARTIAL_DATA)
        val delayOfTheRequest = requested
            ?.let { (manyGroups.indexOf(it) + MANY_GROUPS_FIRST_DELAY) * MANY_GROUPS_STEP }
            ?: DELAY
        Thread.sleep(delayOfTheRequest)
        request.inertia(component = "DeferredProps/ManyGroups") {
            manyGroups.forEach { name -> put(key = name, value = deferred(group = name) { text("$name value") }) }
        }
    }
    GET("/deferred-props/instant-reload") { request ->
        val requested = request.headers().firstHeader(PARTIAL_DATA)
        if (requested == "bar") Thread.sleep(DELAY)
        request.inertia(component = "DeferredProps/InstantReload") {
            put(key = "foo", value = optional { text("foo value") })
            put(key = "bar", value = deferred { text("bar value") })
        }
    }
    GET("/deferred-props/rapid-navigation") { request -> request.renderRapidNavigation("none") }
    GET("/deferred-props/rapid-navigation/{id}") { request ->
        request.renderRapidNavigation(request.pathVariable("id"))
    }
}

private fun namesFor(mode: String, kind: String): List<String> = when (mode) {
    kind -> listOf("users")
    "$kind-other" -> listOf("other")
    else -> emptyList()
}

private fun ServerRequest.renderRapidNavigation(id: String): ServerResponse {
    delayWhenReloadingTheProps(SLOW_DELAY)
    return inertia(component = "DeferredProps/RapidNavigation") {
        put(key = "id", value = id)
        put(key = "users", value = deferred(group = "group1") { text("users data for $id") })
        put(key = "stats", value = deferred(group = "group2") { text("stats data for $id") })
        put(key = "activity", value = deferred(group = "group3") { text("activity data for $id") })
    }
}

private fun RouterFunctionDsl.reloadingDeferredRoutes() {
    GET("/deferred-props/with-reload") { request ->
        request.renderDeferredResults(component = "DeferredProps/WithReload", delayInMillis = DELAY)
    }
    GET("/deferred-props/reload-without-optional-chaining") { request ->
        request.renderDeferredResults(
            component = "DeferredProps/ReloadWithoutOptionalChaining",
            delayInMillis = MEDIUM_DELAY,
        )
    }
}

private fun ServerRequest.renderDeferredResults(component: String, delayInMillis: Long): ServerResponse {
    val page = queryText("page")?.toIntOrNull() ?: 1
    delayWhenReloadingTheProps(delayInMillis)
    return inertia(component = component) {
        put(
            key = "results",
            value = deferred {
                Results(data = (1..ITEMS_PER_PAGE).map { "Item $page-$it" }, page = page)
            },
        )
    }
}

private fun RouterFunctionDsl.errorDeferredRoutes() {
    val flashedErrors = FlashedErrors()

    GET("/deferred-props/with-errors") { request ->
        val errors = flashedErrors.take()
        request.delayWhenReloadingTheProps(QUICK_DELAY)
        request.inertia(component = "DeferredProps/WithErrors") {
            put(key = "errors", value = always(errors))
            put(key = "foo", value = deferred { text("foo value") })
        }
    }
    POST("/deferred-props/with-errors") { _ ->
        flashedErrors.flashTheNameIsRequired()
        redirectSeeOther("/deferred-props/with-errors")
    }
    GET("/deferred-props/with-rescued-errors") { request ->
        val isARetry = request.sendsHeader("X-Test-Retry")
        request.delayWhenReloadingTheProps(QUICK_DELAY)
        request.inertia(component = "DeferredProps/WithRescuedErrors") {
            put(key = "foo", value = rescuedUnlessRetried(isARetry))
        }
    }
}

private fun PropsBuilder.rescuedUnlessRetried(isARetry: Boolean) = deferred {
    if (isARetry) text("foo value") else error("The deferred prop foo failed")
}.rescue()

private fun RouterFunctionDsl.backButtonDeferredRoutes() {
    GET("/deferred-props/back-button/a") { request ->
        val asksForTheFastProp = request.headers().firstHeader(PARTIAL_DATA)?.contains("fastProp") == true
        request.delayWhenReloadingTheProps(if (asksForTheFastProp) SHORT_DELAY else SLOW_DELAY)
        request.inertia(component = "DeferredProps/BackButton/PageA") {
            put(key = "fastProp", value = deferred(group = "fast") { "Fast prop loaded" })
            put(key = "slowProp", value = deferred(group = "slow") { "Slow prop loaded" })
        }
    }
    GET("/deferred-props/back-button/b") { request ->
        request.delayWhenReloadingTheProps(STANDARD_DELAY)
        request.inertia(component = "DeferredProps/BackButton/PageB") {
            put(key = "data", value = deferred { "Page B data loaded" })
        }
    }
    GET("/deferred-props/tab-duplication") { request ->
        request.delayWhenReloadingTheProps(MEDIUM_DELAY)
        request.inertia(component = "DeferredProps/TabDuplication") {
            put(key = "message", value = deferred { "Message loaded!" })
        }
    }
}
