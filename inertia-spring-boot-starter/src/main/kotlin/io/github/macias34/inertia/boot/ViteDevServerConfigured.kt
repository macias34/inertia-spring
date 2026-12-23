package io.github.macias34.inertia.boot

import org.springframework.boot.autoconfigure.condition.ConditionOutcome
import org.springframework.boot.autoconfigure.condition.SpringBootCondition
import org.springframework.context.annotation.ConditionContext
import org.springframework.core.type.AnnotatedTypeMetadata

internal class ViteDevServerConfigured : SpringBootCondition() {
    override fun getMatchOutcome(context: ConditionContext, metadata: AnnotatedTypeMetadata): ConditionOutcome {
        val devServerUrl = context.environment.getProperty("inertia.vite.dev-server-url")
        val devServerIsConfigured = !devServerUrl.isNullOrBlank()

        return if (devServerIsConfigured) {
            ConditionOutcome.match("inertia.vite.dev-server-url is set")
        } else {
            ConditionOutcome.noMatch("inertia.vite.dev-server-url is unset, empty or blank")
        }
    }
}
