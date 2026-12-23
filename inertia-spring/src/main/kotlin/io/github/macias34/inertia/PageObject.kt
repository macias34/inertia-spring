package io.github.macias34.inertia

import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.JsonNodeFactory
import tools.jackson.databind.node.ObjectNode

internal class PageObject(
    val component: String,
    val props: ObjectNode,
    val url: String,
    val version: String,
    val sharedProps: List<String> = emptyList(),
    val mergeProps: List<String> = emptyList(),
    val prependProps: List<String> = emptyList(),
    val deepMergeProps: List<String> = emptyList(),
    val matchPropsOn: List<String> = emptyList(),
    val deferredProps: Map<String, List<String>> = emptyMap(),
    val rescuedProps: List<String> = emptyList(),
    val scrollProps: Map<String, ScrollPropMetadata> = emptyMap(),
    val onceProps: Map<String, OncePropMetadata> = emptyMap(),
    val preserveBigIntegers: Boolean = false,
    val clearHistory: Boolean = false,
    val encryptHistory: Boolean = false,
    val flash: ObjectNode = JsonNodeFactory.instance.objectNode(),
    val preserveFragment: Boolean = false,
)

internal class ScrollPropMetadata(
    val pageName: String,
    val previousPage: Int?,
    val nextPage: Int?,
    val currentPage: Int?,
    val reset: Boolean,
)

internal class OncePropMetadata(val prop: String, val expiresAt: Long?)

internal val plainJsonMapper: JsonMapper =
    JsonMapper.builder().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).build()

internal fun objectNodeOf(properties: Map<String, JsonNode>): ObjectNode =
    JsonNodeFactory.instance.objectNode().setAll(properties)

internal fun arrayNodeOf(items: Collection<JsonNode>): ArrayNode = JsonNodeFactory.instance.arrayNode().addAll(items)

internal fun arrayNodeOfTexts(texts: List<String>): ArrayNode =
    JsonNodeFactory.instance.arrayNode().apply { texts.forEach { text -> add(text) } }

internal fun PageObject.encode(): String = plainJsonMapper.writeValueAsString(toObjectNode())

internal fun PageObject.toObjectNode(): ObjectNode = JsonNodeFactory.instance.objectNode().apply {
    put("component", component)
    set("props", props)
    put("url", url)
    put("version", version)
    putUnlessEmpty(name = "sharedProps", paths = sharedProps)
    putUnlessEmpty(name = "mergeProps", paths = mergeProps)
    putUnlessEmpty(name = "prependProps", paths = prependProps)
    putUnlessEmpty(name = "deepMergeProps", paths = deepMergeProps)
    putUnlessEmpty(name = "matchPropsOn", paths = matchPropsOn)
    putUnlessEmpty(name = "deferredProps", entries = deferredProps) { paths -> arrayNodeOfTexts(paths) }
    putUnlessEmpty(name = "rescuedProps", paths = rescuedProps)
    putUnlessEmpty(name = "scrollProps", entries = scrollProps) { metadata -> metadata.toObjectNode() }
    putUnlessEmpty(name = "onceProps", entries = onceProps) { metadata -> metadata.toObjectNode() }
    putWhenOn(name = "preserveBigIntegers", flag = preserveBigIntegers)
    putWhenOn(name = "clearHistory", flag = clearHistory)
    putWhenOn(name = "encryptHistory", flag = encryptHistory)
    putUnlessEmpty(name = "flash", data = flash)
    putWhenOn(name = "preserveFragment", flag = preserveFragment)
}

private fun ScrollPropMetadata.toObjectNode(): ObjectNode = JsonNodeFactory.instance.objectNode().apply {
    put("pageName", pageName)
    put("previousPage", previousPage)
    put("nextPage", nextPage)
    put("currentPage", currentPage)
    put("reset", reset)
}

private fun OncePropMetadata.toObjectNode(): ObjectNode = JsonNodeFactory.instance.objectNode().apply {
    put("prop", prop)
    put("expiresAt", expiresAt)
}

private fun ObjectNode.putUnlessEmpty(name: String, paths: List<String>) {
    if (paths.isNotEmpty()) set(name, arrayNodeOfTexts(paths))
}

private fun <T> ObjectNode.putUnlessEmpty(name: String, entries: Map<String, T>, valueOf: (T) -> JsonNode) {
    if (entries.isNotEmpty()) set(name, objectNodeOf(entries.mapValues { (_, value) -> valueOf(value) }))
}

private fun ObjectNode.putUnlessEmpty(name: String, data: ObjectNode) {
    if (!data.isEmpty) set(name, data)
}

private fun ObjectNode.putWhenOn(name: String, flag: Boolean) {
    if (flag) put(name, true)
}
