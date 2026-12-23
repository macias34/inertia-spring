package io.github.macias34.gallery.server

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpMethod
import org.springframework.stereotype.Component
import kotlin.time.DurationUnit
import kotlin.time.TimeSource

@Component
class ServerLog(private val request: HttpServletRequest, private val response: HttpServletResponse) {
    fun <T> runs(call: String, load: () -> T): T {
        val started = TimeSource.Monotonic.markNow()
        var outcome = "failed"
        try {
            return load().also { outcome = "ran" }
        } finally {
            val took = started.elapsedNow().toDouble(DurationUnit.MILLISECONDS)
            tell("$outcome;desc=\"$call\";dur=$took")
        }
    }

    fun requestArrives() {
        val query = request.queryString?.let { "?$it" }.orEmpty()

        entriesOfThePostBeforeThisPage().forEach(::tell)
        tell("request;desc=\"${request.method} ${request.requestURI}$query\"")
        INERTIA_HEADERS.forEach { name ->
            request.getHeader(name)?.let { value -> tell("header;desc=\"$name: $value\"") }
        }
    }

    private fun tell(entry: String) {
        response.addHeader("Server-Timing", entry)

        val isAPost = request.method == HttpMethod.POST.name()
        val answersWithARedirect = isAPost && request.getHeader("Precognition") == null
        if (answersWithARedirect) request.session.setAttribute(ENTRIES_OF_THE_POST, entriesOfThePost() + entry)
    }

    private fun entriesOfThePostBeforeThisPage(): List<String> =
        entriesOfThePost().also { request.getSession(false)?.removeAttribute(ENTRIES_OF_THE_POST) }

    private fun entriesOfThePost(): List<String> {
        val entries = request.getSession(false)?.getAttribute(ENTRIES_OF_THE_POST) as? List<*>
        return entries.orEmpty().filterIsInstance<String>()
    }
}

private const val ENTRIES_OF_THE_POST = "gallery.entriesOfThePost"

private val INERTIA_HEADERS = listOf(
    "X-Inertia",
    "X-Inertia-Partial-Component",
    "X-Inertia-Partial-Data",
    "X-Inertia-Except-Once-Props",
    "X-Inertia-Infinite-Scroll-Merge-Intent",
    "Precognition",
    "Precognition-Validate-Only",
)
