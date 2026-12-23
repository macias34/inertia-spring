package io.github.macias34.inertia.conformance

import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.JsonNodeFactory
import tools.jackson.databind.node.ObjectNode

private val bodyReader: JsonMapper = JsonMapper.builder().build()

val jsonNodes: JsonNodeFactory = JsonNodeFactory.instance

fun jsonObject(fill: ObjectNode.() -> Unit = {}): ObjectNode = jsonNodes.objectNode().apply(fill)

fun jsonArray(fill: ArrayNode.() -> Unit = {}): ArrayNode = jsonNodes.arrayNode().apply(fill)

fun parseJson(text: String): JsonNode = bodyReader.readTree(text)

fun JsonNode?.textOrNull(): String? {
    val holdsAPlainValue = this != null && isValueNode && !isNull
    return if (holdsAPlainValue) this.asString() else null
}
