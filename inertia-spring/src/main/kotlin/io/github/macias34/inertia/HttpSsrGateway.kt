package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest
import org.apache.commons.logging.LogFactory
import tools.jackson.core.JacksonException
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ObjectNode
import tools.jackson.module.kotlin.KotlinFeature
import tools.jackson.module.kotlin.kotlinModule
import java.io.IOException
import java.net.ConnectException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

public class HttpSsrGateway(
    url: String = "http://127.0.0.1:13714",
    hotUrl: String? = null,
    private val timeout: Duration = 5.seconds,
    private val throwOnError: Boolean = false,
    private val onRenderFailed: (SsrRenderFailed) -> Unit = {},
) : SsrGateway {
    private val productionUrl = url.trim().trimEnd('/')
    private val hotUrl = hotUrl?.trim()?.trimEnd('/')
    private val client: HttpClient

    init {
        require(timeout.isPositive()) { "The SSR timeout must be positive, but it is $timeout" }
        client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(timeout.toJavaDuration())
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build()
    }

    override fun dispatch(page: ObjectNode, request: HttpServletRequest): SsrResponse? {
        val renderUrl = hotUrl?.let { "$it/__inertia_ssr" } ?: "$productionUrl/render"

        return when (val rendering = render(page = page, url = renderUrl)) {
            is Rendering.Done -> rendering.response
            is Rendering.Failed -> failed(failure = rendering.failure, renderUrl = renderUrl)
        }
    }

    private fun render(page: ObjectNode, url: String): Rendering = try {
        post(url = url, page = page)
            ?.let { answer -> renderingIn(answer = answer, page = page) }
            ?: Rendering.Failed(timedOut(page))
    } catch (unreachable: IOException) {
        Rendering.Failed(unreachable.asFailureOf(page))
    } catch (malformedUrl: IllegalArgumentException) {
        Rendering.Failed(malformedUrl.asFailureOf(page))
    }

    private fun post(url: String, page: ObjectNode): HttpResponse<String>? {
        val request = HttpRequest.newBuilder(URI.create(url))
            .header("Content-Type", "application/json")
            .POST(
                HttpRequest.BodyPublishers.ofString(plainJsonMapper.writeValueAsString(page)),
            )
            .build()
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).awaitOrAbort(timeout)
    }

    private fun timedOut(page: ObjectNode): SsrRenderFailed = SsrRenderFailed(
        page = page,
        error = "Timed out: the SSR server did not answer within $timeout",
        type = SsrErrorType.Connection,
    )

    private fun failed(failure: SsrRenderFailed, renderUrl: String): Nothing? {
        onRenderFailed(failure)
        if (throwOnError) throw SsrException(failure)

        LogFactory.getLog(HttpSsrGateway::class.java).error(
            "Server-side rendering at $renderUrl failed, so the page renders in the browser: ${failure.toMap()}",
        )
        return null
    }
}

private const val FIRST_ERROR_STATUS = 400

private sealed interface Rendering {
    class Done(val response: SsrResponse?) : Rendering

    class Failed(val failure: SsrRenderFailed) : Rendering
}

private class RenderedByTheSsrServer(val head: List<String> = emptyList(), val body: String = "")

private class RenderError(
    val error: String? = null,
    val type: String? = null,
    val hint: String? = null,
    val browserApi: String? = null,
    val stack: String? = null,
    val sourceLocation: String? = null,
)

private val answersOfTheSsrServer: JsonMapper = JsonMapper.builder()
    .addModule(kotlinModule { enable(KotlinFeature.NullIsSameAsDefault) })
    .build()

private fun renderingIn(answer: HttpResponse<String>, page: ObjectNode): Rendering {
    val serverFailedToRender = answer.statusCode() >= FIRST_ERROR_STATUS

    return if (serverFailedToRender) {
        Rendering.Failed(failureIn(answer = answer.body(), page = page))
    } else {
        renderedPageIn(answer = answer.body(), page = page)
    }
}

private fun renderedPageIn(answer: String, page: ObjectNode): Rendering = try {
    val rendered = answersOfTheSsrServer.readTree(answer)
    val answerIsEmpty = rendered.isMissingNode
    val nothingWasRendered = rendered.isNull || (rendered.isContainer && rendered.isEmpty)

    when {
        answerIsEmpty -> notARenderedPage(page = page, reason = "the answer is empty")

        nothingWasRendered -> Rendering.Done(response = null)

        else -> Rendering.Done(
            answersOfTheSsrServer.treeToValue(rendered, RenderedByTheSsrServer::class.java).response(),
        )
    }
} catch (notAPage: JacksonException) {
    notARenderedPage(page = page, reason = notAPage.message)
}

private fun RenderedByTheSsrServer.response(): SsrResponse =
    SsrResponse(head = head.joinToString(separator = "\n"), body = body)

private fun notARenderedPage(page: ObjectNode, reason: String?): Rendering =
    Rendering.Failed(SsrRenderFailed(page = page, error = "The answer is not a rendered page: $reason"))

private fun failureIn(answer: String, page: ObjectNode): SsrRenderFailed {
    val details = try {
        answersOfTheSsrServer.readValue(answer, RenderError::class.java) ?: RenderError()
    } catch (expectedForAnAnswerWithoutDetails: JacksonException) {
        RenderError()
    }

    return SsrRenderFailed(
        page = page,
        error = details.error ?: "Unknown SSR error",
        type = SsrErrorType.fromString(details.type),
        hint = details.hint,
        browserApi = details.browserApi,
        stack = details.stack,
        sourceLocation = details.sourceLocation,
    )
}

private fun <T> CompletableFuture<T>.awaitOrAbort(timeout: Duration): T? = try {
    get(timeout.inWholeNanoseconds, TimeUnit.NANOSECONDS)
} catch (expectedWhenTheServerIsSlow: TimeoutException) {
    cancel(true)
    null
} catch (interrupted: InterruptedException) {
    cancel(true)
    throw interrupted
} catch (expectedWrapper: ExecutionException) {
    throw expectedWrapper.cause ?: expectedWrapper
}

private fun Exception.asFailureOf(page: ObjectNode): SsrRenderFailed =
    SsrRenderFailed(page = page, error = description(), type = SsrErrorType.Connection)

private fun Exception.description(): String = generateSequence<Throwable>(this) { it.cause }
    .firstNotNullOfOrNull { it.message }
    ?: if (this is ConnectException) "Connection refused" else toString()
