package io.github.macias34.inertia

import tools.jackson.core.type.TypeReference
import tools.jackson.databind.JavaType
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.util.Optional

public class PropsBuilder internal constructor() {
    internal val props: LinkedHashMap<String, PropValue> = LinkedHashMap()

    public inline fun <reified T> put(key: String, value: T) {
        put(key = key, type = object : TypeReference<T>() {}, value = value)
    }

    @PublishedApi
    internal fun <T> put(key: String, type: TypeReference<T>, value: T) {
        val valueIsAFunction = value is Function<*>
        require(!valueIsAFunction) {
            "The Inertia prop $key cannot be put: its value is a function, which is never serialized. " +
                "Put the value it returns."
        }

        props[key] = PropValue(type = type, value = value)
    }
}

internal class PropValue(private val type: TypeReference<*>, private val value: Any?) {
    fun encode(jsonMapper: JsonMapper): JsonNode =
        jsonMapper.encode(value = value, staticType = jsonMapper.typeFactory.constructType(type))
}

internal fun JsonMapper.encode(value: Any?, staticType: JavaType): JsonNode {
    val staticTypeIsAContainerOrOptional =
        staticType.isContainerType || staticType.isTypeOrSubTypeOf(Optional::class.java)

    return if (staticTypeIsAContainerOrOptional) writerFor(staticType).valueToTree(value) else valueToTree(value)
}
