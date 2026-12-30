package com.titan.core.data.db

import android.database.sqlite.SQLiteConstraintException
import androidx.test.platform.app.InstrumentationRegistry
import com.titan.core.data.db.entity.UserProgressEntity
import com.titan.core.data.repository.BackupRepositoryImpl
import com.titan.core.domain.backup.ExportSink
import com.titan.core.domain.backup.model.BackupTable
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.UserProgressRow
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.usecase.ExportUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The export format against the schema it claims to mirror. */
class ExportSchemaTest : RoomTestBase() {

    private val backup by lazy { BackupRepositoryImpl(db, Dispatchers.Unconfined) }

    private val export by lazy {
        ExportUseCase(
            backupRepository = backup,
            userPreferencesRepository = FakeUserPreferencesRepository(),
            clock = { 0 },
        )
    }

    @Test
    fun `every table left out of the format is a real table, left out on purpose`() {
        assertTrue(declaredTables().containsAll(NOT_EXPORTED))
        assertTrue(BackupTable.entries.none { it.tableName in NOT_EXPORTED })
    }

    @Test
    fun `the format lists exactly the tables the schema declares`() {
        assertEquals(schemaTables().toSortedSet(), BackupTable.entries.map { it.tableName }.toSortedSet())
    }

    @Test
    fun `every table's rows carry exactly that table's columns, in order`() =
        runBlocking {
            db.seedEveryTable()
            val document = Json.parseToJsonElement(exportToText()).jsonObject

            schemaColumns().forEach { (table, columns) ->
                val rows = document.getValue(table).jsonArray
                assertTrue("$table has no row in the fixture, so its columns are untested", rows.isNotEmpty())
                assertEquals("$table's columns drifted", columns, rows.first().jsonObject.keys.toList())
            }
        }

    @Test
    fun `the document's keys are the envelope's followed by the tables`() =
        runBlocking {
            db.seedEveryTable()

            val keys = Json.parseToJsonElement(exportToText()).jsonObject.keys.toList()

            assertEquals(ENVELOPE_KEYS + BackupTable.entries.map { it.tableName }, keys)
        }

    @Test
    fun `the single-row id the importer enforces is the one the database enforces`() =
        runBlocking {
            assertEquals(UserProgressEntity.SINGLE_ROW_ID, UserProgressRow.SINGLE_ROW_ID)

            val refused = runCatching {
                db.backupDao().insertUserProgress(listOf(UserProgressEntity(id = UserProgressRow.SINGLE_ROW_ID + 1)))
            }.exceptionOrNull()

            assertTrue(
                "user_progress accepted a second id, so the CHECK is not in place: $refused",
                refused is SQLiteConstraintException,
            )
        }

    @Test
    fun `the document carries the format version, and the schema read is the database's own`() =
        runBlocking {
            val databaseVersion = schema().getValue("database").jsonObject.getValue("version").jsonPrimitive.int
            assertEquals(databaseVersion, db.openHelper.readableDatabase.version)

            db.seedEveryTable()
            val document = Json.parseToJsonElement(exportToText()).jsonObject

            assertEquals(
                ExportDocument.SCHEMA_VERSION,
                document.getValue("schema_version").jsonPrimitive.int,
            )
        }

    private suspend fun exportToText(): String {
        val text = StringBuilder()
        export(ExportSink { text.append(it) }, "1.0-debug").toList()
        return text.toString()
    }

    /** Every table the committed schema declares, exported or not. */
    private fun declaredTables(): List<String> =
        schema().getValue("database").jsonObject
            .getValue("entities").jsonArray
            .map { it.jsonObject.getValue("tableName").jsonPrimitive.content }

    /** Every table the committed schema declares that the format carries. */
    private fun schemaTables(): List<String> = declaredTables().filterNot { it in NOT_EXPORTED }

    /** Table to its column names, in the order the schema records them. */
    private fun schemaColumns(): Map<String, List<String>> =
        schema().getValue("database").jsonObject
            .getValue("entities").jsonArray
            .associate { entity ->
                val table = entity.jsonObject.getValue("tableName").jsonPrimitive.content
                val columns = entity.jsonObject.getValue("fields").jsonArray
                    .map { it.jsonObject.getValue("columnName").jsonPrimitive.content }
                table to columns
            }
            .filterKeys { it !in NOT_EXPORTED }

    /**
     * The committed schema for the current version, read from the test assets `core/data/build.gradle.kts` points at
     * `$projectDir/schemas`.
     */
    private fun schema() =
        InstrumentationRegistry.getInstrumentation().context.assets
            .open("${TitanDatabase::class.java.canonicalName}/${db.openHelper.readableDatabase.version}.json")
            .use { Json.parseToJsonElement(it.reader().readText()).jsonObject }

    private companion object {

        /** The document's non-table keys, in the order `ExportDocument` declares them. */
        val ENVELOPE_KEYS = listOf("schema_version", "exported_at", "app_version", "preferences")

        /** Tables the format leaves out. */
        val NOT_EXPORTED = setOf("progress_photo", "health_connect_body_import", "training_week", "exercise_span")
    }
}
