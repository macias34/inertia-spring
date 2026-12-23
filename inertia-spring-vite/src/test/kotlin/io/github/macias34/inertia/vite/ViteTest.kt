package io.github.macias34.inertia.vite

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText

class ViteTest :
    BehaviorSpec({
        fun buildWith(manifest: String, at: String = ".vite/manifest.json"): Path {
            val buildDirectory = createTempDirectory("vite-build")
            val manifestFile = buildDirectory.resolve(at)
            manifestFile.parent.createDirectories()
            manifestFile.writeText(manifest)

            return buildDirectory
        }

        Given("a build whose entry imports chunks that import each other") {
            val manifest = """
                {
                  "src/main.tsx": { "file": "assets/main.js", "css": ["assets/main.css"], "imports": ["_vendor.js"] },
                  "_vendor.js": { "file": "assets/vendor.js", "css": ["assets/vendor.css"], "imports": ["_shared.js"] },
                  "_shared.js": { "file": "assets/shared.js", "css": ["assets/shared.css"], "imports": ["_vendor.js"] }
                }
            """.trimIndent()
            val vite = Vite(buildDirectory = buildWith(manifest))

            When("the page asks for the tags of the entry") {
                val tags = vite.tags("src/main.tsx")

                Then("the imported styles come first, then the preloads, then the entry script, each once") {
                    tags shouldBe listOf(
                        """<link rel="stylesheet" href="/build/assets/shared.css">""",
                        """<link rel="stylesheet" href="/build/assets/vendor.css">""",
                        """<link rel="stylesheet" href="/build/assets/main.css">""",
                        """<link rel="modulepreload" href="/build/assets/vendor.js">""",
                        """<link rel="modulepreload" href="/build/assets/shared.js">""",
                        """<script type="module" src="/build/assets/main.js"></script>""",
                    ).joinToString(separator = "\n")
                }
            }
        }

        Given("a build served from another path") {
            val buildDirectory = buildWith("""{ "src/main.tsx": { "file": "assets/main.js" } }""")

            When("the base has slashes around it") {
                val tags = Vite(buildDirectory = buildDirectory, base = "/static/").tags("src/main.tsx")

                Then("the script is under that path once") {
                    tags shouldBe """<script type="module" src="/static/assets/main.js"></script>"""
                }
            }

            When("the base is empty") {
                val tags = Vite(buildDirectory = buildDirectory, base = "").tags("src/main.tsx")

                Then("the script is at the root") {
                    tags shouldBe """<script type="module" src="/assets/main.js"></script>"""
                }
            }
        }

        Given("a build whose manifest sits where the Laravel Vite plugin writes it") {
            val manifest = """{ "src/main.tsx": { "file": "assets/main.js" } }"""
            val vite = Vite(buildDirectory = buildWith(manifest = manifest, at = "manifest.json"))

            When("the page asks for the tags") {
                val tags = vite.tags("src/main.tsx")

                Then("the manifest is found there") {
                    tags shouldBe """<script type="module" src="/build/assets/main.js"></script>"""
                }
            }
        }

        Given("a build") {
            val manifest = """
                {
                  "src/main.tsx": { "file": "assets/main.js" },
                  "src/logo.png": { "file": "assets/logo-4f2a.png" }
                }
            """.trimIndent()
            val vite = Vite(buildDirectory = buildWith(manifest))

            When("the plugin asks for the asset version") {
                val version = vite.manifestHash()

                Then("it is the hex SHA-256 of the manifest") {
                    val sha256 = MessageDigest.getInstance("SHA-256").digest(manifest.toByteArray())

                    version shouldBe HexFormat.of().formatHex(sha256)
                }
            }

            When("the page asks for a file of the build") {
                val url = vite.asset("src/logo.png")

                Then("it gets the built copy") {
                    url shouldBe "/build/assets/logo-4f2a.png"
                }
            }

            When("the page asks for a file the build does not have") {
                val failure = shouldThrow<IllegalStateException> { vite.asset("src/missing.png") }

                Then("it fails and names the file") {
                    failure.message.orEmpty() shouldContain "src/missing.png"
                }
            }

            When("the page asks for an entry the build does not have") {
                val failure = shouldThrow<IllegalStateException> { vite.tags("src/missing.tsx") }

                Then("it fails and names the entry") {
                    failure.message.orEmpty() shouldContain "src/missing.tsx"
                }
            }

            When("the page asks for the React refresh preamble") {
                val preamble = vite.reactRefresh()

                Then("there is none, because only the dev server needs it") {
                    preamble shouldBe ""
                }
            }
        }

        Given("no build and no dev server") {
            val missingBuild = createTempDirectory("vite-empty")

            When("the app creates its Vite") {
                val failure = shouldThrow<IllegalStateException> { Vite(buildDirectory = missingBuild) }

                Then("it fails at once and says where the manifest should be") {
                    failure.message.orEmpty() shouldContain missingBuild.resolve(".vite/manifest.json").toString()
                }
            }
        }

        Given("the Vite dev server runs") {
            val vite = Vite(buildDirectory = createTempDirectory("vite-dev"), devServerUrl = "http://localhost:5173/")

            When("the page asks for the tags of a stylesheet and a script") {
                val tags = vite.tags("src/app.css", "src/main.tsx")

                Then("the dev client comes first and everything loads from the server under the base") {
                    tags shouldBe listOf(
                        """<script type="module" src="http://localhost:5173/build/@vite/client"></script>""",
                        """<link rel="stylesheet" href="http://localhost:5173/build/src/app.css">""",
                        """<script type="module" src="http://localhost:5173/build/src/main.tsx"></script>""",
                    ).joinToString(separator = "\n")
                }
            }

            When("the page asks for the React refresh preamble") {
                val preamble = vite.reactRefresh()

                Then("it imports the refresh runtime from the server") {
                    preamble shouldContain "import RefreshRuntime from 'http://localhost:5173/build/@react-refresh'"
                }
            }

            When("the page asks for a file") {
                val url = vite.asset("/src/logo.png")

                Then("the server serves it") {
                    url shouldBe "http://localhost:5173/build/src/logo.png"
                }
            }

            When("the plugin asks for the asset version") {
                val version = vite.manifestHash()

                Then("it is empty, because the dev server reloads the page itself") {
                    version shouldBe ""
                }
            }
        }

        Given("a dev server address with characters that are special in HTML") {
            val vite = Vite(
                buildDirectory = createTempDirectory("vite-dev"),
                devServerUrl = "http://localhost:5173/?a=\"b\"&c=<d>",
            )

            When("the page asks for the tags") {
                val tags = vite.tags("src/main.tsx")

                Then("the attribute values are escaped") {
                    tags shouldContain "&#34;b&#34;&amp;c=&lt;d&gt;"
                }
            }
        }

        Given("a manifest that is no file, read from a classpath resource") {
            val manifest = """{ "src/main.tsx": { "file": "assets/main.js", "css": ["assets/main.css"] } }"""
            val vite = Vite.ofManifest(
                manifest = manifest.toByteArray(),
                source = "classpath:/manifest.json",
                base = "/b/",
            )

            When("the page asks for the tags and the asset version") {
                val tags = vite.tags("src/main.tsx")
                val version = vite.manifestHash()

                Then("the tags are those of the build under the base") {
                    tags shouldBe listOf(
                        """<link rel="stylesheet" href="/b/assets/main.css">""",
                        """<script type="module" src="/b/assets/main.js"></script>""",
                    ).joinToString("\n")
                }

                Then("the hash is the SHA-256 of the manifest bytes") {
                    version shouldBe HexFormat.of().formatHex(
                        MessageDigest.getInstance("SHA-256").digest(manifest.toByteArray()),
                    )
                }
            }

            When("the page asks for an entry the manifest lacks") {
                Then("the failure names the source of the manifest") {
                    shouldThrow<IllegalStateException> { vite.tags("src/other.tsx") }
                        .message shouldContain "classpath:/manifest.json"
                }
            }
        }

        Given("a dev server made without a build directory") {
            val vite = Vite.ofDevServer(url = "http://localhost:5173/")

            When("the page asks for the tags and the preamble") {
                Then("they come from the server") {
                    vite.tags("src/main.tsx") shouldContain "http://localhost:5173/build/src/main.tsx"
                    vite.reactRefresh() shouldContain "http://localhost:5173/build/@react-refresh"
                    vite.manifestHash() shouldBe ""
                }
            }
        }
    })
