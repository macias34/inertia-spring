package io.github.macias34.inertia.vite

import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import kotlin.io.path.isRegularFile
import kotlin.io.path.readBytes

internal class Chunk(val file: String, val css: List<String> = emptyList(), val imports: List<String> = emptyList())

internal class Manifest(val source: String, val chunks: Map<String, Chunk>, val hash: String) {
    fun entry(name: String): Chunk = chunks[name]
        ?: error("vite: $name isn't in the manifest $source: add it to the plugin's input and build again")

    fun asset(name: String): Chunk = chunks[name]
        ?: error("vite: $name isn't in the manifest $source: add it to the plugin's assets and build again")

    companion object {
        private val json = JsonMapper.builder().build()

        fun readFrom(buildDirectory: Path): Manifest {
            val path = manifestPathIn(buildDirectory)
            check(path.isRegularFile()) {
                "vite: the manifest can't be read at $path: run `npm run build`, or give Vite the dev server URL"
            }

            return of(raw = path.readBytes(), source = path.toString())
        }

        fun of(raw: ByteArray, source: String): Manifest = Manifest(
            source = source,
            chunks = chunksIn(manifest = json.readTree(raw), source = source),
            hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw)),
        )

        private fun chunksIn(manifest: JsonNode, source: String): Map<String, Chunk> =
            manifest.properties().associate { (name, chunk) ->
                val file = chunk.get("file")?.asString()
                checkNotNull(file) { "vite: $name has no file in the manifest $source" }

                name to Chunk(file = file, css = chunk.namesIn("css"), imports = chunk.namesIn("imports"))
            }

        private fun JsonNode.namesIn(field: String): List<String> = path(field).values().map { it.asString() }

        private fun manifestPathIn(buildDirectory: Path): Path {
            val current = buildDirectory.resolve(".vite/manifest.json")
            val whereTheLaravelPluginWritesIt = buildDirectory.resolve("manifest.json")
            val onlyTheLaravelPluginsExists = !current.isRegularFile() && whereTheLaravelPluginWritesIt.isRegularFile()

            return if (onlyTheLaravelPluginsExists) whereTheLaravelPluginWritesIt else current
        }
    }
}
