package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse

public fun HttpServletRequest.inertiaLocation(url: String): ResponseEntity<Void> {
    val isInertiaVisit = InertiaRequest(this).isInertia

    return if (isInertiaVisit) {
        ResponseEntity.status(HttpStatus.CONFLICT).header(InertiaHeaders.LOCATION, url).build()
    } else {
        ResponseEntity.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, url).build()
    }
}

public fun ServerRequest.inertiaLocation(url: String): ServerResponse =
    servletRequest().inertiaLocation(url).asServerResponse()

public fun HttpServletRequest.redirectBack(): ResponseEntity<Void> =
    ResponseEntity.status(HttpStatus.SEE_OTHER).header(HttpHeaders.LOCATION, backUrl()).build()

public fun ServerRequest.redirectBack(): ServerResponse = servletRequest().redirectBack().asServerResponse()

internal fun HttpServletRequest.backUrl(): String = InertiaRequest(this).refererOnThisSite ?: previousUrl() ?: "/"

private fun ResponseEntity<Void>.asServerResponse(): ServerResponse =
    ServerResponse.status(statusCode).headers { answerHeaders -> answerHeaders.addAll(headers) }.build()
