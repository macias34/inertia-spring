package io.github.macias34.inertia

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import org.slf4j.LoggerFactory

fun <T> recordingErrors(block: () -> T): Pair<T, List<String>> {
    val logger = LoggerFactory.getLogger("io.github.macias34.inertia") as Logger
    val appender = ListAppender<ILoggingEvent>().apply { start() }
    logger.addAppender(appender)

    try {
        val result = block()
        val errors = appender.list.filter { it.level == Level.ERROR }.map { it.formattedMessage }
        return result to errors
    } finally {
        logger.detachAppender(appender)
    }
}
