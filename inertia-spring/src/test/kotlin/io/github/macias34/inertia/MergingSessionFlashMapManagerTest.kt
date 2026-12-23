package io.github.macias34.inertia

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.mock.web.MockHttpSession
import org.springframework.web.servlet.FlashMap
import org.springframework.web.servlet.support.SessionFlashMapManager
import org.springframework.web.util.UriComponentsBuilder

class MergingSessionFlashMapManagerTest :
    BehaviorSpec({
        Given("a session that holds Note archived., flashed for /notes") {
            fun sessionWithNoteArchived() = FlashedSession().apply {
                flash(location = "/notes", values = mapOf("message" to "Note archived."))
            }

            When("another request flashes an error for /notes") {
                val session = sessionWithNoteArchived()
                session.flash(location = "/notes", values = mapOf("error" to "The note is already archived."))

                Then("the session holds one map for /notes, with the message and the error") {
                    session.storedFlashMaps() shouldBe listOf(
                        StoredFlashMap(
                            target = "/notes",
                            values = mapOf("message" to "Note archived.", "error" to "The note is already archived."),
                        ),
                    )
                }
            }

            When("another request flashes Note saved. for /notes") {
                val session = sessionWithNoteArchived()
                session.flash(location = "/notes", values = mapOf("message" to "Note saved."))

                Then("the session holds one map for /notes, with the later message") {
                    session.storedFlashMaps() shouldBe listOf(
                        StoredFlashMap(target = "/notes", values = mapOf("message" to "Note saved.")),
                    )
                }
            }

            When("another request flashes an error for /notes?page=2") {
                val session = sessionWithNoteArchived()
                session.flash(location = "/notes?page=2", values = mapOf("error" to "The note is already archived."))

                Then("the session holds the two maps apart") {
                    session.storedFlashMaps() shouldBe listOf(
                        StoredFlashMap(target = "/notes", values = mapOf("message" to "Note archived.")),
                        StoredFlashMap(
                            target = "/notes?page=2",
                            values = mapOf("error" to "The note is already archived."),
                        ),
                    )
                }
            }

            When("another request flashes an error for /archive") {
                val session = sessionWithNoteArchived()
                session.flash(location = "/archive", values = mapOf("error" to "The note is already archived."))

                Then("the session holds the two maps apart") {
                    session.storedFlashMaps() shouldBe listOf(
                        StoredFlashMap(target = "/notes", values = mapOf("message" to "Note archived.")),
                        StoredFlashMap(target = "/archive", values = mapOf("error" to "The note is already archived.")),
                    )
                }
            }
        }

        Given("a session that holds Note archived., flashed for /notes, which has expired") {
            When("another request flashes an error for /notes") {
                val session = FlashedSession()
                val noteArchived = session.flash(location = "/notes", values = mapOf("message" to "Note archived."))
                noteArchived.expirationTime = System.currentTimeMillis() - ONE_SECOND_IN_MILLIS
                session.flash(location = "/notes", values = mapOf("error" to "The note is already archived."))

                Then("the session holds the two maps apart, so the error does not come with the expired message") {
                    session.storedFlashMaps() shouldBe listOf(
                        StoredFlashMap(target = "/notes", values = mapOf("message" to "Note archived.")),
                        StoredFlashMap(target = "/notes", values = mapOf("error" to "The note is already archived.")),
                    )
                }
            }
        }

        Given("a session that holds the flash success Note archived. and a title error, flashed for /notes") {
            fun sessionWithNoteArchivedAndATitleError() = FlashedSession().apply {
                flash(
                    location = "/notes",
                    values = mapOf(
                        FlashKey.FLASH_DATA to """{"success":"Note archived."}""",
                        FlashKey.ERRORS to """{"default":{"title":["Required"]}}""",
                    ),
                )
            }

            When("another request flashes the error The note is already archived. and a body error for /notes") {
                val session = sessionWithNoteArchivedAndATitleError()
                session.flash(
                    location = "/notes",
                    values = mapOf(
                        FlashKey.FLASH_DATA to """{"error":"The note is already archived."}""",
                        FlashKey.ERRORS to """{"default":{"body":["Required"]}}""",
                    ),
                )
                val stored = session.storedFlashMaps().single()

                Then("the flash data holds the success and the error") {
                    json(stored.values.getValue(FlashKey.FLASH_DATA) as String) shouldBe json(
                        """{"success":"Note archived.","error":"The note is already archived."}""",
                    )
                }

                Then("the errors are the later request's, whole") {
                    stored.values[FlashKey.ERRORS] shouldBe """{"default":{"body":["Required"]}}"""
                }
            }

            When("another request flashes the success Note saved. for /notes") {
                val session = sessionWithNoteArchivedAndATitleError()
                session.flash(
                    location = "/notes",
                    values = mapOf(FlashKey.FLASH_DATA to """{"success":"Note saved."}"""),
                )
                val stored = session.storedFlashMaps().single()

                Then("the flash data holds the later success") {
                    json(stored.values.getValue(FlashKey.FLASH_DATA) as String) shouldBe
                        json("""{"success":"Note saved."}""")
                }

                Then("the title error stays") {
                    stored.values[FlashKey.ERRORS] shouldBe """{"default":{"title":["Required"]}}"""
                }
            }
        }
    })

private data class StoredFlashMap(val target: String, val values: Map<String, Any?>)

private class FlashedSession {
    private val session = MockHttpSession()
    private val flashMapManager = MergingSessionFlashMapManager()

    fun flash(location: String, values: Map<String, String>): FlashMap {
        val target = UriComponentsBuilder.fromUriString(location).build()
        val flashMap = FlashMap()
        flashMap.targetRequestPath = target.path
        flashMap.addTargetRequestParams(target.queryParams)
        flashMap.putAll(values)

        val request = MockHttpServletRequest("POST", "/form")
        request.setSession(session)
        flashMapManager.saveOutputFlashMap(flashMap, request, MockHttpServletResponse())

        return flashMap
    }

    fun storedFlashMaps(): List<StoredFlashMap> {
        val flashMaps = (session.getAttribute(FLASH_MAPS_ATTRIBUTE) as? List<*>).orEmpty()

        return flashMaps.filterIsInstance<FlashMap>().map { flashMap ->
            StoredFlashMap(target = flashMap.targetLocation(), values = flashMap.toMap())
        }
    }
}

private fun FlashMap.targetLocation(): String =
    UriComponentsBuilder.fromPath(targetRequestPath.orEmpty()).queryParams(targetRequestParams).build().toUriString()

private val FLASH_MAPS_ATTRIBUTE = SessionFlashMapManager::class.java.name + ".FLASH_MAPS"

private const val ONE_SECOND_IN_MILLIS = 1000L
