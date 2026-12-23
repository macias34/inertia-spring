package io.github.macias34.inertia.boot

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties("inertia")
public class InertiaProperties(
    public val rootView: String = "classpath:/templates/inertia.html",
    public val encryptHistory: Boolean = false,
    public val allErrors: Boolean = false,
    public val storePreviousUrl: Boolean = false,
    public val preserveBigIntegers: Boolean = false,
    public val ssr: Ssr = Ssr(),
    public val vite: Vite = Vite(),
) {
    public class Ssr(
        public val enabled: Boolean = false,
        public val url: String = "http://127.0.0.1:13714",
        public val hotUrl: String? = null,
        public val timeout: Duration = Duration.ofSeconds(SSR_TIMEOUT_SECONDS),
        public val throwOnError: Boolean = false,
    )

    public class Vite(
        public val devServerUrl: String? = null,
        public val manifest: String = "classpath:/static/build/.vite/manifest.json",
        public val base: String = "/build/",
        public val entry: String = "src/main.tsx",
        public val reactRefresh: Boolean = true,
    )
}

private const val SSR_TIMEOUT_SECONDS = 5L
