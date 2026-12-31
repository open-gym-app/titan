package com.titan.core.data.db

import com.titan.core.data.repository.SessionDeletionRepositoryImpl
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.DeleteSessionUseCase
import com.titan.core.domain.usecase.PrDetectionUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The records a deleted session leaves, against those of a history that never held it. */
class DeletedSessionRecordsTest : RoomTestBase() {

    private val random = Random(438)

    @Test
    fun `a delete leaves the records detecting the whole history again gives`() =
        runBlocking {
            val history = RandomHistory(db, random).apply { seed(sessions = 120) }
            val sql = db.openHelper.writableDatabase
            history.exerciseIds.forEach { id ->
                val type = ExerciseType.entries.random(random)
                sql.execSQL("UPDATE exercise SET exercise_type = '$type' WHERE id = $id")
            }
            sql.execSQL(
                "UPDATE workout_set SET completed_at = id * 7919 % 100003, weight = id * 6151 % 997 + 1, " +
                    "reps = id * 3079 % 31 + 1, duration = id * 1543 % 211 + 1, distance = id * 769 % 1009 + 1",
            )
            val stack = HistoryImportStack(db, FakeUserPreferencesRepository(), Clock { 0 })
            val detect = PrDetectionUseCase(
                stack.sessions,
                stack.exercises,
                stack.records,
                FakeUserPreferencesRepository(),
            )
            val delete = DeleteSessionUseCase(
                stack.sessions,
                SessionDeletionRepositoryImpl(db),
                detect,
                healthConnectSync = null,
            )
            detectAll(detect)

            var replayed = 0
            repeat(40) { round ->
                val before = records()
                delete((if (round % 4 == 0) finished() else recordHolders()).random(random)).getOrThrow()
                val left = records()
                if (left.any { it !in before }) replayed++

                sql.execSQL("DELETE FROM personal_record")
                detectAll(detect)

                assertEquals(records(), left)
            }
            assertTrue("only $replayed deletes brought a record back", replayed > 5)
        }

    private suspend fun detectAll(detect: PrDetectionUseCase) = finished().forEach { detect(it) }

    private fun finished(): List<Long> =
        db.rowsOf(
            "SELECT id FROM workout_session WHERE is_in_progress = 0 AND completed_at IS NOT NULL " +
                "ORDER BY completed_at, created_at, id",
        ).map { checkNotNull(it.single()).toLong() }

    /** The sessions holding a record. */
    private fun recordHolders(): List<Long> =
        db.rowsOf(
            "SELECT DISTINCT se.session_id FROM personal_record pr JOIN workout_set ws ON ws.id = pr.workout_set_id " +
                "JOIN session_exercise se ON se.id = ws.session_exercise_id ORDER BY se.session_id",
        ).map { checkNotNull(it.single()).toLong() }

    /** Every record without its id. */
    private fun records(): Set<List<String?>> =
        db.rowsOf(
            "SELECT exercise_id, pr_type, workout_set_id, weight, reps, distance, duration, estimated_1rm " +
                "FROM personal_record",
        ).toSet()
}
