package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.componentFromPath
import io.github.macias34.inertia.inertia
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

private val layoutPropsPagesWithoutProps = listOf(
    "/layout-props/callback-static",
    "/layout-props/static-object",
    "/layout-props/callback-function-prop",
    "/layout-props/callback-all-function-props",
    "/layout-props/callback-component-prop",
)

fun layoutRoutes(): RouterFunction<ServerResponse> = router {
    listOf("/persistent-layouts/shorthand/simple/page-a", "/persistent-layouts/shorthand/nested/page-a").forEach {
        GET(it) { request ->
            request.inertia(component = request.componentFromPath()) {
                put(key = "foo", value = "bar")
                put(key = "baz", value = "example")
            }
        }
    }
    GET("/default-layout") { request -> request.inertia(component = "DefaultLayout/Index") }
    listOf("/layout-props/callback", "/layout-props/callback-default").forEach {
        GET(it) { request ->
            request.inertia(component = request.componentFromPath()) { put(key = "userName", value = "Jane") }
        }
    }
    layoutPropsPagesWithoutProps.forEach {
        GET(it) { request -> request.inertia(component = request.componentFromPath()) }
    }
}
