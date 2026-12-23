package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import tools.jackson.core.type.TypeReference
import tools.jackson.databind.node.ObjectNode

private val htmlInUtf8 = MediaType(MediaType.TEXT_HTML, Charsets.UTF_8)

public fun ServerRequest.inertia(
    component: String,
    status: HttpStatusCode = HttpStatus.OK,
    props: PropsBuilder.() -> Unit = {},
): ServerResponse {
    val page = servletRequest().renderPage(component = component, status = status, props = props)

    val answer = ServerResponse.status(page.status).contentType(page.contentType)
    if (page.isInertiaAnswer) answer.header(InertiaHeaders.INERTIA, "true")

    return answer.body(page.body)
}

public fun HttpServletRequest.inertia(
    component: String,
    status: HttpStatusCode = HttpStatus.OK,
    props: PropsBuilder.() -> Unit = {},
): ResponseEntity<ByteArray> {
    val page = renderPage(component = component, status = status, props = props)

    val answer = ResponseEntity.status(page.status).contentType(page.contentType)
    if (page.isInertiaAnswer) answer.header(InertiaHeaders.INERTIA, "true")

    return answer.body(page.body)
}

internal class RenderedPage(
    val status: HttpStatusCode,
    val contentType: MediaType,
    val isInertiaAnswer: Boolean,
    val body: ByteArray,
)

internal fun HttpServletRequest.renderPage(
    component: String,
    status: HttpStatusCode,
    props: PropsBuilder.() -> Unit,
): RenderedPage {
    val config = inertiaConfig
    val visit = InertiaRequest(this)
    val options = inertiaOptions
    val pageProps = PropsBuilder()
    pageProps.props()

    val resolved = PropsResolver(
        jsonMapper = config.jsonMapper,
        request = visit.propsRequestOf(component),
        clock = config.clock,
    ).resolve(
        sharedByApp = sharedByApp(config),
        sharedByCall = options.shared,
        props = pageProps.props,
    )
    val metadata = resolved.metadata
    val preservesBigIntegers = options.preservesBigIntegers ?: config.preserveBigIntegers
    val flashed = takeFlash()
    val page = PageObject(
        component = component,
        props = if (preservesBigIntegers) resolved.props.withBigIntegersMarked() else resolved.props,
        url = config.url(this),
        version = config.version(this),
        sharedProps = resolved.sharedProps,
        mergeProps = metadata.mergeProps,
        prependProps = metadata.prependProps,
        deepMergeProps = metadata.deepMergeProps,
        matchPropsOn = metadata.matchPropsOn,
        deferredProps = metadata.deferredProps,
        rescuedProps = metadata.rescuedProps,
        scrollProps = metadata.scrollProps,
        onceProps = metadata.onceProps,
        preserveBigIntegers = preservesBigIntegers,
        clearHistory = flashed.clearsHistory,
        encryptHistory = options.encryptsHistory ?: config.encryptHistory,
        flash = if (preservesBigIntegers) flashed.data.withBigIntegersMarked() else flashed.data,
        preserveFragment = flashed.preservesFragment,
    )

    rememberAsPreviousUrl(component)
    if (visit.isInertia) {
        return RenderedPage(
            status = status,
            contentType = MediaType.APPLICATION_JSON,
            isInertiaAnswer = true,
            body = page.encode().toByteArray(Charsets.UTF_8),
        )
    }

    val html = config.rootView.render(
        request = this,
        page = PageHtml(pageObject = page.encode(), serverRendered = renderedOnTheServer(page = page, config = config)),
    )
    return RenderedPage(
        status = status,
        contentType = htmlInUtf8,
        isInertiaAnswer = false,
        body = html.toByteArray(Charsets.UTF_8),
    )
}

private fun HttpServletRequest.renderedOnTheServer(page: PageObject, config: InertiaConfig): SsrResponse? {
    val gateway = config.ssr ?: return null
    val routeRendersInTheBrowser = inertiaOptions.rendersWithoutSsr

    return if (routeRendersInTheBrowser) null else gateway.dispatch(page = page.toObjectNode(), request = this)
}

private fun HttpServletRequest.sharedByApp(config: InertiaConfig): Map<String, Prop> {
    val shared = PropsBuilder()
    shared.put(key = "errors", value = validationErrors(config))
    config.share(shared, this)
    return shared.props
}

private fun HttpServletRequest.validationErrors(config: InertiaConfig): Prop {
    val errors = validationErrorsOf(
        errorBags = errorBags(),
        allErrors = config.allErrors,
        requestedBag = getHeader(InertiaHeaders.ERROR_BAG),
    )
    return eagerProp(type = object : TypeReference<ObjectNode>() {}, value = errors, loading = PropLoading.Always)
}
