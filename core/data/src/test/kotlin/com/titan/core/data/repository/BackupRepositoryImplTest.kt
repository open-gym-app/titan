package com.titan.core.data.repository

import com.titan.core.data.db.RoomTestBase
import com.titan.core.data.db.dumpEverything
import com.titan.core.data.db.dumpTable
import com.titan.core.data.db.entity.HealthConnectBodyImportEntity
import com.titan.core.data.db.entity.WorkoutSessionEntity
import com.titan.core.data.db.seedEveryTable
import com.titan.core.domain.backup.BackupConstraintException
import com.titan.core.domain.backup.model.AchievementRow
import com.titan.core.domain.backup.model.BackupRow
import com.titan.core.domain.backup.model.BackupTable
import com.titan.core.domain.backup.model.BodyMeasurementRow
import com.titan.core.domain.backup.model.CollectedItemRow
import com.titan.core.domain.backup.model.DeletedHealthConnectSessionRow
import com.titan.core.domain.backup.model.ExerciseMuscleGroupRow
import com.titan.core.domain.backup.model.ExerciseRow
import com.titan.core.domain.backup.model.ExerciseTagRow
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.FoodSeenRow
import com.titan.core.domain.backup.model.MuscleGroupRow
import com.titan.core.domain.backup.model.PersonalRecordRow
import com.titan.core.domain.backup.model.PetBackdropRow
import com.titan.core.domain.backup.model.PetFeedRow
import com.titan.core.domain.backup.model.PetLoadoutRow
import com.titan.core.domain.backup.model.PetRow
import com.titan.core.domain.backup.model.PetStateRow
import com.titan.core.domain.backup.model.PetUnlockRow
import com.titan.core.domain.backup.model.PreferencesPayload
import com.titan.core.domain.backup.model.QuestCompletionRow
import com.titan.core.domain.backup.model.SessionExerciseRow
import com.titan.core.domain.backup.model.SessionLootClaimRow
import com.titan.core.domain.backup.model.SessionPetClaimRow
import com.titan.core.domain.backup.model.SessionXpClaimRow
import com.titan.core.domain.backup.model.TagRow
import com.titan.core.domain.backup.model.TemplateExerciseRow
import com.titan.core.domain.backup.model.TemplateSetRow
import com.titan.core.domain.backup.model.UnlockDropRow
import com.titan.core.domain.backup.model.UserProgressRow
import com.titan.core.domain.backup.model.WorkoutSessionRow
import com.titan.core.domain.backup.model.WorkoutSetRow
import com.titan.core.domain.backup.model.WorkoutTemplateRow
import com.titan.core.domain.backup.toPayload
import com.titan.core.domain.model.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** The repository on its own: paging, counting, and the transaction. */
class BackupRepositoryImplTest : RoomTestBase() {

    private val repository by lazy { BackupRepositoryImpl(db, Dispatchers.Unconfined) }

    @Test
    fun `every table is counted, empty ones included`() =
        runBlocking {
            db.seedEveryTable()

            val counts = repository.rowCounts()

            assertEquals(BackupTable.entries.toSet(), counts.keys)
            assertEquals(2L, counts.getValue(BackupTable.MUSCLE_GROUP))
            assertEquals(1L, counts.getValue(BackupTable.SESSION_XP_CLAIM))
        }

    @Test
    fun `an empty database counts zero for every table`() =
        runBlocking {
            val counts = repository.rowCounts()

            assertEquals(BackupTable.entries.toSet(), counts.keys)
            assertTrue(counts.values.all { it == 0L })
        }

    @Test
    fun `pages come back in primary-key order and do not overlap`() =
        runBlocking {
            db.seedEveryTable()

            val first = repository.readPage(BackupTable.MUSCLE_GROUP, offset = 0, after = null, limit = 1)
            val second = repository.readPage(BackupTable.MUSCLE_GROUP, offset = 1, after = first.last(), limit = 1)
            val past = repository.readPage(BackupTable.MUSCLE_GROUP, offset = 2, after = second.last(), limit = 1)

            assertEquals(listOf(1L), first.map { (it as MuscleGroupRow).id })
            assertEquals(listOf(2L), second.map { (it as MuscleGroupRow).id })
            assertTrue("a page past the end should be empty", past.isEmpty())
        }

    @Test
    fun `a table with no surrogate id still pages stably`() =
        runBlocking {
            db.seedEveryTable()

            val whole = repository.readPage(BackupTable.EXERCISE_MUSCLE_GROUP, offset = 0, after = null, limit = 10)
            val paged = (0 until whole.size).flatMap {
                repository.readPage(
                    BackupTable.EXERCISE_MUSCLE_GROUP,
                    it,
                    whole.getOrNull(it - 1),
                    1,
                )
            }

            assertEquals(whole, paged)
        }

    @Test
    fun `every table read a row at a time is the table read whole`() =
        runBlocking {
            db.seedEveryTable()

            BackupTable.entries.forEach { table ->
                val whole = repository.readPage(table, offset = 0, after = null, limit = PAGE)
                val paged = (0..whole.size).flatMap { repository.readPage(table, it, whole.getOrNull(it - 1), 1) }
                assertEquals(table.tableName, whole, paged)
            }
        }

    @Test
    fun `a table keyed from the least id to the greatest is paged whole`() =
        runBlocking {
            val ids = listOf(Long.MIN_VALUE, -1L, 1L, Long.MAX_VALUE)
            db.backupDao().insertSessions(
                ids.map { WorkoutSessionEntity(id = it, lastActiveAt = 0, createdAt = 0, updatedAt = 0) },
            )

            val pages = generateSequence(emptyList<BackupRow>() to 0) { (page, offset) ->
                val next = runBlocking {
                    repository.readPage(BackupTable.WORKOUT_SESSION, offset, page.lastOrNull(), limit = 2)
                }
                (next to offset + next.size).takeIf { next.isNotEmpty() }
            }

            assertEquals(ids, pages.flatMap { it.first }.map { (it as WorkoutSessionRow).id }.toList())
        }

    @Test
    fun `every table can be read through the same call`() =
        runBlocking {
            db.seedEveryTable()

            BackupTable.entries.forEach { table ->
                val page = repository.readPage(table, offset = 0, after = null, limit = 100)
                assertEquals("${table.tableName} did not read back", db.dumpTable(table).size, page.size)
            }
        }

    @Test
    fun `a row the database refuses rolls the whole transaction back`() =
        runBlocking {
            db.seedEveryTable()
            val before = db.dumpEverything()

            val failure = runCatching {
                repository.replaceAll(
                    documentWithADanglingSet(),
                ) { _, _ -> }
            }.exceptionOrNull()

            assertTrue("expected a typed constraint failure, got $failure", failure is BackupConstraintException)
            assertEquals("the transaction did not roll back", before, db.dumpEverything())
        }

    @Test
    fun `a device that cannot take the writes rolls back and is reported as an IO failure`() =
        runBlocking {
            db.seedEveryTable()
            val before = db.dumpEverything()
            val document = documentOfEverythingInTheDatabase().let {
                it.copy(
                    bodyMeasurement = it.bodyMeasurement + BodyMeasurementRow(
                        id = 9_999,
                        notes = "x".repeat(LARGE_NOTE),
                        createdAt = 0,
                        updatedAt = 0,
                    ),
                )
            }
            db.openHelper.writableDatabase.query("PRAGMA max_page_count = 1").use { it.moveToFirst() }

            val failure = runCatching { repository.replaceAll(document) { _, _ -> } }.exceptionOrNull()

            assertTrue("expected an IO failure, got $failure", failure is IOException)
            assertEquals("the transaction did not roll back", before, db.dumpEverything())
        }

    @Test
    fun `a device that fills up at any point of a restore is reported as an IO failure`() =
        runBlocking {
            db.seedEveryTable()
            val before = db.dumpEverything()
            val notes = List(NOTES) { note ->
                BodyMeasurementRow(id = 9_000L + note, notes = "x".repeat(PAGE_LONG_NOTE), createdAt = 0, updatedAt = 0)
            }
            val document = documentOfEverythingInTheDatabase()
                .let { it.copy(bodyMeasurement = it.bodyMeasurement + notes) }
            val sql = db.openHelper.writableDatabase
            val pages = sql.query("PRAGMA page_count").use { cursor ->
                cursor.moveToFirst()
                cursor.getInt(0)
            }
            var failures = 0

            for (spare in 0..MOST_SPARE_PAGES) {
                sql.query("PRAGMA max_page_count = ${pages + spare}").use { it.moveToFirst() }
                val failure = runCatching { repository.replaceAll(document) { _, _ -> } }.exceptionOrNull() ?: break

                failures++
                assertTrue("with $spare spare pages, got $failure", failure is IOException)
                assertEquals("the transaction did not roll back", before, db.dumpEverything())
            }
            assertTrue("$failures failures", failures in 1..MOST_SPARE_PAGES)
        }

    @Test
    fun `a failed import leaves the rows that were there before it`() =
        runBlocking {
            db.seedEveryTable()

            runCatching { repository.replaceAll(documentWithADanglingSet()) { _, _ -> } }

            assertEquals(3, db.dumpTable(BackupTable.WORKOUT_SESSION).size)
            assertEquals(2, db.dumpTable(BackupTable.WORKOUT_SET).size)
        }

    @Test
    fun `the wipe empties a fully populated database without tripping a restrict`() =
        runBlocking {
            db.seedEveryTable()

            repository.replaceAll(emptyDocument()) { _, _ -> }

            BackupTable.entries.forEach { assertEquals("${it.tableName} is not empty", 0, db.dumpTable(it).size) }
        }

    @Test
    fun `the wipe forgets the Health Connect records the replaced history imported`() =
        runBlocking {
            db.bodyMeasurementDao().insertImportedRecords(
                listOf(HealthConnectBodyImportEntity("record-1", 100, "WEIGHT")),
            )

            repository.replaceAll(emptyDocument()) { _, _ -> }

            assertEquals(
                emptyList<HealthConnectBodyImportEntity>(),
                db.bodyMeasurementDao().getImportedRecords(measuredFrom = 0),
            )
        }

    @Test
    fun `progress names every table and counts up`() =
        runBlocking {
            db.seedEveryTable()
            val document = documentOfEverythingInTheDatabase()
            val reported = mutableListOf<Pair<BackupTable, Long>>()

            repository.replaceAll(document) { table, written -> reported += table to written }

            val totals = reported.map { it.second }
            assertEquals(BackupTable.entries, reported.map { it.first }.distinct())
            assertEquals(document.rowCount, totals.last())
            assertEquals("the running total went backwards", totals.sorted(), totals)
        }

    @Test
    fun `replacing removes rows the document does not carry`() =
        runBlocking {
            db.seedEveryTable()
            val document = documentOfEverythingInTheDatabase()
                .let { it.copy(tag = it.tag.filter { row -> row.name == "PUSH" }) }

            repository.replaceAll(document) { _, _ -> }

            assertEquals(listOf("PUSH"), db.dumpTable(BackupTable.TAG).map { it["name"] })
        }

    /** Reads every table out of the database as a document. */
    private suspend fun documentOfEverythingInTheDatabase(): ExportDocument {
        var document = emptyDocument()
        BackupTable.entries.forEach { table ->
            val rows = repository.readPage(table, offset = 0, after = null, limit = PAGE)
            document = document.withRows(table, rows)
        }
        return document
    }

    /** The whole document, with a `workout_set` naming a `session_exercise` that is not in it. */
    private suspend fun documentWithADanglingSet(): ExportDocument {
        val document = documentOfEverythingInTheDatabase()
        return document.copy(
            workoutSet = document.workoutSet + WorkoutSetRow(
                id = 999,
                sessionExerciseId = 9_999,
                setNumber = 1,
                completedAt = 0,
                createdAt = 0,
                updatedAt = 0,
            ),
        )
    }

    private fun emptyDocument() =
        ExportDocument(exportedAt = 0, appVersion = "1.0-debug", preferences = defaultPreferences)

    private companion object {

        const val PAGE = 1_000

        /** Far more than the pages an in-memory database seeded with a handful of rows holds. */
        const val LARGE_NOTE = 1_000_000

        const val NOTES = 10
        const val PAGE_LONG_NOTE = 3_000

        /** More pages than restoring [NOTES] takes. */
        const val MOST_SPARE_PAGES = 100

        val defaultPreferences: PreferencesPayload = UserPreferences().toPayload()
    }
}

/** [ExportDocument] with [table]'s rows replaced by [rows]. */
private fun ExportDocument.withRows(
    table: BackupTable,
    rows: List<BackupRow>,
): ExportDocument =
    when (table) {
        BackupTable.MUSCLE_GROUP -> copy(muscleGroup = rows.filterIsInstance<MuscleGroupRow>())

        BackupTable.TAG -> copy(tag = rows.filterIsInstance<TagRow>())

        BackupTable.EXERCISE -> copy(exercise = rows.filterIsInstance<ExerciseRow>())

        BackupTable.EXERCISE_MUSCLE_GROUP -> copy(exerciseMuscleGroup = rows.filterIsInstance<ExerciseMuscleGroupRow>())

        BackupTable.EXERCISE_TAG -> copy(exerciseTag = rows.filterIsInstance<ExerciseTagRow>())

        BackupTable.WORKOUT_TEMPLATE -> copy(workoutTemplate = rows.filterIsInstance<WorkoutTemplateRow>())

        BackupTable.TEMPLATE_EXERCISE -> copy(templateExercise = rows.filterIsInstance<TemplateExerciseRow>())

        BackupTable.TEMPLATE_SET -> copy(templateSet = rows.filterIsInstance<TemplateSetRow>())

        BackupTable.WORKOUT_SESSION -> copy(workoutSession = rows.filterIsInstance<WorkoutSessionRow>())

        BackupTable.SESSION_EXERCISE -> copy(sessionExercise = rows.filterIsInstance<SessionExerciseRow>())

        BackupTable.WORKOUT_SET -> copy(workoutSet = rows.filterIsInstance<WorkoutSetRow>())

        BackupTable.PERSONAL_RECORD -> copy(personalRecord = rows.filterIsInstance<PersonalRecordRow>())

        BackupTable.BODY_MEASUREMENT -> copy(bodyMeasurement = rows.filterIsInstance<BodyMeasurementRow>())

        BackupTable.DELETED_HEALTH_CONNECT_SESSION ->
            copy(deletedHealthConnectSession = rows.filterIsInstance<DeletedHealthConnectSessionRow>())

        BackupTable.SESSION_XP_CLAIM -> copy(sessionXpClaim = rows.filterIsInstance<SessionXpClaimRow>())

        BackupTable.SESSION_LOOT_CLAIM -> copy(sessionLootClaim = rows.filterIsInstance<SessionLootClaimRow>())

        BackupTable.SESSION_PET_CLAIM -> copy(sessionPetClaim = rows.filterIsInstance<SessionPetClaimRow>())

        BackupTable.USER_PROGRESS -> copy(userProgress = rows.filterIsInstance<UserProgressRow>())

        BackupTable.ACHIEVEMENT -> copy(achievement = rows.filterIsInstance<AchievementRow>())

        BackupTable.QUEST_COMPLETION -> copy(questCompletion = rows.filterIsInstance<QuestCompletionRow>())

        BackupTable.COLLECTED_ITEM -> copy(collectedItem = rows.filterIsInstance<CollectedItemRow>())

        BackupTable.PET -> copy(pet = rows.filterIsInstance<PetRow>())

        BackupTable.PET_STATE -> copy(petState = rows.filterIsInstance<PetStateRow>())

        BackupTable.PET_LOADOUT -> copy(petLoadout = rows.filterIsInstance<PetLoadoutRow>())

        BackupTable.PET_FEED -> copy(petFeed = rows.filterIsInstance<PetFeedRow>())

        BackupTable.FOOD_SEEN -> copy(foodSeen = rows.filterIsInstance<FoodSeenRow>())

        BackupTable.PET_UNLOCK -> copy(petUnlock = rows.filterIsInstance<PetUnlockRow>())

        BackupTable.PET_BACKDROP -> copy(petBackdrop = rows.filterIsInstance<PetBackdropRow>())

        BackupTable.UNLOCK_DROP -> copy(unlockDrop = rows.filterIsInstance<UnlockDropRow>())
    }
