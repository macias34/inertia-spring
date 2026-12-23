package io.github.macias34.inertia

import tools.jackson.databind.node.ObjectNode

public enum class SsrErrorType(public val value: String) {
    BrowserApi("browser-api"),
    ComponentResolution("component-resolution"),
    Render("render"),
    Connection("connection"),
    Unknown("unknown"),
    ;

    internal companion object {
        fun fromString(value: String?): SsrErrorType = entries.firstOrNull { it.value == value } ?: Unknown
    }
}

public data class SsrRenderFailed(
    public val page: ObjectNode,
    public val error: String,
    public val type: SsrErrorType = SsrErrorType.Unknown,
    public val hint: String? = null,
    public val browserApi: String? = null,
    public val stack: String? = null,
    public val sourceLocation: String? = null,
) {
    public val component: String get() = page.text("component") ?: "Unknown"

    public val url: String get() = page.text("url") ?: "/"

    public fun toMap(): Map<String, String> = listOf(
        "component" to component,
        "url" to url,
        "error" to error,
        "type" to type.value,
        "hint" to hint,
        "browser_api" to browserApi,
        "source_location" to sourceLocation,
    ).mapNotNull { (key, value) -> value?.takeIf { it.isNotEmpty() }?.let { key to it } }.toMap()
}

private fun ObjectNode.text(key: String): String? {
    val value = get(key)
    val holdsText = value != null && value.isValueNode && !value.isNull

    return if (holdsText) value.asString() else null
}

public class SsrException(public val event: SsrRenderFailed) : RuntimeException(messageOf(event))

private fun messageOf(event: SsrRenderFailed): String {
    val failure = "SSR render failed for component [${event.component}]: ${event.error}"
    return event.sourceLocation?.takeIf { it.isNotEmpty() }?.let { "$failure at $it" } ?: failure
}
