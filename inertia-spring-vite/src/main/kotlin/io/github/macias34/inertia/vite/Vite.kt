package io.github.macias34.inertia.vite

import java.nio.file.Path

public class Vite private constructor(private val assets: Assets, base: String) {
    public val base: String = baseOf(base)

    public constructor(buildDirectory: Path, devServerUrl: String? = null, base: String = "/build") : this(
        assets = devServerUrl
            ?.let { FromTheDevServer(url = it.trimEnd('/') + baseOf(base)) }
            ?: FromTheBuild(manifest = Manifest.readFrom(buildDirectory)),
        base = base,
    )

    public fun tags(vararg entries: String): String = when (val assets = assets) {
        is FromTheDevServer -> devServerTags(devServer = assets.url, entries = entries.toList())
        is FromTheBuild -> builtTags(manifest = assets.manifest, entries = entries.toList())
    }

    public fun reactRefresh(): String = when (val assets = assets) {
        is FromTheDevServer -> """
            <script type="module">
            import RefreshRuntime from '${escaped(assets.url)}/@react-refresh'
            RefreshRuntime.injectIntoGlobalHook(window)
            window.${'$'}RefreshReg${'$'} = () => {}
            window.${'$'}RefreshSig${'$'} = () => (type) => type
            window.__vite_plugin_react_preamble_installed__ = true
            </script>
        """.trimIndent()

        is FromTheBuild -> ""
    }

    public fun asset(path: String): String = when (val assets = assets) {
        is FromTheDevServer -> "${assets.url}/${path.trimStart('/')}"
        is FromTheBuild -> builtUrl(assets.manifest.asset(path.trimStart('/')).file)
    }

    public fun manifestHash(): String = when (val assets = assets) {
        is FromTheDevServer -> ""
        is FromTheBuild -> assets.manifest.hash
    }

    private fun devServerTags(devServer: String, entries: List<String>): String = buildList {
        add(script(src = "$devServer/@vite/client"))
        entries.forEach { entry ->
            val url = "$devServer/$entry"
            add(if (isStylesheet(entry)) stylesheet(href = url) else script(src = url))
        }
    }.joinToString(separator = "\n")

    private fun builtTags(manifest: Manifest, entries: List<String>): String {
        val loaded = Loaded()
        entries.forEach { name ->
            val entry = manifest.entry(name)
            loaded.collect(manifest = manifest, key = name, visited = mutableSetOf())
            if (isStylesheet(entry.file)) loaded.stylesheets.add(entry.file) else loaded.scripts.add(entry.file)
        }

        return buildList {
            loaded.stylesheets.forEach { add(stylesheet(href = builtUrl(it))) }
            (loaded.preloads - loaded.scripts).forEach { add(modulePreload(href = builtUrl(it))) }
            loaded.scripts.forEach { add(script(src = builtUrl(it))) }
        }.joinToString(separator = "\n")
    }

    private fun builtUrl(file: String): String = "$base/$file"

    private fun script(src: String): String = """<script type="module" src="${escaped(src)}"></script>"""

    private fun stylesheet(href: String): String = """<link rel="stylesheet" href="${escaped(href)}">"""

    private fun modulePreload(href: String): String = """<link rel="modulepreload" href="${escaped(href)}">"""

    private sealed interface Assets

    private class FromTheDevServer(val url: String) : Assets

    private class FromTheBuild(val manifest: Manifest) : Assets

    private class Loaded {
        val stylesheets = linkedSetOf<String>()
        val preloads = linkedSetOf<String>()
        val scripts = linkedSetOf<String>()

        fun collect(manifest: Manifest, key: String, visited: MutableSet<String>) {
            val alreadyVisited = !visited.add(key)
            if (alreadyVisited) return

            val chunk = manifest.chunks[key] ?: return
            chunk.imports.forEach { imported ->
                manifest.chunks[imported]?.let { preloads.add(it.file) }
                collect(manifest = manifest, key = imported, visited = visited)
            }
            stylesheets.addAll(chunk.css)
        }
    }

    public companion object {
        public fun ofManifest(manifest: ByteArray, source: String, base: String = "/build"): Vite =
            Vite(assets = FromTheBuild(manifest = Manifest.of(raw = manifest, source = source)), base = base)

        public fun ofDevServer(url: String, base: String = "/build"): Vite =
            Vite(assets = FromTheDevServer(url = url.trimEnd('/') + baseOf(base)), base = base)

        private fun baseOf(base: String): String =
            base.trim('/').let { trimmed -> if (trimmed.isEmpty()) "" else "/$trimmed" }

        private val STYLESHEET_EXTENSIONS = listOf(".css", ".scss", ".sass", ".less", ".styl", ".pcss")

        private fun isStylesheet(path: String): Boolean = STYLESHEET_EXTENSIONS.any { path.endsWith(it) }

        private fun escaped(value: String): String = value
            .replace(oldValue = "&", newValue = "&amp;")
            .replace(oldValue = "<", newValue = "&lt;")
            .replace(oldValue = ">", newValue = "&gt;")
            .replace(oldValue = "\"", newValue = "&#34;")
            .replace(oldValue = "'", newValue = "&#39;")
    }
}
