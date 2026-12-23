package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest
import org.springframework.web.servlet.support.RequestContextUtils
import tools.jackson.core.JacksonException
import tools.jackson.core.type.TypeReference
import tools.jackson.databind.JsonNode
import tools.jackson.databind.node.JsonNodeFactory
import tools.jackson.databind.node.ObjectNode

internal const val DEFAULT_ERROR_BAG = "default"

internal fun validationErrorsOf(
    errorBags: Map<String, Map<String, List<String>>>,
    allErrors: Boolean,
    requestedBag: String?,
): ObjectNode {
    val bags = errorBags.mapValues { (_, fields) -> fields.toErrors(allErrors) }
    val defaultBag = bags[DEFAULT_ERROR_BAG] ?: return objectNodeOf(bags)

    return if (requestedBag.isNullOrEmpty()) defaultBag else objectNodeOf(mapOf(requestedBag to defaultBag))
}

internal fun HttpServletRequest.errorBags(): Map<String, Map<String, List<String>>> {
    val flashedByThisRequest = pendingFlash()[FlashKey.ERRORS]
    val flashedEarlier = RequestContextUtils.getInputFlashMap(this)?.get(FlashKey.ERRORS)
    val flashed = (flashedByThisRequest ?: flashedEarlier) as? String ?: return emptyMap()

    return try {
        plainJsonMapper.readValue(flashed, errorBagsType).orEmpty()
    } catch (_: JacksonException) {
        emptyMap()
    }
}

internal fun HttpServletRequest.flashErrors(errors: Map<String, List<String>>, bag: String) {
    val bagName = bag.ifEmpty { DEFAULT_ERROR_BAG }
    val bags = errorBags() + (bagName to errors)

    pendingFlash()[FlashKey.ERRORS] = plainJsonMapper.writeValueAsString(bags)
}

private fun Map<String, List<String>>.toErrors(allErrors: Boolean): ObjectNode = objectNodeOf(
    mapValues { (_, messages) -> if (allErrors) arrayNodeOfTexts(messages) else messages.firstOrNull().toStringNode() },
)

private fun String?.toStringNode(): JsonNode =
    this?.let { JsonNodeFactory.instance.stringNode(it) } ?: JsonNodeFactory.instance.nullNode()

private val errorBagsType = object : TypeReference<Map<String, Map<String, List<String>>>?>() {}
