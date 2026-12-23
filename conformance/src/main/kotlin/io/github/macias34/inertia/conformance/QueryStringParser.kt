package io.github.macias34.inertia.conformance

import java.net.URLDecoder

private const val PARAMETER_LIMIT = 1000
private val bracketSegment = Regex("""\[[^\[\]]*]""")

class QueryStringParser(private val depth: Int, private val arrayLimit: (parameterCount: Int) -> Int) {
    fun parse(queryString: String): FormValue.Fields {
        val parts = queryString.split('&').filter { it.isNotEmpty() }.take(PARAMETER_LIMIT)
        val limit = arrayLimit(parts.size)
        val values = LinkedHashMap<String, FormValue>()
        parts.forEach { part ->
            val (key, value) = keyAndValue(part)
            values[key] = values[key]?.let { combine(existing = it, next = value) } ?: value
        }

        val merged = FormValue.Fields()
        values.filterKeys { it.isNotEmpty() }.forEach { (key, value) ->
            val source = objectAt(chain = keyChain(key), leaf = value, arrayLimit = limit)
            mergeFields(target = merged, source = source.asFields())
        }
        return compactFields(merged)
    }

    private fun keyAndValue(part: String): Pair<String, FormValue.Text> {
        val bracketEqualsPosition = part.indexOf("]=")
        val position = if (bracketEqualsPosition == -1) part.indexOf('=') else bracketEqualsPosition + 1
        val keyHasNoValue = position == -1
        return if (keyHasNoValue) {
            decode(part) to FormValue.Text("")
        } else {
            decode(part.substring(startIndex = 0, endIndex = position)) to
                FormValue.Text(decode(part.substring(position + 1)))
        }
    }

    private fun keyChain(key: String): List<String> {
        val segments = bracketSegment.findAll(key).toList()
        val parent = key.substring(startIndex = 0, endIndex = segments.firstOrNull()?.range?.first ?: key.length)
        val chain = mutableListOf<String>()
        if (parent.isNotEmpty()) chain += parent
        chain += segments.take(depth).map { it.value }
        val remainder = segments.getOrNull(depth)
        if (remainder != null) chain += "[" + key.substring(remainder.range.first) + "]"
        return chain
    }

    private fun objectAt(chain: List<String>, leaf: FormValue, arrayLimit: Int): FormValue =
        chain.foldRight(leaf) { root, value ->
            val index = root.removeSurrounding(prefix = "[", suffix = "]")
            val position = index.toIntOrNull()
            val isBracketed = root != index
            val isArrayIndex = isBracketed && position != null && position.toString() == index &&
                position in 0..arrayLimit
            when {
                root == "[]" -> concat(value)
                isArrayIndex -> FormValue.Items().apply { set(index = position, value = value) }
                else -> FormValue.Fields(linkedMapOf(index to value))
            }
        }
}

private fun decode(text: String): String =
    runCatching { URLDecoder.decode(text, Charsets.UTF_8) }.getOrDefault(text.replace(oldChar = '+', newChar = ' '))

private fun concat(value: FormValue): FormValue.Items = when (value) {
    is FormValue.Items -> FormValue.Items(value.items.toMutableList())
    else -> FormValue.Items(mutableListOf(value))
}

private fun combine(existing: FormValue, next: FormValue): FormValue =
    FormValue.Items((concat(existing).items + concat(next).items).toMutableList())

private fun FormValue.isEmptyText(): Boolean = this is FormValue.Text && value.isEmpty()

private fun merge(target: FormValue, source: FormValue): FormValue {
    if (source.isEmptyText()) return target
    return when {
        source is FormValue.Text -> mergeText(target = target, source = source)
        target is FormValue.Text -> FormValue.Items((listOf(target) + concat(source).items).toMutableList())
        target is FormValue.Items && source is FormValue.Items -> mergeItems(target = target, source = source)
        else -> mergeFields(target = target.asFields(), source = source.asFields())
    }
}

private fun mergeText(target: FormValue, source: FormValue.Text): FormValue = when (target) {
    is FormValue.Items -> target.apply { push(source) }
    is FormValue.Fields -> target.apply { fields[source.value] = FormValue.Text("true") }
    is FormValue.Text -> FormValue.Items(mutableListOf(target, source))
}

private fun mergeItems(target: FormValue.Items, source: FormValue.Items): FormValue.Items {
    source.items.forEachIndexed { index, item ->
        val existing = target.items.getOrNull(index)
        val bothHoldNestedValues = existing !is FormValue.Text && item !is FormValue.Text
        when {
            item == null -> Unit
            existing == null -> target[index] = item
            bothHoldNestedValues -> target[index] = merge(target = existing, source = item)
            else -> target.push(item)
        }
    }
    return target
}

private fun mergeFields(target: FormValue.Fields, source: FormValue.Fields): FormValue.Fields {
    source.fields.forEach { (key, value) ->
        val existing = target.fields[key]
        target.fields[key] = if (existing == null) value else merge(target = existing, source = value)
    }
    return target
}

private fun FormValue.asFields(): FormValue.Fields = when (this) {
    is FormValue.Fields -> this
    is FormValue.Items -> toFields()
    is FormValue.Text -> FormValue.Fields(linkedMapOf(value to FormValue.Text("true")))
}

private fun compact(value: FormValue): FormValue = when (value) {
    is FormValue.Text -> value
    is FormValue.Items -> FormValue.Items(value.items.filterNotNull().map { compact(it) }.toMutableList())
    is FormValue.Fields -> compactFields(value)
}

private fun compactFields(value: FormValue.Fields): FormValue.Fields =
    FormValue.Fields(LinkedHashMap(value.fields.mapValues { (_, item) -> compact(item) }))
