package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.PropsBuilder
import io.github.macias34.inertia.conformance.UsersPagination
import io.github.macias34.inertia.conformance.absoluteUrl
import io.github.macias34.inertia.conformance.delayWhenReloadingTheProps
import io.github.macias34.inertia.conformance.inertiaAt
import io.github.macias34.inertia.conformance.pageNumber
import io.github.macias34.inertia.conformance.paginateUsers
import io.github.macias34.inertia.conformance.queryText
import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.conformance.reloadsTheProps
import io.github.macias34.inertia.conformance.userNames
import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private const val RELOAD_DELAY = 250L
private const val SLOW_RELOAD_DELAY = 1000L
private const val SLOW_SORT_DELAY = 500L
private const val PER_PAGE = 15
private const val DEFAULT_TOTAL = 40
private const val SMALL_PER_PAGE = 5
private const val GRID_PER_PAGE = 60
private const val TABLE_PER_PAGE = 250
private const val SECOND_CONTAINER_TOTAL = 60

private class InfiniteScrollPage(
    val path: String,
    val component: String,
    val total: Int = DEFAULT_TOTAL,
    val orderByDesc: Boolean = false,
    val perPage: Int = PER_PAGE,
)

private val infiniteScrollPages = listOf(
    InfiniteScrollPage(path = "/infinite-scroll-with-link", component = "InfiniteScroll/InfiniteScrollWithLink"),
    InfiniteScrollPage(path = "/infinite-scroll/manual", component = "InfiniteScroll/Manual"),
    InfiniteScrollPage(path = "/infinite-scroll/manual-after", component = "InfiniteScroll/ManualAfter", total = 60),
    InfiniteScrollPage(
        path = "/infinite-scroll/remember-state",
        component = "InfiniteScroll/RememberState",
        total = 60,
    ),
    InfiniteScrollPage(path = "/infinite-scroll/toggles", component = "InfiniteScroll/Toggles"),
    InfiniteScrollPage(path = "/infinite-scroll/unmount-race", component = "InfiniteScroll/UnmountRace"),
    InfiniteScrollPage(
        path = "/infinite-scroll/unmount-after-mutation",
        component = "InfiniteScroll/UnmountAfterMutation",
    ),
    InfiniteScrollPage(path = "/infinite-scroll/trigger-both", component = "InfiniteScroll/TriggerBoth"),
    InfiniteScrollPage(path = "/infinite-scroll/trigger-end-buffer", component = "InfiniteScroll/TriggerEndBuffer"),
    InfiniteScrollPage(path = "/infinite-scroll/trigger-start-buffer", component = "InfiniteScroll/TriggerStartBuffer"),
    InfiniteScrollPage(path = "/infinite-scroll/reverse", component = "InfiniteScroll/Reverse", orderByDesc = true),
    InfiniteScrollPage(
        path = "/infinite-scroll/reverse-short-content",
        component = "InfiniteScroll/ReverseShortContent",
        orderByDesc = true,
        perPage = SMALL_PER_PAGE,
    ),
    InfiniteScrollPage(
        path = "/infinite-scroll/reverse-pinned-to-bottom",
        component = "InfiniteScroll/ReversePinnedToBottom",
        orderByDesc = true,
        perPage = SMALL_PER_PAGE,
    ),
    InfiniteScrollPage(
        path = "/infinite-scroll/manual-reverse",
        component = "InfiniteScroll/ManualReverse",
        orderByDesc = true,
    ),
    InfiniteScrollPage(path = "/infinite-scroll/update-query-string", component = "InfiniteScroll/UpdateQueryString"),
    InfiniteScrollPage(path = "/infinite-scroll/custom-element", component = "InfiniteScroll/CustomElement"),
    InfiniteScrollPage(path = "/infinite-scroll/preserve-url", component = "InfiniteScroll/PreserveUrl"),
    InfiniteScrollPage(path = "/infinite-scroll/scroll-container", component = "InfiniteScroll/ScrollContainer"),
    InfiniteScrollPage(
        path = "/infinite-scroll/grid",
        component = "InfiniteScroll/Grid",
        total = 240,
        perPage = GRID_PER_PAGE,
    ),
    InfiniteScrollPage(
        path = "/infinite-scroll/data-table",
        component = "InfiniteScroll/DataTable",
        total = 1000,
        perPage = TABLE_PER_PAGE,
    ),
    InfiniteScrollPage(path = "/infinite-scroll/horizontal-scroll", component = "InfiniteScroll/HorizontalScroll"),
    InfiniteScrollPage(path = "/infinite-scroll/overflow-x", component = "InfiniteScroll/OverflowX", total = 150),
    InfiniteScrollPage(path = "/infinite-scroll/empty", component = "InfiniteScroll/Empty", total = 0),
    InfiniteScrollPage(path = "/infinite-scroll/custom-triggers-ref", component = "InfiniteScroll/CustomTriggersRef"),
    InfiniteScrollPage(
        path = "/infinite-scroll/custom-triggers-selector",
        component = "InfiniteScroll/CustomTriggersSelector",
    ),
    InfiniteScrollPage(
        path = "/infinite-scroll/custom-triggers-ref-object",
        component = "InfiniteScroll/CustomTriggersRefObject",
    ),
    InfiniteScrollPage(path = "/infinite-scroll/programmatic-ref", component = "InfiniteScroll/ProgrammaticRef"),
    InfiniteScrollPage(
        path = "/infinite-scroll/short-content",
        component = "InfiniteScroll/ShortContent",
        total = 100,
        perPage = SMALL_PER_PAGE,
    ),
    InfiniteScrollPage(
        path = "/infinite-scroll/invisible-first-child",
        component = "InfiniteScroll/InvisibleFirstChild",
    ),
)

private fun ServerRequest.renderInfiniteScroll(component: String, props: PropsBuilder.() -> Unit = {}): ServerResponse {
    val asksForAnAbsolutePageUrl = !queryText("absolutePageUrl").isNullOrEmpty()
    return if (asksForAnAbsolutePageUrl) {
        inertiaAt(url = absoluteUrl(), component = component, props = props)
    } else {
        inertia(component = component, props = props)
    }
}

private fun ServerRequest.paginate(page: InfiniteScrollPage): UsersPagination = paginateUsers(
    page = pageNumber(),
    perPage = page.perPage,
    total = page.total,
    orderByDesc = page.orderByDesc,
)

fun infiniteScrollRoutes(): RouterFunction<ServerResponse> = router {
    GET("/infinite-scroll") { request -> request.renderInfiniteScroll(component = "InfiniteScroll/Links") }
    infiniteScrollPages.forEach { page ->
        GET(page.path) { request ->
            request.delayWhenReloadingTheProps(RELOAD_DELAY)
            val pagination = request.paginate(page)
            request.renderInfiniteScroll(component = page.component) {
                put(key = "users", value = scroll(value = pagination.users, metadata = pagination.scroll))
            }
        }
    }
    navigationInfiniteScrollRoutes()
    dualContainerRoutes()
    filteringInfiniteScrollRoutes()
    loadingInfiniteScrollRoutes()
}

private fun RouterFunctionDsl.navigationInfiniteScrollRoutes() {
    GET("/infinite-scroll/navigate-away") { request ->
        val sortsDescending = request.queryText("order") == "desc"
        val reloads = request.reloadsTheProps()
        when {
            reloads -> Thread.sleep(SLOW_RELOAD_DELAY)
            sortsDescending -> Thread.sleep(SLOW_SORT_DELAY)
        }
        val pagination = paginateUsers(page = request.pageNumber(), orderByDesc = sortsDescending)
        request.renderInfiniteScroll(component = "InfiniteScroll/NavigateAway") {
            put(key = "users", value = scroll(value = pagination.users, metadata = pagination.scroll))
        }
    }
    GET("/infinite-scroll/navigate-away/slow-article") { request ->
        Thread.sleep(SLOW_SORT_DELAY)
        request.inertia(component = "Article")
    }
    GET("/infinite-scroll/reload-unrelated") { request ->
        request.delayWhenReloadingTheProps(RELOAD_DELAY)
        val pagination = paginateUsers(page = request.pageNumber())
        request.renderInfiniteScroll(component = "InfiniteScroll/ReloadUnrelated") {
            put(key = "time", value = System.currentTimeMillis())
            put(key = "users", value = scroll(value = pagination.users, metadata = pagination.scroll))
        }
    }
}

private fun RouterFunctionDsl.dualContainerRoutes() {
    mapOf(
        "/infinite-scroll/dual-containers" to "InfiniteScroll/DualContainers",
        "/infinite-scroll/dual-sibling" to "InfiniteScroll/DualSibling",
    ).forEach { (path, component) ->
        GET(path) { request ->
            request.delayWhenReloadingTheProps(RELOAD_DELAY)
            val users1 = paginateUsers(page = request.pageNumber("users1"), pageName = "users1")
            val users2 = paginateUsers(
                page = request.pageNumber("users2"),
                total = SECOND_CONTAINER_TOTAL,
                pageName = "users2",
            )
            request.renderInfiniteScroll(component = component) {
                put(key = "users1", value = scroll(value = users1.users, metadata = users1.scroll))
                put(key = "users2", value = scroll(value = users2.users, metadata = users2.scroll))
            }
        }
    }
}

private fun matchingNames(search: String, filter: String): List<String> {
    val searched = if (search.isEmpty()) userNames else userNames.filter { it.lowercase().contains(search.lowercase()) }
    return when (filter) {
        "a-m" -> searched.filter { it.lowercase() >= "a" && it.lowercase() <= "m" }
        "n-z" -> searched.filter { it.lowercase() >= "n" && it.lowercase() <= "z" }
        else -> searched
    }
}

private fun ServerRequest.paginateNames(names: List<String>): UsersPagination {
    val page = pageNumber()
    val pagination = paginateUsers(page = page, perPage = PER_PAGE, total = names.size)
    val namesOnThePage = if (page > 1) names.drop((page - 1) * PER_PAGE).take(PER_PAGE) else names
    return UsersPagination(users = pagination.users.withNames(namesOnThePage), scroll = pagination.scroll)
}

private fun RouterFunctionDsl.filteringInfiniteScrollRoutes() {
    GET("/infinite-scroll/filtering/{preserveState}") { request ->
        val filter = request.queryText("filter").orEmpty()
        val search = request.queryText("search").orEmpty()
        val names = matchingNames(search = search, filter = filter)
        request.delayWhenReloadingTheProps(RELOAD_DELAY)
        val pagination = request.paginateNames(names)
        request.renderInfiniteScroll(component = "InfiniteScroll/Filtering") {
            put(key = "users", value = scroll(value = pagination.users, metadata = pagination.scroll))
            put(key = "filter", value = filter)
            put(key = "search", value = search)
            put(key = "preserveState", value = request.pathVariable("preserveState") == "preserve-state")
        }
    }
    GET("/infinite-scroll/filtering-reset") { request ->
        val search = request.queryText("search").orEmpty()
        val names = matchingNames(search = search, filter = "")
        request.delayWhenReloadingTheProps(RELOAD_DELAY)
        val pagination = request.paginateNames(names)
        request.renderInfiniteScroll(component = "InfiniteScroll/FilteringReset") {
            put(key = "users", value = scroll(value = pagination.users, metadata = pagination.scroll))
            put(key = "search", value = search)
        }
    }
    GET("/infinite-scroll/filtering-manual") { request ->
        val search = request.queryText("search").orEmpty()
        val names = matchingNames(search = search, filter = "")
        request.delayWhenReloadingTheProps(RELOAD_DELAY)
        val pagination = request.paginateNames(names)
        request.renderInfiniteScroll(component = "InfiniteScroll/FilteringManual") {
            put(key = "users", value = scroll(value = pagination.users, metadata = pagination.scroll))
            put(key = "search", value = search)
            put(key = "preserveState", value = true)
        }
    }
}

private fun RouterFunctionDsl.loadingInfiniteScrollRoutes() {
    val flashedErrors = FlashedErrors()

    GET("/infinite-scroll/deferred") { request ->
        request.delayWhenReloadingTheProps(RELOAD_DELAY)
        val pagination = paginateUsers(page = request.pageNumber())
        request.renderInfiniteScroll(component = "InfiniteScroll/Deferred") {
            put(key = "users", value = scroll(value = deferred { pagination.users }, metadata = pagination.scroll))
        }
    }
    GET("/infinite-scroll/optional-when-visible") { request ->
        request.delayWhenReloadingTheProps(RELOAD_DELAY)
        val pagination = paginateUsers(page = request.pageNumber())
        request.renderInfiniteScroll(component = "InfiniteScroll/OptionalWhenVisible") {
            put(key = "users", value = scroll(value = optional { pagination.users }, metadata = pagination.scroll))
        }
    }
    GET("/infinite-scroll/preserve-errors") { request ->
        val errors = flashedErrors.take()
        request.delayWhenReloadingTheProps(RELOAD_DELAY)
        val pagination = paginateUsers(page = request.pageNumber())
        request.renderInfiniteScroll(component = "InfiniteScroll/PreserveErrors") {
            put(key = "users", value = scroll(value = pagination.users, metadata = pagination.scroll))
            put(key = "errors", value = always(errors))
        }
    }
    POST("/infinite-scroll/preserve-errors") { _ ->
        flashedErrors.flashTheNameIsRequired()
        redirectSeeOther("/infinite-scroll/preserve-errors")
    }
}
