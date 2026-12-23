package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.inertiaOnVersion
import io.github.macias34.inertia.conformance.jsonObject
import io.github.macias34.inertia.conformance.respondJson
import io.github.macias34.inertia.inertia
import io.github.macias34.inertia.inertiaClearHistory
import io.github.macias34.inertia.inertiaEncryptHistory
import org.springframework.http.CacheControl
import org.springframework.web.servlet.function.EntityResponse
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import java.util.UUID

private const val SLOW_PREFETCH_DELAY = 500L
private const val MEGABYTE = 1024 * 1024
private const val QUOTA_PAGE_SIZE = 8 * MEGABYTE
private const val QUOTA_PAGE_SHORTFALL = 2137
private const val LAST_FULL_QUOTA_PAGE = 7
private const val DEFERRED_QUOTA_SIZE = 16 * MEGABYTE

private val encryptedHistoryPages = setOf("3", "5")

private fun ServerResponse.neverStored(): ServerResponse {
    val page = this as EntityResponse<*>
    return ServerResponse.from(page).cacheControl(CacheControl.noStore()).body(checkNotNull(page.entity()))
}

fun historyRoutes(deployment: Deployment): RouterFunction<ServerResponse> = router {
    GET("/history/{pageNumber}") { request ->
        val pageNumber = request.pathVariable("pageNumber")
        request.inertiaEncryptHistory(enabled = pageNumber in encryptedHistoryPages)
        if (pageNumber == "4") request.inertiaClearHistory()
        request.inertia(component = "History/Page") {
            put(key = "pageNumber", value = pageNumber)
            put(key = "multiByte", value = if (pageNumber == "5") "😃" else "n/a")
        }
    }
    GET("/history/held-deferred/{page}") { request ->
        val page = request.pathVariable("page")
        request.inertia(component = "History/HeldDeferred") {
            put(key = "page", value = page)
            if (page == "post") put(key = "comments", value = deferred { "Comments loaded" })
        }
    }
    GET("/history/prefetch/{page}") { request ->
        val page = request.pathVariable("page")
        if (page == "reports") Thread.sleep(SLOW_PREFETCH_DELAY)
        request.inertiaEncryptHistory()
        if (page == "signed-out") request.inertiaClearHistory()
        request.inertia(component = "History/Prefetch") {
            put(key = "page", value = page)
            put(key = "loadedAt", value = System.currentTimeMillis())
        }
    }
    GET("/history/version/{pageNumber}") { request ->
        val pageNumber = request.pathVariable("pageNumber")
        val version = if (pageNumber == "1") "version-1" else "version-2"
        request.inertiaOnVersion(version = version, component = "History/Version") {
            put(key = "pageNumber", value = pageNumber)
        }
    }
    encryptedHistoryRoutes()
    historyVersionReloadRoutes(deployment)
    historyQuotaRoutes()
}

private fun RouterFunctionDsl.encryptedHistoryRoutes() {
    GET("/encrypted-history/public") { request ->
        request.inertiaEncryptHistory()
        request.inertia(component = "EncryptedHistory/Page") { put(key = "title", value = "Public page") }
    }
    GET("/encrypted-history/private") { request ->
        request.inertiaEncryptHistory()
        request.inertia(component = "EncryptedHistory/Page") {
            put(key = "title", value = "Private page")
            put(key = "token", value = UUID.randomUUID().toString())
        }
    }
    GET("/encrypted-history/logout") { request ->
        request.inertiaClearHistory()
        request.inertia(component = "EncryptedHistory/Page") { put(key = "title", value = "Logged out") }
    }
}

private fun RouterFunctionDsl.historyVersionReloadRoutes(deployment: Deployment) {
    GET("/history-version-reload/deploy/{deploy}") { request ->
        deployment.deploy(request.pathVariable("deploy"))
        respondJson(jsonObject { put("deploy", deployment.number) })
    }
    GET("/history-version-reload") { request ->
        request.inertia(component = "HistoryVersionReload") { put(key = "deploy", value = deployment.number) }
            .neverStored()
    }
}

private fun RouterFunctionDsl.historyQuotaRoutes() {
    GET("/history-quota/deferred") { request ->
        request.inertia(component = "HistoryQuota/Deferred") {
            put(key = "largeData", value = deferred { "x".repeat(DEFERRED_QUOTA_SIZE) })
        }
    }
    GET("/history-quota/{pageNumber}") { request ->
        val pageNumber = request.pathVariable("pageNumber").toIntOrNull()
        val isAFullQuotaPage = pageNumber != null && pageNumber <= LAST_FULL_QUOTA_PAGE
        val size = if (isAFullQuotaPage) QUOTA_PAGE_SIZE else QUOTA_PAGE_SIZE - QUOTA_PAGE_SHORTFALL
        request.inertia(component = "HistoryQuota/Page") {
            put(key = "pageNumber", value = pageNumber)
            put(key = "largeData", value = "x".repeat(size))
        }
    }
}
