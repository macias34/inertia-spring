package io.github.macias34.inertia

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import tools.jackson.databind.node.JsonNodeFactory
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

class SsrServerRequest(
    val method: String,
    val path: String,
    val body: String,
    private val headers: Map<String, List<String>>,
) {
    fun header(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(other = name, ignoreCase = true) }?.value?.firstOrNull()
}

class SsrServerAnswer(
    val status: Int = 200,
    val body: String = "",
    val delay: Duration = Duration.ZERO,
    val stallInTheBody: Duration = Duration.ZERO,
)

fun rendering(head: List<String>, body: String): SsrServerAnswer = SsrServerAnswer(
    body = JsonNodeFactory.instance.objectNode().apply {
        val headElements = putArray("head")
        head.forEach { element -> headElements.add(element) }
        put("body", body)
    }.toString(),
)

fun sendingTheHeadersThenStalling(stall: Duration): SsrServerAnswer =
    SsrServerAnswer(body = rendering(head = emptyList(), body = "late").body, stallInTheBody = stall)

fun failingWith(status: Int, error: Map<String, String>): SsrServerAnswer = SsrServerAnswer(
    status = status,
    body = JsonNodeFactory.instance.objectNode().apply { error.forEach { (key, value) -> put(key, value) } }.toString(),
)

class FakeSsrServer(private val answer: (SsrServerRequest) -> SsrServerAnswer) : AutoCloseable {
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    private val requests = CopyOnWriteArrayList<SsrServerRequest>()
    private val handlers = Executors.newCachedThreadPool { work -> Thread(work).apply { isDaemon = true } }

    val url: String get() = "http://127.0.0.1:${server.address.port}"

    val received: List<SsrServerRequest> get() = requests.toList()

    init {
        server.createContext("/") { exchange -> answer(exchange) }
        server.executor = handlers
        server.start()
    }

    private fun answer(exchange: HttpExchange) {
        val request = SsrServerRequest(
            method = exchange.requestMethod,
            path = exchange.requestURI.path,
            body = exchange.requestBody.readAllBytes().decodeToString(),
            headers = exchange.requestHeaders,
        )
        requests += request
        val reply = answer(request)
        val bytes = reply.body.encodeToByteArray()
        try {
            Thread.sleep(reply.delay.inWholeMilliseconds)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(reply.status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
            exchange.responseBody.use { body ->
                val half = bytes.size / 2
                body.write(bytes, 0, half)
                body.flush()
                Thread.sleep(reply.stallInTheBody.inWholeMilliseconds)
                body.write(bytes, half, bytes.size - half)
            }
        } catch (expectedWhenTheClientLeft: IOException) {
            exchange.close()
        } catch (expectedWhenTheServerCloses: InterruptedException) {
            exchange.close()
        }
    }

    override fun close() {
        server.stop(0)
        handlers.shutdownNow()
    }
}

inline fun <T> withSsrServer(noinline answer: (SsrServerRequest) -> SsrServerAnswer, block: (FakeSsrServer) -> T): T =
    FakeSsrServer(answer).use(block)

fun urlWhereNothingListens(): String {
    val freePort = ServerSocket(0).use { it.localPort }
    return "http://127.0.0.1:$freePort"
}

class HalfAnsweringSsrServer : AutoCloseable {
    private val listener = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
    private val halfTheBodyWentOut = CompletableFuture<Unit>()
    private val clientClosedAfterHalfTheBody = CompletableFuture<Duration?>()

    val url: String get() = "http://127.0.0.1:${listener.localPort}"

    init {
        thread(isDaemon = true) { answerHalf() }
    }

    fun waitUntilHalfTheBodyIsSent() {
        halfTheBodyWentOut.get(WAIT_FOR_THE_CLIENT.inWholeSeconds, TimeUnit.SECONDS)
    }

    fun waitUntilTheClientClosesTheConnection(): Duration? =
        clientClosedAfterHalfTheBody.get(WAIT_FOR_THE_CLIENT.inWholeSeconds + 2, TimeUnit.SECONDS)

    private fun answerHalf() {
        listener.accept().use { connection ->
            val input = connection.getInputStream()
            readTheRequest(input)
            val body = """{"head":[],"body":"late"}""".encodeToByteArray()
            val headers = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\n\r\n"
            connection.getOutputStream().apply {
                write(headers.encodeToByteArray())
                write(body, 0, body.size / 2)
                flush()
            }
            connection.soTimeout = WAIT_FOR_THE_CLIENT.inWholeMilliseconds.toInt()
            val halfTheBodySent = TimeSource.Monotonic.markNow()
            halfTheBodyWentOut.complete(Unit)
            val clientClosed = try {
                input.read() == END_OF_STREAM
            } catch (expectedWhenTheClientKeepsItOpen: SocketTimeoutException) {
                false
            } catch (expectedWhenTheClientClosesBeforeReadingWhatWasSent: SocketException) {
                true
            }
            clientClosedAfterHalfTheBody.complete(if (clientClosed) halfTheBodySent.elapsedNow() else null)
        }
    }

    private fun readTheRequest(input: InputStream) {
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) head.append(input.read().toChar())
        val contentLength = head.lines()
            .firstOrNull { it.startsWith(prefix = "content-length:", ignoreCase = true) }
            ?.substringAfter(':')?.trim()?.toInt() ?: 0
        input.readNBytes(contentLength)
    }

    override fun close() {
        listener.close()
    }

    private companion object {
        val WAIT_FOR_THE_CLIENT = 3.seconds
        const val END_OF_STREAM = -1
    }
}
