package io.github.macias34.inertia.conformance

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.Part
import org.springframework.http.MediaType
import org.springframework.web.servlet.function.ServerRequest
import tools.jackson.databind.JsonNode
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode

private const val QUERY_DEPTH = 5
private const val QUERY_ARRAY_LIMIT = 20
private const val BODY_DEPTH = 32
private const val BODY_ARRAY_LIMIT = 100

private val queryParser = QueryStringParser(depth = QUERY_DEPTH, arrayLimit = { QUERY_ARRAY_LIMIT })
private val urlEncodedBodyParser =
    QueryStringParser(depth = BODY_DEPTH, arrayLimit = { maxOf(a = BODY_ARRAY_LIMIT, b = it) })

enum class Uploads { Ignored, FieldsOnly, FieldsAndFiles }

class RequestBody(val fields: JsonNode?, val files: ArrayNode?) {
    fun field(name: String): JsonNode? = (fields as? ObjectNode)?.get(name)

    fun text(name: String): String? = field(name).textOrNull()

    fun fieldsOrEmpty(): JsonNode = fields ?: jsonObject()
}

fun HttpServletRequest.query(): ObjectNode = queryParser.parse(queryString.orEmpty()).toJson()

fun ServerRequest.query(): ObjectNode = servletRequest().query()

fun ServerRequest.headersDump(): ObjectNode {
    val request = servletRequest()
    val names = request.headerNames.toList().distinctBy { it.lowercase() }
    return jsonObject {
        names.forEach { name ->
            val isTheCookieHeader = name.equals(other = "cookie", ignoreCase = true)
            val separator = if (isTheCookieHeader) "; " else ", "
            put(name.lowercase(), request.getHeaders(name).toList().joinToString(separator))
        }
    }
}

private fun ServerRequest.sends(type: MediaType): Boolean =
    headers().contentType().map { it.equalsTypeAndSubtype(type) }.orElse(false)

fun ServerRequest.sendsJsonOrUrlEncodedFields(): Boolean =
    sends(MediaType.APPLICATION_JSON) || sends(MediaType.APPLICATION_FORM_URLENCODED)

fun ServerRequest.receiveBody(uploads: Uploads = Uploads.Ignored): RequestBody {
    val isMultipartUpload = sends(MediaType.MULTIPART_FORM_DATA) && uploads != Uploads.Ignored
    return when {
        sends(MediaType.APPLICATION_JSON) -> RequestBody(fields = receiveJson(), files = null)

        sends(MediaType.APPLICATION_FORM_URLENCODED) -> RequestBody(
            fields = urlEncodedBodyParser.parse(receiveText()).toJson(),
            files = null,
        )

        isMultipartUpload -> receiveMultipartBody(uploads)

        else -> RequestBody(fields = null, files = null)
    }
}

fun ServerRequest.receiveText(): String {
    val charset = headers().contentType().orElse(null)?.charset ?: Charsets.UTF_8
    return servletRequest().inputStream.readAllBytes().toString(charset)
}

private fun ServerRequest.receiveJson(): JsonNode? = receiveText().ifBlank { null }?.let(::parseJson)

private fun ServerRequest.receiveMultipartBody(uploads: Uploads): RequestBody {
    val fields = MultipartFieldParser()
    val files = mutableListOf<ObjectNode>()
    servletRequest().parts.forEach { part ->
        val isAFile = part.submittedFileName != null
        if (isAFile) {
            files += uploadedFile(part)
        } else {
            fields.append(name = part.name.orEmpty(), value = part.text())
        }
    }
    val acceptsFiles = uploads == Uploads.FieldsAndFiles
    check(acceptsFiles || files.isEmpty()) { "Unexpected field: a file was sent to a route that takes no files" }
    return RequestBody(fields = fields.fields.toJson(), files = if (acceptsFiles) jsonArray { addAll(files) } else null)
}

private fun Part.text(): String {
    val charset = contentType?.let { MediaType.parseMediaType(it).charset } ?: Charsets.UTF_8
    return inputStream.use { it.readAllBytes() }.toString(charset)
}

private fun uploadedFile(part: Part): ObjectNode {
    val bytes = part.inputStream.use { it.readAllBytes() }
    return jsonObject {
        put("fieldname", part.name.orEmpty())
        put("originalname", part.submittedFileName.orEmpty())
        put("encoding", part.getHeader("Content-Transfer-Encoding") ?: "7bit")
        put("mimetype", part.contentType ?: "application/octet-stream")
        putObject("buffer").apply {
            put("type", "Buffer")
            set("data", jsonArray { bytes.forEach { add(it.toUByte().toInt()) } })
        }
        put("size", bytes.size)
    }
}
