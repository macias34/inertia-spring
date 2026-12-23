package io.github.macias34.inertia

import tools.jackson.databind.JsonNode
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.JsonNodeFactory
import tools.jackson.databind.node.ObjectNode
import java.math.BigInteger

private const val BIG_INTEGER_KEY = "\$bigint"

private val maxSafeInteger = BigInteger("9007199254740991")

internal fun ObjectNode.withBigIntegersMarked(): ObjectNode =
    objectNodeOf(properties().associate { (key, value) -> key to value.withBigIntegersMarked() })

private fun JsonNode.withBigIntegersMarked(): JsonNode = when {
    this is ObjectNode -> withBigIntegersMarked()

    this is ArrayNode -> arrayNodeOf(values().map { it.withBigIntegersMarked() })

    isABigInteger() -> objectNodeOf(
        mapOf(BIG_INTEGER_KEY to JsonNodeFactory.instance.stringNode(bigIntegerValue().toString())),
    )

    else -> this
}

private fun JsonNode.isABigInteger(): Boolean = isIntegralNumber && bigIntegerValue().abs() > maxSafeInteger
