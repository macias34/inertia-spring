package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest
import org.springframework.web.servlet.function.ServerRequest

internal class RequestOptions {
    val shared: MutableList<Pair<String, Prop>> = mutableListOf()
    var encryptsHistory: Boolean? = null
    var preservesBigIntegers: Boolean? = null
    var rendersWithoutSsr: Boolean = false
}

internal val HttpServletRequest.inertiaOptions: RequestOptions
    get() {
        val options = getAttribute(OPTIONS_ATTRIBUTE) as? RequestOptions
        return options ?: RequestOptions().also { setAttribute(OPTIONS_ATTRIBUTE, it) }
    }

public fun HttpServletRequest.inertiaShare(block: PropsBuilder.() -> Unit) {
    val shared = PropsBuilder()
    shared.block()
    inertiaOptions.shared += shared.props.toList()
}

public fun ServerRequest.inertiaShare(block: PropsBuilder.() -> Unit) {
    servletRequest().inertiaShare(block)
}

public fun HttpServletRequest.inertiaEncryptHistory(enabled: Boolean = true) {
    inertiaOptions.encryptsHistory = enabled
}

public fun ServerRequest.inertiaEncryptHistory(enabled: Boolean = true) {
    servletRequest().inertiaEncryptHistory(enabled)
}

public fun HttpServletRequest.inertiaPreserveBigIntegers(enabled: Boolean = true) {
    inertiaOptions.preservesBigIntegers = enabled
}

public fun ServerRequest.inertiaPreserveBigIntegers(enabled: Boolean = true) {
    servletRequest().inertiaPreserveBigIntegers(enabled)
}

private const val OPTIONS_ATTRIBUTE = "io.github.macias34.inertia.RequestOptions"
