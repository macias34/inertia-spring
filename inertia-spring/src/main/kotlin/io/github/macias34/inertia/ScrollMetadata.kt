package io.github.macias34.inertia

public data class ScrollMetadata(
    public val pageName: String,
    public val previousPage: Int?,
    public val nextPage: Int?,
    public val currentPage: Int?,
)

internal class Scroll(val metadata: ScrollMetadata, val wrapper: String)
