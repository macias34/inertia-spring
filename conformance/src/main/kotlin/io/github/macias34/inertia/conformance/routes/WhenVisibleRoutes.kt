package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.delayWhenReloadingTheProps
import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.conformance.reloadsTheProps
import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private const val SHORT_DELAY = 100L
private const val QUICK_DELAY = 250L
private const val LONG_DELAY = 500L

private fun text(value: String) = mapOf("text" to value)

fun whenVisibleRoutes(): RouterFunction<ServerResponse> = router {
    GET("/when-visible") { request ->
        val pageWasCounted = request.queryText("count") != null
        val answersSlowly = request.reloadsTheProps() || pageWasCounted
        if (answersSlowly) Thread.sleep(QUICK_DELAY)
        request.inertia(component = "WhenVisible")
    }
    optionalPropRoutes()
    mergeParamsRoutes()
    preserveErrorsRoutes()
}

private fun RouterFunctionDsl.optionalPropRoutes() {
    GET("/when-visible-reload") { request ->
        request.delayWhenReloadingTheProps(QUICK_DELAY)
        request.inertia(component = "WhenVisibleReload") {
            put(key = "lazyData", value = optional { text("This is lazy loaded data!") })
        }
    }
    GET("/when-visible-array-reload") { request ->
        request.delayWhenReloadingTheProps(QUICK_DELAY)
        request.inertia(component = "WhenVisibleArrayReload") {
            put(key = "firstData", value = optional { text("First lazy data loaded!") })
            put(key = "secondData", value = optional { text("Second lazy data loaded!") })
        }
    }
    GET("/when-visible-back-button") { request ->
        request.delayWhenReloadingTheProps(QUICK_DELAY)
        request.inertia(component = "WhenVisibleBackButton") {
            put(key = "lazyData", value = optional { text("This is lazy loaded data!") })
        }
    }
    GET("/when-visible-fetching") { request ->
        request.delayWhenReloadingTheProps(LONG_DELAY)
        request.inertia(component = "WhenVisibleFetching") {
            put(key = "lazyData", value = optional { text("Lazy data loaded!") })
        }
    }
}

private fun RouterFunctionDsl.mergeParamsRoutes() {
    GET("/when-visible-merge-params") { request ->
        val extra = request.queryText("extra")
        val page = request.queryText("page")
        request.delayWhenReloadingTheProps(SHORT_DELAY)
        request.inertia(component = "WhenVisibleMergeParams") {
            put(key = "dataOnlyProp", value = optional { text("Data only success!") })
            put(key = "mergedProp", value = optional { text("Merged success! extra=$extra") })
            put(key = "mergedWithCallbackProp", value = optional { text("Merged with callback success! page=$page") })
        }
    }
    GET("/when-visible-params-update") { request ->
        val paramValue = request.queryText("paramValue")
        request.delayWhenReloadingTheProps(SHORT_DELAY)
        request.inertia(component = "WhenVisibleParamsUpdate") {
            put(key = "lazyData", value = optional { text("Loaded with paramValue=$paramValue") })
        }
    }
}

private fun RouterFunctionDsl.preserveErrorsRoutes() {
    val flashedErrors = FlashedErrors()

    GET("/when-visible/preserve-errors") { request ->
        val errors = flashedErrors.take()
        request.delayWhenReloadingTheProps(SHORT_DELAY)
        request.inertia(component = "WhenVisiblePreserveErrors") {
            put(key = "errors", value = always(errors))
            put(key = "foo", value = optional { "foo value" })
        }
    }
    POST("/when-visible/preserve-errors") { _ ->
        flashedErrors.flashTheNameIsRequired()
        redirectSeeOther("/when-visible/preserve-errors")
    }
}
