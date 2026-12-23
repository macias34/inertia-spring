package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.query
import io.github.macias34.inertia.conformance.renderWithPlainTitle
import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import java.util.UUID

private val initialServerHead = listOf(
    "<title>Server Head Initial</title>",
    """<meta name="description" content="Initial server head description">""",
)

private val overriddenServerHead = listOf(
    "<title>Server Head Initial</title>",
    """<meta data-inertia="description" name="description" content="Server default">""",
)

fun headRoutes(): RouterFunction<ServerResponse> = router {
    GET("/head/plain-title") { request -> request.renderWithPlainTitle(component = "Head/Dataset") }
    GET("/server-head") { request ->
        val pageOverridesTheHead = request.query().has("override")
        request.inertia(component = "ServerHead") {
            put(key = "foo", value = "foo ${UUID.randomUUID()}")
            put(key = "next", value = "/server-head/keyed")
            put(key = "head", value = if (pageOverridesTheHead) overriddenServerHead else initialServerHead)
        }
    }
    GET("/server-head/keyed") { request ->
        request.inertia(component = "ServerHead") {
            put(key = "next", value = "/server-head/keyed/next")
            put(
                key = "head",
                value = listOf(
                    """<title data-inertia="title">Keyed Head A</title>""",
                    """<meta data-inertia="description" name="description" content="Keyed description A">""",
                    """<link data-inertia="canonical" rel="canonical" href="https://example.com/a">""",
                ),
            )
        }
    }
    GET("/server-head/keyed/next") { request ->
        request.inertia(component = "ServerHead") {
            put(key = "next", value = "/server-head/keyed")
            put(
                key = "head",
                value = listOf(
                    """<title data-inertia="title">Keyed Head B</title>""",
                    """<meta data-inertia="robots" name="robots" content="noindex">""",
                    """<meta data-inertia="description" name="description" content="Keyed description B">""",
                    """<link data-inertia="canonical" rel="canonical" href="https://example.com/b">""",
                ),
            )
        }
    }
    GET("/server-head/custom-prop") { request ->
        request.inertia(component = "ServerHead") {
            put(key = "next", value = "/server-head")
            put(
                key = "metaTags",
                value = listOf(
                    "<title>Custom Prop Head</title>",
                    """<meta name="description" content="Custom prop description">""",
                ),
            )
        }
    }
    GET("/head/title-callback") { request ->
        request.inertia(component = "Head/TitleCallback") { put(key = "titleSuffix", value = "Account") }
    }
    GET("/head/reactive") { request ->
        request.inertia(component = "Head/Reactive") { put(key = "titleSuffix", value = "Dashboard") }
    }
}
