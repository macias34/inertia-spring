package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.RequestBody
import io.github.macias34.inertia.conformance.Uploads
import io.github.macias34.inertia.conformance.headersDump
import io.github.macias34.inertia.conformance.jsonArray
import io.github.macias34.inertia.conformance.jsonNodes
import io.github.macias34.inertia.conformance.jsonObject
import io.github.macias34.inertia.conformance.receiveBody
import io.github.macias34.inertia.conformance.receiveText
import io.github.macias34.inertia.conformance.respondJson
import io.github.macias34.inertia.conformance.sendsHeader
import io.github.macias34.inertia.conformance.sendsJsonOrUrlEncodedFields
import org.springframework.http.HttpHeaders
import org.springframework.web.servlet.function.RouterFunctionDsl
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode

private const val SLOW_UPLOAD_DELAY = 500L

private fun ArrayNode?.describedFiles(vararg properties: String): ArrayNode = jsonArray {
    this@describedFiles?.values()?.forEach { file -> add((file as ObjectNode).deepCopy().retain(*properties)) }
}

internal fun ServerRequest.respondWithReceivedBody(message: String? = null): ServerResponse {
    val body = receiveBody(Uploads.FieldsOnly)
    return respondJson(
        jsonObject {
            put("success", true)
            message?.let { put("message", it) }
            putWhenPresent(key = "received", element = body.fields)
        },
    )
}

private fun ServerRequest.respondWithUploadedFiles(): ServerResponse {
    val body = receiveBody(Uploads.FieldsAndFiles)
    val files = body.files.describedFiles("fieldname", "originalname", "mimetype", "size")
    return respondJson(
        jsonObject {
            put("success", true)
            set("files", files)
            put("fileCount", files.size())
            putWhenPresent(key = "formData", element = body.fields)
        },
    )
}

fun RouterFunctionDsl.apiUploadRoutes() {
    POST("/api/upload") { request -> request.respondWithUploadedFiles() }
    POST("/api/slow-upload") { request ->
        val body = request.receiveBody(Uploads.FieldsAndFiles)
        Thread.sleep(SLOW_UPLOAD_DELAY)
        respondJson(
            jsonObject {
                put("success", true)
                set("files", body.files.describedFiles("fieldname", "originalname", "size"))
            },
        )
    }
    POST("/api/mixed") { request -> request.respondWithUploadedFiles() }
}

fun RouterFunctionDsl.apiEchoRoutes() {
    "/api/headers" { request ->
        respondJson(
            jsonObject {
                set("headers", request.headersDump())
                put("method", request.method().name().lowercase())
            },
        )
    }
    POST("/api/raw-body") { request ->
        val requestHasABody = request.sendsHeader(HttpHeaders.CONTENT_LENGTH) ||
            request.sendsHeader(HttpHeaders.TRANSFER_ENCODING)
        val bodyIsParsedAsFields = request.sendsJsonOrUrlEncodedFields()
        val parsedBody = if (bodyIsParsedAsFields) request.receiveBody() else RequestBody(fields = null, files = null)
        val bodyIsSentRaw = requestHasABody && !bodyIsParsedAsFields
        val rawBody = if (bodyIsSentRaw) jsonNodes.stringNode(request.receiveText()) else jsonNodes.nullNode()
        respondJson(
            jsonObject {
                set("body", rawBody)
                set("form", parsedBody.fieldsOrEmpty())
                set("headers", request.headersDump())
                put("method", request.method().name().lowercase())
            },
        )
    }
    POST("/api/nested") { request -> request.respondWithReceivedBody() }
    POST("/api/transform") { request -> request.respondWithReceivedBody() }
    POST("/api/no-content") { _ -> ServerResponse.noContent().build() }
}
