package io.github.macias34.inertia.conformance

private val firstKey = Regex("""^[^\[]*""")
private val bracketSegment = Regex("""\[([^\]]*)]""")

private class Step(val key: String, val isIndex: Boolean) {
    var appends = false
    var nextIsIndex = false
    var isLast = false
}

class MultipartFieldParser {
    val fields = FormValue.Fields()

    fun append(name: String, value: String) {
        val steps = stepsOf(name)
        steps.fold<Step, FormValue>(fields) { container, step ->
            set(container = container, step = step, value = value)
        }
    }

    private fun stepsOf(name: String): List<Step> =
        parsedSteps(name) ?: listOf(Step(key = name, isIndex = false).apply { isLast = true })

    private fun parsedSteps(name: String): List<Step>? {
        val first = firstKey.find(name)?.value.orEmpty()
        val rest = name.substring(first.length)
        val segments = bracketSegment.findAll(rest).map { it.groupValues[1] }.toList()
        val restIsOnlySegments = segments.joinToString(separator = "") { "[$it]" } == rest
        val appendsOnlyAtTheEnd = segments.dropLast(1).none { it.isEmpty() }
        val nameIsParseable = first.isNotEmpty() && restIsOnlySegments && appendsOnlyAtTheEnd
        if (!nameIsParseable) return null

        val steps = listOf(Step(key = first, isIndex = false)) +
            segments.filter { it.isNotEmpty() }.map { Step(key = it, isIndex = it.all(Char::isDigit)) }
        steps.zipWithNext().forEach { (step, next) -> step.nextIsIndex = next.isIndex }
        steps.last().isLast = true
        steps.last().appends = segments.lastOrNull()?.isEmpty() == true
        return steps
    }

    private fun set(container: FormValue, step: Step, value: String): FormValue {
        val current = container.get(step)
        if (step.isLast) {
            setLast(container = container, step = step, current = current, value = FormValue.Text(value))
            return container
        }
        val next = when (current) {
            null -> if (step.nextIsIndex) FormValue.Items() else FormValue.Fields()
            is FormValue.Fields -> current
            is FormValue.Items -> if (step.nextIsIndex) current else current.toFields()
            is FormValue.Text -> FormValue.Fields(linkedMapOf("" to current))
        }
        container.put(step = step, value = next)
        return next
    }

    private fun setLast(container: FormValue, step: Step, current: FormValue?, value: FormValue.Text) {
        when (current) {
            null -> container.put(
                step = step,
                value = if (step.appends) FormValue.Items(mutableListOf(value)) else value,
            )

            is FormValue.Items -> current.push(value)

            is FormValue.Fields -> setLast(
                container = current,
                step = Step(key = "", isIndex = false).apply { isLast = true },
                current = current.fields[""],
                value = value,
            )

            is FormValue.Text -> container.put(step = step, value = FormValue.Items(mutableListOf(current, value)))
        }
    }
}

private fun FormValue.get(step: Step): FormValue? = when (this) {
    is FormValue.Fields -> fields[step.key]
    is FormValue.Items -> step.key.toIntOrNull()?.let { items.getOrNull(it) }
    is FormValue.Text -> null
}

private fun FormValue.put(step: Step, value: FormValue) {
    when (this) {
        is FormValue.Fields -> fields[step.key] = value
        is FormValue.Items -> step.key.toIntOrNull()?.let { set(index = it, value = value) }
        is FormValue.Text -> Unit
    }
}
