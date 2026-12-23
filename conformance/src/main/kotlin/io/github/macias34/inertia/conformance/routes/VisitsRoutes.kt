package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.delayWhenReloadingTheProps
import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.conformance.reloadsTheProps
import io.github.macias34.inertia.conformance.sendsHeader
import io.github.macias34.inertia.inertia
import io.github.macias34.inertia.inertiaClearHistory
import io.github.macias34.inertia.inertiaEncryptHistory
import io.github.macias34.inertia.inertiaLocation
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import java.time.Instant

private const val SLOW_VISIT_DELAY = 1000L
private const val PROXY_RELOAD_DELAY = 250L
private const val SITE_COUNT = 5
private const val DEPLOYMENT_ID_STEP = 10

private val deploymentStatuses = listOf("pending", "running", "success", "failed", "canceled")

private data class SiteDeployment(val id: Int, val statuses: List<String>)

private data class Site(val id: Int, val latestDeployment: SiteDeployment)

private fun deployedSites() = (1..SITE_COUNT).map { id ->
    Site(
        id = id,
        latestDeployment = SiteDeployment(
            id = id * DEPLOYMENT_ID_STEP,
            statuses = listOf(deploymentStatuses[id % deploymentStatuses.size]),
        ),
    )
}

fun visitsRoutes(): RouterFunction<ServerResponse> = router {
    GET("/visits/partial-reloads") { request -> request.renderPartialReloads("Visits/PartialReloads") }
    "/visits/preserve-state-page-two" { request -> request.renderWithQueryFoo("Visits/PreserveState") }
    "/visits/preserve-scroll-page-two" { request -> request.renderWithQueryFoo("Visits/PreserveScroll") }
    "/visits/preserve-scroll-false-page-two" { request -> request.renderWithQueryFoo("Visits/PreserveScrollFalse") }
    POST("/visits/events-errors") { request ->
        request.inertia(component = "Visits/Events") { put(key = "errors", value = mapOf("foo" to "bar")) }
    }
    GET("/visits/headers/version") { request -> request.inertia(component = "Visits/Headers") }
    GET("/visits/after-error/{page}") { request -> request.inertia(component = "Visits/AfterError") }
    interruptedVisitRoutes()
    GET("/visits/proxy") { request ->
        request.delayWhenReloadingTheProps(PROXY_RELOAD_DELAY)
        request.inertia(component = "Visits/Proxy") {
            put(key = "foo", value = Instant.now().toString())
            put(key = "sites", value = deferred { deployedSites() })
        }
    }
    POST("/visits/proxy") { _ -> redirectSeeOther("/visits/proxy") }
    GET("/visits/reload-on-mount") { request ->
        val reloadsTheProps = request.reloadsTheProps()
        request.inertia(component = "Visits/ReloadOnMount") {
            put(key = "name", value = if (reloadsTheProps) "mounted!" else "not mounted!")
        }
    }
    GET("/visits/async-location-visit") { request ->
        val simulatesAManualLocation = request.sendsHeader("X-Simulate-Manual-Location")
        if (simulatesAManualLocation) {
            request.inertiaLocation("/dump/get")
        } else {
            request.inertia(component = "Visits/AsyncLocationVisit")
        }
    }
}

private fun RouterFunctionDsl.interruptedVisitRoutes() {
    GET("/visits/interrupted-visit") { request ->
        request.inertia(component = "Visits/InterruptedVisit") {
            put(key = "user", value = "John")
            put(key = "status", value = "No comments yet")
        }
    }
    POST("/visits/interrupted-visit") { request ->
        request.inertia(component = "Visits/InterruptedVisit") {
            put(key = "user", value = "John")
            put(key = "status", value = "Comment posted")
        }
    }
    GET("/visits/interrupted-visit/held") { request -> request.inertia(component = "Visits/InterruptedVisitHeld") }
    GET("/visits/interrupted-visit/prefetched") { request ->
        request.inertia(component = "Visits/InterruptedVisitHeld")
    }
    GET("/visits/interrupted-visit/encrypted") { request ->
        request.inertiaEncryptHistory()
        request.inertia(component = "Visits/InterruptedVisit") {
            put(key = "user", value = "John")
            put(key = "status", value = "Encrypted page")
        }
    }
    GET("/visits/interrupted-visit/clear-history") { request ->
        request.inertiaClearHistory()
        request.inertia(component = "Visits/InterruptedVisitHeld")
    }
    GET("/visits/interrupted-visit/home") { request -> request.inertia(component = "Home") }
    GET("/visits/interrupted-visit/slow") { request ->
        Thread.sleep(SLOW_VISIT_DELAY)
        request.inertia(component = "Visits/InterruptedVisit") {
            put(key = "user", value = "John")
            put(key = "status", value = "Opened the slow page")
        }
    }
    GET("/visits/interrupted-visit/deferred") { request ->
        request.inertia(component = "Visits/InterruptedVisitHeld") {
            put(key = "comments", value = deferred { "Comments loaded" })
        }
    }
}
