package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.paginateUsers
import io.github.macias34.inertia.conformance.renderSsr
import io.github.macias34.inertia.conformance.renderSsrAuto
import io.github.macias34.inertia.conformance.sendsHeader
import io.github.macias34.inertia.inertiaPreserveBigIntegers
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private const val COUNT = 42
private const val AUTO_COUNT = 100
private const val BIG_INTEGER = 900_719_925_474_099_988L
private const val SMALL_INTEGER = 2L
private const val RELOAD_DELAY = 500L
private const val TEXT_REPEATS = 25_000
private const val USERS_PER_PAGE = 15
private const val USERS = 40

fun ssrRoutes(): RouterFunction<ServerResponse> = router {
    ssrPageRoutes()
    ssrHeadAndLayoutRoutes()
    ssrAutoRoutes()
}

private fun RouterFunctionDsl.ssrPageRoutes() {
    GET("/ssr/page1") { request ->
        request.renderSsr(component = "SSR/Page1") {
            put(key = "user", value = mapOf("name" to "John Doe", "email" to "john@example.com"))
            put(key = "items", value = listOf("Item 1", "Item 2", "Item 3"))
            put(key = "count", value = COUNT)
        }
    }
    GET("/ssr/page2") { request ->
        request.renderSsr(component = "SSR/Page2") { put(key = "navigatedTo", value = true) }
    }
    GET("/ssr/bigint") { request ->
        request.inertiaPreserveBigIntegers()
        request.renderSsr(component = "SSR/BigInt") {
            put(key = "big", value = BIG_INTEGER)
            put(key = "nested", value = mapOf("deep" to listOf(BIG_INTEGER, SMALL_INTEGER)))
        }
    }
    GET("/ssr/when-mounted") { request -> request.renderSsr(component = "SSR/WhenMounted") }
    GET("/ssr/use-prop") { request ->
        val reloadsTheProps = request.sendsHeader("X-Inertia-Partial-Component")
        if (reloadsTheProps) Thread.sleep(RELOAD_DELAY)
        request.renderSsr(component = "SSR/UseProp") { put(key = "orders", value = deferred { "orders-loaded" }) }
    }
    GET("/ssr/page-with-script-element") { request ->
        request.renderSsr(component = "SSR/PageWithScriptElement") {
            put(key = "message", value = "Hello from script element! Escape </script> and <!--<script>.")
        }
    }
    GET("/ssr/multibyte-body") { request ->
        request.renderSsr(component = "SSR/MultiByteBody") {
            put(key = "text", value = "日本語のテスト".repeat(TEXT_REPEATS))
        }
    }
    GET("/ssr/infinite-scroll") { request ->
        val pagination = paginateUsers(page = 1, perPage = USERS_PER_PAGE, total = USERS)
        request.renderSsr(component = "SSR/InfiniteScroll") {
            put(key = "users", value = scroll(value = pagination.users, metadata = pagination.scroll))
        }
    }
}

private fun RouterFunctionDsl.ssrHeadAndLayoutRoutes() {
    GET("/ssr/layout-props-a") { request -> request.renderSsr(component = "SSR/LayoutPropsA") }
    GET("/ssr/layout-props-b") { request -> request.renderSsr(component = "SSR/LayoutPropsB") }
    GET("/ssr/layout-props-callback") { request ->
        request.renderSsr(component = "SSR/LayoutPropsCallback") { put(key = "pageTitle", value = "Callback Title") }
    }
    GET("/ssr/head-title") { request ->
        request.renderSsr(component = "SSR/HeadTitle") { put(key = "titleSuffix", value = "From Props") }
    }
    GET("/ssr/head-with-xss-title") { request ->
        request.renderSsr(component = "SSR/HeadWithXssTitle") {
            put(key = "title", value = "Safe Title\n</title><script>alert('xss')</script>")
        }
    }
    GET("/ssr/server-head") { request ->
        request.renderSsr(component = "SSR/ServerHead") {
            put(
                key = "head",
                value = listOf(
                    """<title data-inertia="title">Server Head SSR</title>""",
                    """<meta data-inertia="description" name="description" content="Rendered on the server">""",
                    """<link data-inertia="canonical" rel="canonical" href="https://example.com/ssr">""",
                ),
            )
        }
    }
}

private fun RouterFunctionDsl.ssrAutoRoutes() {
    GET("/ssr-auto/page1") { request ->
        request.renderSsrAuto(component = "SSR/Page1") {
            put(key = "user", value = mapOf("name" to "Auto User", "email" to "auto@example.com"))
            put(key = "items", value = listOf("Auto 1", "Auto 2", "Auto 3"))
            put(key = "count", value = AUTO_COUNT)
        }
    }
    GET("/ssr-auto/page2") { request ->
        request.renderSsrAuto(component = "SSR/Page2") { put(key = "navigatedTo", value = true) }
    }
    GET("/ssr-auto/with-app") { request ->
        request.renderSsrAuto(component = "SSR/WithApp") { put(key = "locale", value = "en-CA") }
    }
    GET("/ssr-auto/async") { request -> request.renderSsrAuto(component = "SSR/Async") }
}
