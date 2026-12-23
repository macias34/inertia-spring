package io.github.macias34.inertia.conformance

import tools.jackson.databind.JsonNode
import tools.jackson.databind.node.ObjectNode

sealed interface FormValue {
    class Text(val value: String) : FormValue

    class Items(val items: MutableList<FormValue?> = mutableListOf()) : FormValue {
        operator fun set(index: Int, value: FormValue) {
            while (items.size <= index) items.add(null)
            items[index] = value
        }

        fun push(value: FormValue?) {
            items.add(value)
        }
    }

    class Fields(val fields: LinkedHashMap<String, FormValue> = LinkedHashMap()) : FormValue
}

fun FormValue.Items.toFields(): FormValue.Fields {
    val fields = FormValue.Fields()
    items.forEachIndexed { index, item -> if (item != null) fields.fields[index.toString()] = item }
    return fields
}

fun FormValue?.toJson(): JsonNode = when (this) {
    null -> jsonNodes.nullNode()
    is FormValue.Text -> jsonNodes.stringNode(value)
    is FormValue.Items -> jsonArray { items.forEach { add(it.toJson()) } }
    is FormValue.Fields -> toJson()
}

fun FormValue.Fields.toJson(): ObjectNode = jsonObject { fields.forEach { (key, value) -> set(key, value.toJson()) } }
