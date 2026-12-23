package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import tools.jackson.databind.node.JsonNodeFactory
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
    val pageProps = PropsBuilder()
    pageProps.props()

    val page = PageObject(
        component = component,
        props = propsEveryPageHas().setAll(pageProps.props.mapValues { (_, prop) -> prop.encode(config.jsonMapper) }),
        url = config.url(this),
        version = config.version(this),
        sharedProps = propsEveryPageHas().propertyNames().toList(),
        encryptHistory = inertiaOptions.encryptsHistory ?: config.encryptHistory,
    )

    rememberAsPreviousUrl()
    if (visit.isInertia) {
        return RenderedPage(
            status = status,
            contentType = MediaType.APPLICATION_JSON,
            isInertiaAnswer = true,
            body = page.encode().toByteArray(Charsets.UTF_8),
        )
    }

    val html = config.rootView.render(request = this, page = PageHtml(page.encode()))
    return RenderedPage(
        status = status,
        contentType = htmlInUtf8,
        isInertiaAnswer = false,
        body = html.toByteArray(Charsets.UTF_8),
    )
}

private fun propsEveryPageHas(): ObjectNode = objectNodeOf(mapOf("errors" to JsonNodeFactory.instance.objectNode()))
