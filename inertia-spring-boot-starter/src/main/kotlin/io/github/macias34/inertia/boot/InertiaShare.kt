package io.github.macias34.inertia.boot

import io.github.macias34.inertia.PropsBuilder
import jakarta.servlet.http.HttpServletRequest

public fun interface InertiaShare {
    public fun PropsBuilder.share(request: HttpServletRequest)
}
