package io.github.macias34.inertia.conformance

import org.springframework.beans.factory.getBean
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.ApplicationListener
import java.io.File
import kotlin.concurrent.thread

private const val REACT_PORT = 13716

class TestApp(val packageName: String, val port: Int, val dist: File) {
    companion object {
        fun fromEnvironment(): TestApp {
            val checkout = System.getenv("INERTIA_CHECKOUT")
                ?: error("Set INERTIA_CHECKOUT to a built inertiajs/inertia checkout (scripts/prepare-inertia.sh)")
            val packageName = System.getenv("PACKAGE") ?: "react"
            return TestApp(
                packageName = packageName,
                port = System.getenv("PORT")?.toInt() ?: REACT_PORT,
                dist = File(checkout, "packages/$packageName/test-app/dist"),
            )
        }
    }
}

private class AnnounceWhenWarm : ApplicationListener<ApplicationReadyEvent> {
    override fun onApplicationEvent(event: ApplicationReadyEvent) {
        val testApp = event.applicationContext.getBean<TestApp>()
        thread {
            warmUp(testApp)
            showServerStatus(packageName = testApp.packageName, port = testApp.port)
        }
    }
}

fun main(args: Array<String>) {
    SpringApplicationBuilder(ConformanceApplication::class.java)
        .listeners(AnnounceWhenWarm())
        .run(*args)
}
