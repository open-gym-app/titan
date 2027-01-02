package com.titan.core.data.db

import com.titan.core.data.db.entity.WorkoutSessionEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The aggregates against [ReferenceQueries], over random histories, ranges and writes. */
class ReferenceQueryTest : RoomTestBase() {

    private val random = Random(7)
    private val history by lazy { RandomHistory(db, random) }
    private var compared = 0

    @Test
    fun `the aggregates are the reference's over any range`() =
        runBlocking {
            history.seed(sessions = 150)

            repeat(200) { assertAggregatesMatch("range $it") }

            assertTrue("the ranges held no rows", compared > 0)
        }

    @Test
    fun `the aggregates are the reference's after every kind of write`() =
        runBlocking {
            history.seed(sessions = 40)

            repeat(600) { step -> assertAggregatesMatch("step $step, ${write()}") }

            assertTrue("the ranges held no rows", compared > 0)
        }

    @Test
    fun `a rollup kept by its triggers is the one computed from nothing`() =
        runBlocking {
            history.seed(sessions = 100)
            repeat(200) { write() }
            val kept = rollup()

            TrainingRollup.rebuild(db.openHelper.writableDatabase)

            assertTrue("the rollup holds nothing", kept.all { it.isNotEmpty() })
            assertEquals(rollup(), kept)
        }

    @Test
    fun `writes with the triggers off are caught up with`() =
        runBlocking {
            history.seed(sessions = 40)

            db.withRollupDeferred { repeat(100) { write(ROLLBACK) } }

            assertAggregatesMatch("after the deferred writes")
            write()
            assertAggregatesMatch("with the triggers back on")
        }

    private fun rollup() =
        listOf(
            db.rowsOf("SELECT * FROM training_week ORDER BY week"),
            db.rowsOf("SELECT * FROM exercise_span ORDER BY span, exercise_id"),
        )

    /** One write of a kind picked at random below [kinds], and its name. */
    private suspend fun write(kinds: Int = ROLLBACK + 1): String {
        val sql = db.openHelper.writableDatabase
        val session = history.sessionIds.random(random)
        val slot = db.rowsOf("SELECT id FROM session_exercise ORDER BY id").flatten().random(random)
        val set = db.rowsOf("SELECT id FROM workout_set ORDER BY id").flatten().random(random)
        return when (random.nextInt(kinds)) {
            0 -> "a session added".also { history.addSession() }

            1 -> "a session deleted".also {
                if (history.sessionIds.size > 20) {
                    db.workoutSessionDao().delete(session)
                    history.sessionIds -= session
                }
            }

            2 -> "a session finished, moved or reopened".also {
                val stored = db.workoutSessionDao().getById(session).first()!!
                db.workoutSessionDao().update(moved(stored))
            }

            3 -> "a session renamed".also { sql.execSQL("UPDATE workout_session SET name = 'x' WHERE id = $session") }

            4 -> "a set added".also { db.workoutSetDao().insert(history.set(slot!!.toLong(), 9)) }

            5 -> "a set deleted".also { db.workoutSetDao().delete(set!!.toLong()) }

            6 -> "a set edited".also {
                db.workoutSetDao().update(history.set(slot!!.toLong(), 9).copy(id = set!!.toLong()))
            }

            7 -> "an exercise swapped".also {
                sql.execSQL(
                    "UPDATE session_exercise SET exercise_id = ${history.exerciseIds.random(random)} WHERE id = $slot",
                )
            }

            8 -> "an exercise deleted".also { db.sessionExerciseDao().delete(slot!!.toLong()) }

            else -> "a write rolled back".also {
                sql.beginTransaction()
                sql.execSQL("DELETE FROM workout_session WHERE id = $session")
                sql.endTransaction()
            }
        }
    }

    private fun moved(session: WorkoutSessionEntity): WorkoutSessionEntity {
        val finishedAt = random.nextLong(RandomHistory.FIRST_DAY, RandomHistory.LAST_DAY) * RandomHistory.DAY_MILLIS
        return when (random.nextInt(3)) {
            0 -> session.copy(isInProgress = true, completedAt = null)
            1 -> session.copy(isInProgress = false, completedAt = finishedAt)
            else -> session.copy(createdAt = session.createdAt - 1)
        }
    }

    private suspend fun assertAggregatesMatch(label: String) {
        val exercise = history.exerciseIds.random(random)
        val start = random.nextLong(RandomHistory.FIRST_DAY - 1, RandomHistory.LAST_DAY)
        val end = random.nextLong(start, RandomHistory.LAST_DAY + 1)
        val sets = db.workoutSetDao()
        val sessions = db.workoutSessionDao()

        suspend fun check(
            name: String,
            reference: String,
            vararg arguments: Any,
            actual: suspend () -> List<List<Any?>>,
        ) {
            val expected = db.rowsOf(reference, *arguments)
            val rows = actual().map { row -> row.map { if (it is Boolean) (if (it) "1" else "0") else it?.toString() } }
            assertEquals("$name, $label, exercise $exercise over [$start, $end)", expected, rows)
            compared += expected.size
        }

        check("attempts", ReferenceQueries.ATTEMPTS, exercise, start, end) {
            sets.getAttemptsByExercise(exercise, start, end).first().map { row ->
                listOf(row.sessionId, row.finishedAt, row.setCount, row.totalVolume, row.timedSeconds) +
                    listOf(row.totalDistance, row.firstSetAt, row.topSetWeight, row.topSetReps, row.topSetDuration) +
                    row.topSetDistance
            }
        }
        check("volume by week", ReferenceQueries.VOLUME_BY_WEEK, start, end) {
            sets.getVolumeByWeek(start, end).first().map { listOf(it.weekStartEpochDay, it.totalVolume) }
        }
        check("volume by muscle", ReferenceQueries.VOLUME_BY_MUSCLE, start, end) {
            sets.getVolumeByMuscleGroup(start, end).first().map { row ->
                listOf(row.muscleGroupId, row.muscleGroupName, row.totalVolume, row.weightedVolume, row.setCount) +
                    row.workedDirectly
            }
        }
        check("set count", ReferenceQueries.SET_COUNT, exercise) {
            listOf(listOf(sets.countSetsByExercise(exercise).first()))
        }
        check("trained exercises", ReferenceQueries.TRAINED_EXERCISES) {
            sets.getTrainedExercises().first().map { listOf(it.exerciseId, it.name, it.setCount, it.lastPerformedAt) }
        }
        check("training by week", ReferenceQueries.TRAINING_BY_WEEK, start, end) {
            sessions.getTrainingByWeek(start, end).first()
                .map { listOf(it.weekStartEpochDay, it.trainingDays, it.sessionCount) }
        }
        check("training time", ReferenceQueries.TRAINING_MILLIS, start, end) {
            listOf(listOf(sessions.getTrainingMillis(start, end).first()))
        }
        check("first training day", ReferenceQueries.FIRST_TRAINING_DAY) {
            listOf(listOf(sessions.getFirstTrainingDay().first()))
        }
    }

    private companion object {

        /** The last kind of write, which cannot run inside a transaction that has to commit. */
        const val ROLLBACK = 9
    }
}
