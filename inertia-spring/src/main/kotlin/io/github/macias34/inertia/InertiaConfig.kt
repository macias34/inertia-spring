package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.kotlinModule

public class InertiaConfig(
    public val rootView: RootView,
    public val version: (HttpServletRequest) -> String = { "" },
    public val url: (HttpServletRequest) -> String = { request -> request.pathAndQuery() },
    public val encryptHistory: Boolean = false,
    public val storePreviousUrl: Boolean = false,
    public val jsonMapper: JsonMapper = defaultJsonMapper(),
)

internal fun defaultJsonMapper(): JsonMapper = JsonMapper.builder().addModule(kotlinModule()).build()
