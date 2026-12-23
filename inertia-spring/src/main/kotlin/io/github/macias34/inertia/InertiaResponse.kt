package io.github.macias34.inertia

import jakarta.servlet.ServletOutputStream
import jakarta.servlet.WriteListener
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import jakarta.servlet.http.HttpServletResponseWrapper
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import java.io.PrintWriter
import java.io.Writer

internal class InertiaResponse(private val request: HttpServletRequest, response: HttpServletResponse) :
    HttpServletResponseWrapper(response) {
    private val visit = InertiaRequest(request)
    private var answerIsPrepared = false
    private var answerIsReplaced = false
    private var redirectIsSent = false
    private val answerIsFinal: Boolean get() = answerIsReplaced || redirectIsSent
    private var outputStream: ServletOutputStream? = null
    private var writer: PrintWriter? = null

    fun finish() {
        if (answersAnEmptyOkToAnInertiaVisitWithASession()) sendTheClientBack()
        prepareTheAnswer()
    }

    override fun getOutputStream(): ServletOutputStream =
        outputStream ?: outputStreamForTheRoute().also { outputStream = it }

    override fun getWriter(): PrintWriter = writer ?: writerForTheRoute().also { writer = it }

    override fun flushBuffer() {
        if (outputGoesOut()) super.flushBuffer()
    }

    override fun sendError(sc: Int) {
        if (answerIsFinal) return
        super.setStatus(sc)
        if (outputGoesOut()) super.sendError(sc)
    }

    override fun sendError(sc: Int, msg: String?) {
        if (answerIsFinal) return
        super.setStatus(sc)
        if (outputGoesOut()) super.sendError(sc, msg)
    }

    override fun sendRedirect(location: String) {
        redirect(location = location, sc = SC_FOUND, clearBuffer = true)
    }

    override fun sendRedirect(location: String, sc: Int) {
        redirect(location = location, sc = sc, clearBuffer = true)
    }

    override fun sendRedirect(location: String, clearBuffer: Boolean) {
        redirect(location = location, sc = SC_FOUND, clearBuffer = clearBuffer)
    }

    override fun sendRedirect(location: String, sc: Int, clearBuffer: Boolean) {
        redirect(location = location, sc = sc, clearBuffer = clearBuffer)
    }

    override fun reset() {
        super.reset()
        answerIsPrepared = false
    }

    private fun answersAnEmptyOkToAnInertiaVisitWithASession(): Boolean {
        val nothingWasSentYet = !answerIsPrepared && !isCommitted
        val answersAnEmptyOk = nothingWasSentYet && status == SC_OK
        if (!visit.isInertia || !answersAnEmptyOk) return false

        val browserKeepsASession = request.getSession(false) != null
        return browserKeepsASession
    }

    private fun sendTheClientBack() {
        super.setStatus(SC_FOUND)
        super.setHeader(HttpHeaders.LOCATION, request.backUrl())
    }

    private fun redirect(location: String, sc: Int, clearBuffer: Boolean) {
        if (answerIsFinal) return
        if (isCommitted) return super.sendRedirect(location, sc, clearBuffer)

        super.setStatus(sc)
        super.setHeader(HttpHeaders.LOCATION, location)
        if (clearBuffer) super.resetBuffer()
        answerIsPrepared = false
        if (outputGoesOut()) sendTheRedirect()
    }

    private fun sendTheRedirect() {
        super.flushBuffer()
        redirectIsSent = true
    }

    private fun outputGoesOut(): Boolean {
        prepareTheAnswer()

        return !answerIsFinal
    }

    private fun prepareTheAnswer() {
        val answerCanStillChange = !answerIsPrepared && !isCommitted
        if (!answerCanStillChange) return
        answerIsPrepared = true

        varyOnInertia()
        placeTheClientIsSentTo()?.let { location -> request.saveFlashFor(location = location, response = this) }
        if (visit.isInertia) adaptTheAnswerForTheClient()
    }

    private fun placeTheClientIsSentTo(): String? {
        val location = getHeader(HttpHeaders.LOCATION)
        val inertiaLocation = getHeader(InertiaHeaders.LOCATION)
        val redirects = status in redirectStatuses
        val sendsTheClientToALocation = status == SC_CONFLICT && inertiaLocation != null
        val sendsTheClientAway = redirects || sendsTheClientToALocation

        return if (sendsTheClientAway) location ?: inertiaLocation else null
    }

    private fun adaptTheAnswerForTheClient() {
        val location = getHeader(HttpHeaders.LOCATION).orEmpty()
        val redirectsToAFragment = status in redirectStatuses && '#' in location
        val answersWithAFragmentRedirect = redirectsToAFragment && !visit.isPrefetch
        val redirectsWithA302AfterAMethodTheClientWouldRepeat =
            status == SC_FOUND && request.method in methodsTheClientRepeatsOnA302

        when {
            answersWithAFragmentRedirect -> answerWithAFragmentRedirect(location)
            redirectsWithA302AfterAMethodTheClientWouldRepeat -> super.setStatus(SC_SEE_OTHER)
        }
    }

    private fun answerWithAFragmentRedirect(location: String) {
        val cookies = getHeaders(HttpHeaders.SET_COOKIE).toList()

        super.reset()
        cookies.forEach { cookie -> super.addHeader(HttpHeaders.SET_COOKIE, cookie) }
        super.setStatus(SC_CONFLICT)
        super.setHeader(InertiaHeaders.REDIRECT, location)
        super.setHeader(HttpHeaders.VARY, InertiaHeaders.INERTIA)
        answerIsReplaced = true
    }

    private fun outputStreamForTheRoute(): ServletOutputStream =
        if (answerIsFinal) DiscardingOutputStream() else PreparingOutputStream(super.getOutputStream())

    private fun writerForTheRoute(): PrintWriter =
        if (answerIsFinal) PrintWriter(Writer.nullWriter()) else PreparingWriter(super.getWriter())

    private inner class PreparingOutputStream(private val output: ServletOutputStream) : ServletOutputStream() {
        override fun isReady(): Boolean = output.isReady

        override fun setWriteListener(writeListener: WriteListener) {
            output.setWriteListener(writeListener)
        }

        override fun write(b: Int) {
            if (outputGoesOut()) output.write(b)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            if (outputGoesOut()) output.write(b, off, len)
        }

        override fun flush() {
            if (outputGoesOut()) output.flush()
        }

        override fun close() {
            if (outputGoesOut()) output.close()
        }
    }

    private inner class PreparingWriter(output: PrintWriter) : PrintWriter(output) {
        override fun write(c: Int) {
            if (outputGoesOut()) super.write(c)
        }

        override fun write(buf: CharArray, off: Int, len: Int) {
            if (outputGoesOut()) super.write(buf, off, len)
        }

        override fun write(s: String, off: Int, len: Int) {
            if (outputGoesOut()) super.write(s, off, len)
        }

        override fun println() {
            if (outputGoesOut()) super.println()
        }

        override fun flush() {
            if (outputGoesOut()) super.flush()
        }

        override fun close() {
            if (outputGoesOut()) super.close()
        }
    }
}

internal fun HttpServletResponse.varyOnInertia() {
    val varies = getHeaders(HttpHeaders.VARY)
        .flatMap { it.split(',') }
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    val alreadyVariesOnInertia = varies.any { it.equals(other = InertiaHeaders.INERTIA, ignoreCase = true) }
    val vary = if (alreadyVariesOnInertia) varies else varies + InertiaHeaders.INERTIA

    setHeader(HttpHeaders.VARY, vary.joinToString(separator = ", "))
}

private class DiscardingOutputStream : ServletOutputStream() {
    override fun isReady(): Boolean = true

    override fun setWriteListener(writeListener: WriteListener) {
        writeListener.onWritePossible()
    }

    override fun write(b: Int) = Unit

    override fun write(b: ByteArray, off: Int, len: Int) = Unit
}

private val redirectStatuses = setOf(
    HttpStatus.CREATED,
    HttpStatus.MOVED_PERMANENTLY,
    HttpStatus.FOUND,
    HttpStatus.SEE_OTHER,
    HttpStatus.TEMPORARY_REDIRECT,
    HttpStatus.PERMANENT_REDIRECT,
).map { it.value() }.toSet()

private val methodsTheClientRepeatsOnA302 = setOf("PUT", "PATCH", "DELETE", "QUERY")
