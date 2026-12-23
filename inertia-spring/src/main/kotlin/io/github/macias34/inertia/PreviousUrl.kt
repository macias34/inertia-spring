package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpMethod

internal const val PREVIOUS_URL: String = "_previous.url"

internal fun HttpServletRequest.previousUrl(): String? = getSession(false)?.getAttribute(PREVIOUS_URL) as? String

internal fun HttpServletRequest.rememberAsPreviousUrl(component: String) {
    val session = getSession(false) ?: return
    val visit = InertiaRequest(this)
    val isAGet = method == HttpMethod.GET.name()
    val isAPageToComeBackTo = isAGet && !visit.isPrefetch
    val loadsAWholePage = !visit.isInertia && !visit.isXmlHttpRequest
    val reloadsPartsOfThisPage = visit.reloadsPartially(component)
    val visitsAPageOverXhr = visit.isInertia && visit.isXmlHttpRequest && !reloadsPartsOfThisPage
    val visitOverXhrIsRemembered = inertiaConfig.storePreviousUrl && visitsAPageOverXhr

    val remembersIt = isAPageToComeBackTo && (loadsAWholePage || visitOverXhrIsRemembered)
    if (remembersIt) session.setAttribute(PREVIOUS_URL, visit.fullUrl)
}
