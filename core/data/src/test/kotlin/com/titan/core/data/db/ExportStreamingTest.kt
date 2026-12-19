package com.titan.core.data.db

import com.titan.core.data.repository.BackupRepositoryImpl
import com.titan.core.domain.backup.ExportSink
import com.titan.core.domain.backup.model.BackupTable
import com.titan.core.domain.backup.model.ExportProgress
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.usecase.ExportUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** An export of 1,000 sessions and 50,000 sets, without holding the document in memory. */
class ExportStreamingTest : RoomTestBase() {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val backup by lazy { BackupRepositoryImpl(db, Dispatchers.Unconfined) }

    private val export by lazy {
        ExportUseCase(
            backupRepository = backup,
            userPreferencesRepository = FakeUserPreferencesRepository(),
            clock = { EXPORTED_AT },
        )
    }

    @Test
    fun `the target-scale history exports in pages, reports determinately, and parses`() =
        runBlocking {
            val seeded = seedHistory(TARGET_SCALE)
            val expected = rowsInDatabase()
            val file = temporaryFolder.newFile("export.json")
            var largestChunk = 0

            val progress = export(
                ExportSink { chunk ->
                    largestChunk = maxOf(largestChunk, chunk.length)
                    file.appendText(chunk)
                },
                APP_VERSION,
            ).toList()

            assertEquals(expected, progress.first().rowsTotal)
            progress.zipWithNext { earlier, later ->
                assertTrue("progress went backwards", later.rowsWritten >= earlier.rowsWritten)
            }
            assertEquals(expected, (progress.last() as ExportProgress.Complete).rowsWritten)

            assertTrue(
                "a chunk of $largestChunk characters is more than a page of rows: the writer stopped streaming",
                largestChunk < MAX_CHUNK_CHARACTERS,
            )
            assertSetsAndSessions(file, seeded.spec)
        }

    @Test
    fun `the exported file's top-level keys are the envelope and the twenty tables`() =
        runBlocking {
            seedHistory(SMALL_SCALE)
            val file = temporaryFolder.newFile("keys.json")

            export(ExportSink { file.appendText(it) }, APP_VERSION).toList()

            val keys = Json.parseToJsonElement(file.readText()).jsonObject.keys.toList()
            assertEquals(ENVELOPE_KEYS + BackupTable.entries.map { it.tableName }, keys)
        }

    /** Reads the file back and checks the two tables the scale is measured in. */
    private fun assertSetsAndSessions(
        file: File,
        spec: HistorySpec,
    ) {
        val document = Json.parseToJsonElement(file.readText()).jsonObject
        assertEquals(spec.setCount, document.getValue("workout_set").jsonArray.size)
        assertEquals(spec.sessionExerciseCount, document.getValue("session_exercise").jsonArray.size)
        assertEquals(spec.sessionCount + 1, document.getValue("workout_session").jsonArray.size)
    }

    private suspend fun rowsInDatabase(): Long = backup.rowCounts().values.sum()

    private companion object {

        /** `LargeHistoryBenchmarkTest.TARGET_SCALE`: the scale the app commits to staying usable at. */
        val TARGET_SCALE = HistorySpec(sessionCount = 1_000, exercisesPerSession = 5, setsPerExercise = 10)

        /** Enough to be a real document, small enough that the shape assertions stay quick. */
        val SMALL_SCALE = HistorySpec(sessionCount = 5, exercisesPerSession = 2, setsPerExercise = 3)

        const val EXPORTED_AT = 1_788_686_970_491L
        const val APP_VERSION = "1.0-debug"

        /** The ceiling on one chunk, in characters. */
        const val MAX_CHUNK_CHARACTERS = 500_000

        val ENVELOPE_KEYS = listOf("schema_version", "exported_at", "app_version", "preferences")
    }
}
