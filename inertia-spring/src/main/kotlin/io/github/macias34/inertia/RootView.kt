package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest

public fun interface RootView {
    public fun render(request: HttpServletRequest, page: PageHtml): String
}

public class PageHtml internal constructor(pageObject: String, private val serverRendered: SsrResponse? = null) {
    public val json: String = pageObject.escapedLikePhpJsonEncodeWithHexTag()

    public val head: String = serverRendered?.head.orEmpty()

    public fun body(id: String = "app"): String = serverRendered?.body
        ?: """<script data-page="$id" type="application/json">$json</script><div id="$id"></div>"""
}

private const val LAST_ASCII_CODE = 0x7F

private fun Char.isOutsideAscii(): Boolean = code > LAST_ASCII_CODE

private fun Char.unicodeEscape(): String = "\\u" + code.toString(radix = 16).padStart(length = 4, padChar = '0')

private fun String.escapedLikePhpJsonEncodeWithHexTag(): String = buildString(capacity = length) {
    for (character in this@escapedLikePhpJsonEncodeWithHexTag) {
        when {
            character == '<' -> append("\\u003C")
            character == '>' -> append("\\u003E")
            character == '/' -> append("\\/")
            character.isOutsideAscii() -> append(character.unicodeEscape())
            else -> append(character)
        }
    }
}
