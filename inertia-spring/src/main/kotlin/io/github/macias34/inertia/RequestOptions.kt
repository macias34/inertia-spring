package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest
import org.springframework.web.servlet.function.ServerRequest

internal class RequestOptions {
    var encryptsHistory: Boolean? = null
}

internal val HttpServletRequest.inertiaOptions: RequestOptions
    get() {
        val options = getAttribute(OPTIONS_ATTRIBUTE) as? RequestOptions
        return options ?: RequestOptions().also { setAttribute(OPTIONS_ATTRIBUTE, it) }
    }

public fun HttpServletRequest.inertiaEncryptHistory(enabled: Boolean = true) {
    inertiaOptions.encryptsHistory = enabled
}

public fun ServerRequest.inertiaEncryptHistory(enabled: Boolean = true) {
    servletRequest().inertiaEncryptHistory(enabled)
}

private const val OPTIONS_ATTRIBUTE = "io.github.macias34.inertia.RequestOptions"
