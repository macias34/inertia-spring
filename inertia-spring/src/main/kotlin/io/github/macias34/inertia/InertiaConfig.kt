package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest
import org.springframework.validation.SmartValidator
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.kotlinModule
import kotlin.time.Clock

public class InertiaConfig(
    public val rootView: RootView,
    public val version: (HttpServletRequest) -> String = { "" },
    public val url: (HttpServletRequest) -> String = { request -> request.pathAndQuery() },
    public val share: PropsBuilder.(HttpServletRequest) -> Unit = {},
    public val encryptHistory: Boolean = false,
    public val preserveBigIntegers: Boolean = false,
    public val allErrors: Boolean = false,
    public val storePreviousUrl: Boolean = false,
    public val ssr: SsrGateway? = null,
    public val clock: Clock = Clock.System,
    public val jsonMapper: JsonMapper = defaultJsonMapper(),
    public val validator: SmartValidator? = null,
)

internal fun defaultJsonMapper(): JsonMapper = JsonMapper.builder().addModule(kotlinModule()).build()
