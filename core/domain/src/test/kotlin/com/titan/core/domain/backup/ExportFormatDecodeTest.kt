package com.titan.core.domain.backup

import com.titan.core.domain.backup.model.BackupTable
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.ImportError
import com.titan.core.domain.backup.model.PreferencesPayload
import com.titan.core.domain.backup.model.SessionPetClaimRow
import com.titan.core.domain.backup.model.WorkoutSetRow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.io.InputStream

/** Every way [ExportFormat.decode] refuses a document, and the one way it does not. */
class ExportFormatDecodeTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val json = Json {
        encodeDefaults = true
        explicitNulls = true
    }

    @Test
    fun `a newer schema version is refused for being another version`() {
        val decoded = ExportFormat.decode(source(documentAtVersion(ExportDocument.SCHEMA_VERSION + 1)))

        assertEquals(
            refusal(
                ImportError.UnsupportedSchemaVersion(
                    found = ExportDocument.SCHEMA_VERSION + 1,
                    supported = ExportDocument.SCHEMA_VERSION,
                ),
            ),
            decoded,
        )
    }

    @Test
    fun `an older schema version with no up-converter is refused as well`() {
        val decoded = ExportFormat.decode(source(documentAtVersion(0)))

        assertEquals(
            refusal(ImportError.UnsupportedSchemaVersion(found = 0, supported = ExportDocument.SCHEMA_VERSION)),
            decoded,
        )
    }

    @Test
    fun `text that is not JSON is malformed`() {
        assertMalformed(ExportFormat.decode(source("not a document")))
    }

    @Test
    fun `an empty document is malformed`() {
        assertMalformed(ExportFormat.decode(source("")))
    }

    @Test
    fun `a JSON array is not a document`() {
        assertMalformed(ExportFormat.decode(source("[]")))
    }

    @Test
    fun `JSON without a version is malformed rather than assumed to be current`() {
        val decoded = ExportFormat.decode(source("""{"exported_at":1,"app_version":"x"}"""))

        val error = assertMalformed(decoded)
        assertTrue("the message should name the key: ${error.reason}", error.reason.contains("schema_version"))
    }

    @Test
    fun `a version that is not a number is malformed`() {
        assertMalformed(ExportFormat.decode(source("""{"schema_version":"one"}""")))
    }

    @Test
    fun `a document at this version whose envelope is wrong is malformed`() {
        assertMalformed(
            ExportFormat.decode(
                source("""{"schema_version":${ExportDocument.SCHEMA_VERSION},"exported_at":"yesterday"}"""),
            ),
        )
    }

    @Test
    fun `a document with no preferences is malformed`() {
        assertMalformed(
            ExportFormat.decode(
                source("""{"schema_version":${ExportDocument.SCHEMA_VERSION},"exported_at":1,"app_version":"x"}"""),
            ),
        )
    }

    @Test
    fun `a row missing a required column is malformed`() =
        runTest {
            val truncated = stream(sampleDocument()).replace(""""name":"CHEST",""", "")

            assertMalformed(ExportFormat.decode(source(truncated)))
        }

    @Test
    fun `an unknown key inside a known version is ignored`() =
        runTest {
            val document = sampleDocument()
            val withExtra = stream(document).replaceFirst("""{"id":1,""", """{"from_the_future":true,"id":1,""")

            val decoded = ExportFormat.decode(source(withExtra))

            assertEquals(document, (decoded as ExportFormat.Decoded.Success).document)
        }

    @Test
    fun `a body measurement from before the extra sites restores with them empty`() =
        runTest {
            val document = sampleDocument()
            val older = listOf("neck", "shoulders", "hips", "forearm", "calf")
                .fold(stream(document)) { text, key -> text.replace(Regex("\"$key\":(null|\\d+),"), "") }

            val decoded = (ExportFormat.decode(source(older)) as ExportFormat.Decoded.Success).document

            val first = decoded.bodyMeasurement.first()
            assertEquals(
                listOf(null, null, null, null, null),
                listOf(first.neck, first.shoulders, first.hips, first.forearm, first.calf),
            )
            assertEquals(document.bodyMeasurement.first().chest, first.chest)
        }

    @Test
    fun `a pet from before release restores as kept`() =
        runTest {
            val document = sampleDocument()
            val older = stream(document).replace(""","released_at":null""", "")

            val decoded = (ExportFormat.decode(source(older)) as ExportFormat.Decoded.Success).document

            assertEquals(document.pet, decoded.pet)
            assertEquals(listOf(null, null), decoded.pet.map { it.releasedAt })
        }

    @Test
    fun `a session and its sets from before the effort figures restore with them empty`() =
        runTest {
            val document = sampleDocument()
            val older = listOf("elevation_gain", "steps", "calories", "rating")
                .fold(stream(document)) { text, key -> text.replace(Regex("\"$key\":(null|\\d+),"), "") }

            val decoded = (ExportFormat.decode(source(older)) as ExportFormat.Decoded.Success).document

            assertTrue(decoded.workoutSet.all { it.elevationGain == null && it.steps == null })
            assertTrue(decoded.workoutSession.all { it.calories == null && it.rating == null })
            assertEquals(document.workoutSet.size, decoded.workoutSet.size)
        }

    @Test
    fun `a session from before the calorie source restores with it unknown`() =
        runTest {
            val document = sampleDocument()
            assertEquals("ESTIMATE", document.workoutSession.first().caloriesSource)
            val older = stream(document).replace(Regex(",\"calories_source\":(null|\"[A-Z]+\")"), "")
            val newer = stream(document).replace("\"calories_source\":\"ESTIMATE\"", "\"calories_source\":\"WATCH\"")

            val decodedOlder = (ExportFormat.decode(source(older)) as ExportFormat.Decoded.Success).document
            val decodedNewer = (ExportFormat.decode(source(newer)) as ExportFormat.Decoded.Success).document

            assertTrue(decodedOlder.workoutSession.all { it.caloriesSource == null })
            assertEquals(document.workoutSession.map { it.calories }, decodedOlder.workoutSession.map { it.calories })
            assertEquals("WATCH", decodedNewer.workoutSession.first().caloriesSource)
            assertEquals(null, BackupValidator.validate(decodedNewer))
        }

    @Test
    fun `a session from before the heart rate restores without one`() =
        runTest {
            val document = sampleDocument()
            assertEquals(138, document.workoutSession.first().heartRateAvg)
            val written = stream(document)
            val older = written.replace(Regex(",\"heart_rate_(avg|max)\":(null|\\d+)(?=[,}])"), "")

            val decoded = (ExportFormat.decode(source(written)) as ExportFormat.Decoded.Success).document
            val decodedOlder = (ExportFormat.decode(source(older)) as ExportFormat.Decoded.Success).document

            assertEquals(138, decoded.workoutSession.first().heartRateAvg)
            assertEquals(171, decoded.workoutSession.first().heartRateMax)
            assertTrue(decodedOlder.workoutSession.all { it.heartRateAvg == null && it.heartRateMax == null })
            assertEquals(null, BackupValidator.validate(decodedOlder))
        }

    @Test
    fun `a session from before the file import flag restores as logged`() =
        runTest {
            val document = sampleDocument()
            assertTrue(document.workoutSession.first().importedFromFile)
            val written = stream(document)
            val older = written.replace(Regex(",\"imported_from_file\":(true|false)(?=[,}])"), "")

            val decoded = (ExportFormat.decode(source(written)) as ExportFormat.Decoded.Success).document
            val decodedOlder = (ExportFormat.decode(source(older)) as ExportFormat.Decoded.Success).document

            assertTrue(decoded.workoutSession.first().importedFromFile)
            assertTrue(decodedOlder.workoutSession.none { it.importedFromFile })
            assertEquals(null, BackupValidator.validate(decodedOlder))
        }

    @Test
    fun `a missing table reads back as no rows`() {
        val preferences = json.encodeToString(PreferencesPayload.serializer(), samplePreferences())
        val minimal = """{"schema_version":${ExportDocument.SCHEMA_VERSION},"exported_at":1,"app_version":"x","preferences":$preferences}"""

        val document = (ExportFormat.decode(source(minimal)) as ExportFormat.Decoded.Success).document

        assertEquals(0L, document.rowCount)
        BackupTable.entries.forEach { assertTrue("${it.tableName} should be empty", document.rows(it).isEmpty()) }
    }

    @Test
    fun `an unrecognised achievement id survives the format`() =
        runTest {
            val decoded = ExportFormat.decode(source(stream(sampleDocument())))

            val ids = (decoded as ExportFormat.Decoded.Success).document.achievement.map { it.achievementId }
            assertEquals(listOf("first_workout", "from_a_newer_version"), ids)
        }

    @Test
    fun `a document is streamed twice rather than held once`() =
        runTest {
            val source = source(stream(sampleDocument()))

            assertTrue(ExportFormat.decode(source) is ExportFormat.Decoded.Success)
            assertEquals(2, source.opened)
        }

    @Test
    fun `the version of an export is read off its first bytes`() =
        runTest {
            val text = stream(sampleDocument())
            var opened = 0

            val decoded = ExportFormat.decode {
                if (opened++ == 0) {
                    FailingStream(text.byteInputStream(), failAfter = 64, reported = REPORTED_FILE_BYTES)
                } else {
                    text.byteInputStream()
                }
            }

            assertEquals(ExportFormat.Decoded.Success(sampleDocument()), decoded)
        }

    @Test
    fun `a version that does not come first is still found`() =
        runTest {
            val text = stream(sampleDocument())
            val version = "\"schema_version\":${ExportDocument.SCHEMA_VERSION},"
            assertTrue(text.startsWith("{$version"))
            val moved = "{" + text.removePrefix("{$version").dropLast(1) + "," + version.dropLast(1) + "}"

            assertEquals(ExportFormat.Decoded.Success(sampleDocument()), ExportFormat.decode(source(moved)))
        }

    @Test
    fun `a document at another version is refused without being decoded`() {
        val source = source(documentAtVersion(ExportDocument.SCHEMA_VERSION + 1))

        ExportFormat.decode(source)

        assertEquals(1, source.opened)
    }

    @Test
    fun `a source that cannot be read is an IO failure`() {
        val decoded = ExportFormat.decode { throw IOException("permission denied") }

        assertEquals(ExportFormat.Decoded.Refused(ImportError.IoFailure("permission denied")), decoded)
    }

    @Test
    fun `a stream that fails mid-document is an IO failure`() =
        runTest {
            val text = stream(sampleDocument())

            val decoded = ExportFormat.decode { FailingStream(text.byteInputStream(), failAfter = 64) }

            assertEquals(ExportFormat.Decoded.Refused(ImportError.IoFailure(CARD_REMOVED)), decoded)
        }

    @Test
    fun `a document that changes version between the two passes is refused`() =
        runTest {
            val newer = documentAtVersion(ExportDocument.SCHEMA_VERSION + 1)
            val passes = ArrayDeque(listOf(stream(sampleDocument()), newer))

            val decoded = ExportFormat.decode { passes.removeFirst().byteInputStream() }

            assertEquals(
                refusal(
                    ImportError.UnsupportedSchemaVersion(
                        found = ExportDocument.SCHEMA_VERSION + 1,
                        supported = ExportDocument.SCHEMA_VERSION,
                    ),
                ),
                decoded,
            )
        }

    @Test
    fun `a document past the size limit is refused as too large`() =
        runTest {
            val text = stream(sampleDocument())
            val bytes = text.toByteArray().size.toLong()

            val decoded = ExportFormat.decode(source(text), maxBytes = bytes - 1)

            assertEquals(refusal(ImportError.DocumentTooLarge(limitBytes = bytes - 1)), decoded)
        }

    @Test
    fun `a document that reports a size past the limit is refused without being decoded`() =
        runTest {
            val text = stream(sampleDocument())
            val bytes = text.toByteArray().size.toLong()
            val source = source(text)

            val decoded = ExportFormat.decode(source, maxBytes = bytes - 1)

            assertEquals(refusal(ImportError.DocumentTooLarge(limitBytes = bytes - 1)), decoded)
            assertEquals(1, source.opened)
        }

    @Test
    fun `a document past the limit that reports no size is refused without being decoded`() =
        runTest {
            val text = stream(sampleDocument())
            val bytes = text.toByteArray().size
            var opened = 0

            val decoded = ExportFormat.decode(
                {
                    opened++
                    FailingStream(text.byteInputStream(), failAfter = bytes)
                },
                maxBytes = bytes - 1L,
            )

            assertEquals(refusal(ImportError.DocumentTooLarge(limitBytes = bytes - 1L)), decoded)
            assertEquals(1, opened)
        }

    @Test
    fun `a document exactly at the size limit decodes`() =
        runTest {
            val text = stream(sampleDocument())

            val decoded = ExportFormat.decode(source(text), maxBytes = text.toByteArray().size.toLong())

            assertEquals(sampleDocument(), (decoded as ExportFormat.Decoded.Success).document)
        }

    @Test
    fun `a file is restorable up to the size limit and not past it`() {
        assertTrue(ExportFormat.isRestorable(ExportFormat.MAX_DOCUMENT_BYTES))
        assertFalse(ExportFormat.isRestorable(ExportFormat.MAX_DOCUMENT_BYTES + 1))
    }

    @Test
    fun `a stream that never ends is refused at the real limit`() {
        val decoded = ExportFormat.decode { EndlessObject() }

        assertEquals(refusal(ImportError.DocumentTooLarge(limitBytes = ExportFormat.MAX_DOCUMENT_BYTES)), decoded)
    }

    @Test
    fun `a target-scale document decodes off a file`() =
        runTest {
            val file = temporaryFolder.newFile("export.json")
            val document = targetScaleDocument()
            file.bufferedWriter().use { out -> writeTo(ExportSink { out.write(it) }, document, pageSize = 500) }

            val decoded = ExportFormat.decode { file.inputStream() }

            assertEquals(document, (decoded as ExportFormat.Decoded.Success).document)
            assertTrue(
                "a ${file.length()}-byte fixture is too small to say anything about a phone's heap",
                file.length() > MIN_MEANINGFUL_BYTES,
            )
            assertTrue(
                "a target-scale export of ${file.length()} bytes leaves too little room under the limit",
                file.length() * TARGET_SCALE_HEADROOM <= ExportFormat.MAX_DOCUMENT_BYTES,
            )
        }

    /** A source over [text], counting its openings. */
    private fun source(text: String) = CountingSource(text)

    /** An [ImportSource] over a string. */
    private class CountingSource(private val text: String) : ImportSource {
        var opened = 0
            private set

        override fun open(): InputStream {
            opened++
            return text.byteInputStream()
        }
    }

    /** `{` followed by spaces, without end. */
    private class EndlessObject : InputStream() {
        private var opened = false

        override fun read(): Int =
            if (opened) {
                ' '.code
            } else {
                opened = true
                '{'.code
            }

        override fun read(
            buffer: ByteArray,
            offset: Int,
            length: Int,
        ): Int {
            if (length == 0) return 0
            var start = offset
            if (!opened) {
                buffer[start++] = '{'.code.toByte()
                opened = true
            }
            buffer.fill(' '.code.toByte(), start, offset + length)
            return length
        }
    }

    /** A stream reporting [reported] bytes available that fails after [failAfter], the way a removed card does. */
    private class FailingStream(
        private val delegate: InputStream,
        private val failAfter: Int,
        private val reported: Int = 0,
    ) : InputStream() {
        private var read = 0

        override fun available(): Int = reported

        override fun read(): Int {
            if (read++ >= failAfter) throw IOException(CARD_REMOVED)
            return delegate.read()
        }
    }

    /** [sampleDocument] with `workout_set` grown to the scale the app commits to. */
    private fun targetScaleDocument(): ExportDocument {
        val sample = sampleDocument()
        val filler = (1..TARGET_SET_COUNT).map { index ->
            WorkoutSetRow(
                id = FILLER_ID_BASE + index,
                sessionExerciseId = 1,
                setNumber = index,
                weight = 100_000_000,
                reps = 10,
                rpe = 85,
                completedAt = index.toLong(),
                createdAt = index.toLong(),
                updatedAt = index.toLong(),
            )
        }
        return sample.copy(workoutSet = sample.workoutSet + filler)
    }

    @Test
    fun `a version 1 document restores as this version, with no pet and its finished sessions claimed`() {
        val versionOne = sampleDocument().copy(
            sessionPetClaim = emptyList(),
            pet = emptyList(),
            petState = emptyList(),
            petLoadout = emptyList(),
            petFeed = emptyList(),
            foodSeen = emptyList(),
            petBackdrop = emptyList(),
            petUnlock = emptyList(),
            unlockDrop = emptyList(),
            deletedHealthConnectSession = emptyList(),
        )

        val decoded = ExportFormat.decode(source(documentAtVersion(1, versionOne)))

        assertEquals(
            ExportFormat.Decoded.Success(
                sampleDocument().copy(
                    pet = emptyList(),
                    petState = emptyList(),
                    petFeed = emptyList(),
                    foodSeen = emptyList(),
                    petLoadout = emptyList(),
                    petBackdrop = emptyList(),
                    petUnlock = versionTwoUnlocksOf(sampleDocument()),
                    unlockDrop = claimedMilestonesOf(sampleDocument()),
                    deletedHealthConnectSession = emptyList(),
                ),
            ),
            decoded,
        )
    }

    @Test
    fun `rows a version 1 document claims for a table its version never had are dropped`() {
        val smuggled = sampleDocument().copy(sessionPetClaim = listOf(SessionPetClaimRow(sessionId = 2)))
        val decoded = ExportFormat.decode(source(documentAtVersion(1, smuggled)))

        assertEquals(
            ExportFormat.Decoded.Success(
                sampleDocument().copy(
                    pet = emptyList(),
                    petState = emptyList(),
                    petLoadout = emptyList(),
                    petFeed = emptyList(),
                    foodSeen = emptyList(),
                    petBackdrop = emptyList(),
                    petUnlock = versionTwoUnlocksOf(sampleDocument()),
                    unlockDrop = claimedMilestonesOf(sampleDocument()),
                    deletedHealthConnectSession = emptyList(),
                ),
            ),
            decoded,
        )
    }

    private fun assertMalformed(decoded: ExportFormat.Decoded): ImportError.MalformedJson {
        val error = (decoded as ExportFormat.Decoded.Refused).error
        assertTrue("expected MalformedJson, was $error", error is ImportError.MalformedJson)
        return error as ImportError.MalformedJson
    }

    private fun refusal(error: ImportError) = ExportFormat.Decoded.Refused(error)

    /** [sampleDocument] re-encoded with its version replaced. */
    private fun documentAtVersion(
        version: Int,
        document: ExportDocument = sampleDocument(),
    ): String {
        val encoded = json.encodeToJsonElement(ExportDocument.serializer(), document).jsonObject
        val bumped = encoded.toMutableMap().apply { put("schema_version", JsonPrimitive(version)) }
        return json.encodeToString(JsonObject.serializer(), JsonObject(bumped))
    }

    private companion object {

        /** The size a stream over a large file reports. */
        const val REPORTED_FILE_BYTES = 2 * 1024 * 1024

        /** The set count of `LargeHistoryBenchmarkTest.TARGET_SCALE`: the size a real history reaches. */
        const val TARGET_SET_COUNT = 50_000

        /** Clear of the fixture's own ids. */
        const val FILLER_ID_BASE = 1_000L

        /** The size the scale test would mean nothing under, in bytes. */
        const val MIN_MEANINGFUL_BYTES = 1_000_000L

        /** How many target-scale exports must fit under [ExportFormat.MAX_DOCUMENT_BYTES]. */
        const val TARGET_SCALE_HEADROOM = 4L

        /** What [FailingStream] says when it gives up, asserted by the test that uses it. */
        const val CARD_REMOVED = "the card was removed"
    }
}
