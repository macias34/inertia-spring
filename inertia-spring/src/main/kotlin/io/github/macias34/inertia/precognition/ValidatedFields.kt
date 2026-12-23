package io.github.macias34.inertia.precognition

internal class ValidatedFields private constructor(private val patterns: List<List<String>>?) {
    fun include(field: String): Boolean {
        val listed = patterns ?: return true
        val segments = field.split('.')

        return listed.any { pattern -> pattern.size == segments.size && pattern.zip(segments).all(::segmentMatches) }
    }

    companion object {
        const val MAX_FIELDS = 1000

        fun of(validateOnly: String?): ValidatedFields {
            if (validateOnly == null) return ValidatedFields(null)

            val patterns = validateOnly.split(',')
            val listsTooManyFields = patterns.size > MAX_FIELDS
            if (listsTooManyFields) throw TooManyValidatedFields()

            return ValidatedFields(patterns.map { it.split('.') })
        }
    }
}

internal class TooManyValidatedFields :
    RuntimeException("Precognition-Validate-Only lists over ${ValidatedFields.MAX_FIELDS} fields")

private fun segmentMatches(patternAndSegment: Pair<String, String>): Boolean {
    val (pattern, segment) = patternAndSegment
    var inPattern = 0
    var inSegment = 0
    var lastStar = -1
    var lastStarCoversUntil = -1

    while (inSegment < segment.length) {
        val patternHasMore = inPattern < pattern.length
        when {
            patternHasMore && pattern[inPattern] == '*' -> {
                lastStar = inPattern
                lastStarCoversUntil = inSegment + 1
                inPattern = lastStar + 1
                inSegment = lastStarCoversUntil
            }

            patternHasMore && pattern[inPattern] == segment[inSegment] -> {
                inPattern++
                inSegment++
            }

            lastStar >= 0 -> {
                lastStarCoversUntil++
                inPattern = lastStar + 1
                inSegment = lastStarCoversUntil
            }

            else -> return false
        }
    }

    return inPattern == pattern.length
}
