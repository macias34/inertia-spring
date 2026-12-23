package io.github.macias34.inertia.validation

import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.MessageSource
import org.springframework.context.MessageSourceResolvable
import org.springframework.context.NoSuchMessageException
import org.springframework.web.servlet.support.RequestContextUtils
import java.util.Locale

internal class MessagesOfTheApp(request: HttpServletRequest) {
    private val messageSource: MessageSource? = RequestContextUtils.findWebApplicationContext(request)

    private val locale: Locale = RequestContextUtils.getLocale(request)

    fun of(error: MessageSourceResolvable): String {
        val message = try {
            messageSource?.getMessage(error, locale) ?: error.defaultMessage
        } catch (_: NoSuchMessageException) {
            null
        }

        return message ?: error.leastSpecificCode()
    }

    private fun MessageSourceResolvable.leastSpecificCode(): String = codes?.lastOrNull().orEmpty()
}
