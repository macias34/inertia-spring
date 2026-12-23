package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.redirectSeeOther
import io.github.macias34.inertia.inertia
import io.github.macias34.inertia.inertiaPreserveFragment
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

fun preserveFragmentRoutes(): RouterFunction<ServerResponse> = router {
    GET("/preserve-fragment/redirect") { _ -> redirectSeeOther("/preserve-fragment/target") }
    GET("/preserve-fragment/target") { request ->
        request.inertiaPreserveFragment()
        request.inertia(component = "PreserveFragment/Target")
    }
}
