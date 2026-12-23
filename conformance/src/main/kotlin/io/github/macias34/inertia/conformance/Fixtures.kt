package io.github.macias34.inertia.conformance

private const val BANNER_WIDTH = 80

private fun bannerLine(text: String): String = "║" + text.padEnd(BANNER_WIDTH - 2) + "║"

fun showServerStatus(packageName: String, port: Int) {
    val border = "═".repeat(BANNER_WIDTH)
    val blank = bannerLine("")
    println(
        listOf(
            "",
            border,
            blank,
            bannerLine(" INERTIA-SPRING CONFORMANCE SERVER "),
            blank,
            bannerLine(" Package: $packageName"),
            bannerLine(" URL: http://localhost:$port/"),
            blank,
            border,
            "",
        ).joinToString(separator = "\n"),
    )
}
