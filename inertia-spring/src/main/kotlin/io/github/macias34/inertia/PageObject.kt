package io.github.macias34.inertia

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
    val encryptHistory: Boolean = false,
)

internal val plainJsonMapper: JsonMapper = JsonMapper.builder().build()

internal fun objectNodeOf(properties: Map<String, JsonNode>): ObjectNode =
    JsonNodeFactory.instance.objectNode().setAll(properties)

internal fun arrayNodeOfTexts(texts: List<String>): ArrayNode =
    JsonNodeFactory.instance.arrayNode().apply { texts.forEach { text -> add(text) } }

internal fun PageObject.encode(): String = plainJsonMapper.writeValueAsString(toObjectNode())

internal fun PageObject.toObjectNode(): ObjectNode = JsonNodeFactory.instance.objectNode().apply {
    put("component", component)
    set("props", props)
    put("url", url)
    put("version", version)
    putUnlessEmpty(name = "sharedProps", paths = sharedProps)
    putWhenOn(name = "encryptHistory", flag = encryptHistory)
}

private fun ObjectNode.putUnlessEmpty(name: String, paths: List<String>) {
    if (paths.isNotEmpty()) set(name, arrayNodeOfTexts(paths))
}

private fun ObjectNode.putWhenOn(name: String, flag: Boolean) {
    if (flag) put(name, true)
}
