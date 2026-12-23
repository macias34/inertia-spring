package io.github.macias34.inertia.precognition

import jakarta.servlet.ServletOutputStream
import jakarta.servlet.WriteListener
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import jakarta.servlet.http.HttpServletResponseWrapper
import org.apache.commons.logging.Log
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import java.io.PrintWriter

internal class PrecognitionResponse(
    private val request: HttpServletRequest,
    response: HttpServletResponse,
    private val log: Log,
) : HttpServletResponseWrapper(response) {
    private var answerIsPrepared = false
    private var answerIsReplaced = false
    private var outputStream: ServletOutputStream? = null
    private var writer: PrintWriter? = null

    fun finish() {
        prepareTheAnswer(status)
    }

    override fun getOutputStream(): ServletOutputStream =
        outputStream ?: PreparingOutputStream(super.getOutputStream()).also { outputStream = it }

    override fun getWriter(): PrintWriter = writer ?: PreparingWriter(super.getWriter()).also { writer = it }

    override fun flushBuffer() {
        if (outputGoesOut(status)) super.flushBuffer()
    }

    override fun sendError(sc: Int) {
        if (outputGoesOut(sc)) super.sendError(sc)
    }

    override fun sendError(sc: Int, msg: String?) {
        if (outputGoesOut(sc)) super.sendError(sc, msg)
    }

    override fun sendRedirect(location: String) {
        if (outputGoesOut(SC_FOUND)) super.sendRedirect(location)
    }

    override fun sendRedirect(location: String, sc: Int) {
        if (outputGoesOut(sc)) super.sendRedirect(location, sc)
    }

    override fun sendRedirect(location: String, clearBuffer: Boolean) {
        if (outputGoesOut(SC_FOUND)) super.sendRedirect(location, clearBuffer)
    }

    override fun sendRedirect(location: String, sc: Int, clearBuffer: Boolean) {
        if (outputGoesOut(sc)) super.sendRedirect(location, sc, clearBuffer)
    }

    override fun reset() {
        super.reset()
        answerIsPrepared = false
    }

    private fun outputGoesOut(status: Int): Boolean {
        prepareTheAnswer(status)

        return !answerIsReplaced
    }

    private fun prepareTheAnswer(status: Int) {
        val answerCanStillChange = !answerIsPrepared && !isCommitted
        if (!answerCanStillChange) return
        answerIsPrepared = true

        if (precognitiveHandlerWentPastItsInput(status)) answerThatThePrecognitiveHandlerWentPastItsInput()
        markAsPrecognitionAnswer()
    }

    private fun precognitiveHandlerWentPastItsInput(status: Int): Boolean {
        val precognitiveHandlerRuns = request.precognitiveHandlerRuns
        val stopWasSwallowed = request.wasStoppedPrecognitively
        val answerIsNoRefusal = status < FIRST_ERROR_STATUS

        return precognitiveHandlerRuns && (stopWasSwallowed || answerIsNoRefusal)
    }

    private fun answerThatThePrecognitiveHandlerWentPastItsInput() {
        log.error(PRECOGNITIVE_HANDLER_WENT_PAST_ITS_INPUT)

        super.reset()
        super.setStatus(HttpStatus.INTERNAL_SERVER_ERROR.value())
        super.setContentType("text/plain;charset=UTF-8")
        markAsPrecognitionAnswer()
        super.getOutputStream().apply {
            write(PRECOGNITIVE_HANDLER_WENT_PAST_ITS_INPUT.encodeToByteArray())
            flush()
        }
        answerIsReplaced = true
    }

    private fun markAsPrecognitionAnswer() {
        val alreadyVariesOnPrecognition = getHeaders(HttpHeaders.VARY)
            .flatMap { it.split(',') }
            .any { it.trim().equals(other = PRECOGNITION_HEADER, ignoreCase = true) }
        if (!alreadyVariesOnPrecognition) addHeader(HttpHeaders.VARY, PRECOGNITION_HEADER)

        val precognitionHeaderIsMissing = request.isPrecognitive && !containsHeader(PRECOGNITION_HEADER)
        if (precognitionHeaderIsMissing) setHeader(PRECOGNITION_HEADER, "true")
    }

    private inner class PreparingOutputStream(private val output: ServletOutputStream) : ServletOutputStream() {
        override fun isReady(): Boolean = output.isReady

        override fun setWriteListener(writeListener: WriteListener) {
            output.setWriteListener(writeListener)
        }

        override fun write(b: Int) {
            if (outputGoesOut(status)) output.write(b)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            if (outputGoesOut(status)) output.write(b, off, len)
        }

        override fun flush() {
            if (outputGoesOut(status)) output.flush()
        }

        override fun close() {
            if (outputGoesOut(status)) output.close()
        }
    }

    private inner class PreparingWriter(output: PrintWriter) : PrintWriter(output) {
        override fun write(c: Int) {
            if (outputGoesOut(status)) super.write(c)
        }

        override fun write(buf: CharArray, off: Int, len: Int) {
            if (outputGoesOut(status)) super.write(buf, off, len)
        }

        override fun write(s: String, off: Int, len: Int) {
            if (outputGoesOut(status)) super.write(s, off, len)
        }

        override fun println() {
            if (outputGoesOut(status)) super.println()
        }

        override fun flush() {
            if (outputGoesOut(status)) super.flush()
        }

        override fun close() {
            if (outputGoesOut(status)) super.close()
        }
    }
}

private const val FIRST_ERROR_STATUS = 400
private const val PRECOGNITIVE_HANDLER_WENT_PAST_ITS_INPUT =
    "A Precognition request reached the body of a @Precognitive handler: PrecognitionAdvisor did not stop it " +
        "before the body. Register PrecognitionAdvisor with an auto-proxy creator, let Spring create the controller, " +
        "keep its class and request-mapping methods open (Kotlin: plugin.spring), and do not catch the stop that " +
        "ends a Precognition request (runCatching, catch (e: Exception))"
