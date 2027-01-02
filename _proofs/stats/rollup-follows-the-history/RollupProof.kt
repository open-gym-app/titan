// proof:target core/data
package com.titan.core.data.db

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** `stats/rollup-follows-the-history` over random writes, each touching one column or row the rollup may depend on. */
class RollupProof : RoomTestBase() {

    private val random = Random(3)

    @Test
    fun `after every write the rollup is the one computed from nothing`() =
        runBlocking {
            val history = RandomHistory(db, random)
            history.seed(sessions = 60)
            val sql = db.openHelper.writableDatabase
            var moved = 0

            repeat(WRITES) { step ->
                val before = rollup()
                val write = writeKinds[step % writeKinds.size]()
                sql.execSQL(write)
                if (step % 20 == 0) history.addSession()

                val kept = rollup()
                sql.beginTransaction()
                TrainingRollup.rebuild(sql)
                val computed = rollup()
                sql.endTransaction()

                assertEquals("after $write", computed, kept)
                if (kept != before) moved++
            }
            assertTrue("only $moved writes moved the rollup", moved > WRITES / 4)
        }

    @Test
    fun `after a batch of postponed writes the rollup is the one computed from nothing`() =
        runBlocking {
            val history = RandomHistory(db, random)
            history.seed(sessions = 60)
            val sql = db.openHelper.writableDatabase

            repeat(BATCHES) { batch ->
                val writes = List(1 + batch % 6) { writeKinds.random(random)() }
                db.withRollupPostponed {
                    writes.forEach(sql::execSQL)
                    if (batch % 3 == 0) history.addSession()
                }

                val kept = rollup()
                sql.beginTransaction()
                TrainingRollup.rebuild(sql)
                val computed = rollup()
                sql.endTransaction()
                assertEquals("after $writes", computed, kept)
            }
        }

    @Test
    fun `a failed batch leaves the rollup and its triggers as they were`() =
        runBlocking {
            val history = RandomHistory(db, random)
            history.seed(sessions = 20)
            val before = rollup()

            val failure = runCatching {
                db.withRollupPostponed {
                    history.addSession()
                    error("stop")
                }
            }
            assertTrue(failure.isFailure)
            assertEquals(before, rollup())

            db.withRollupPostponed { db.openHelper.writableDatabase.execSQL("DELETE FROM workout_session") }
            assertEquals(listOf(emptyList<Any>(), emptyList<Any>()), rollup().map { it.toList() })
        }

    private val session get() = anyOf("workout_session")
    private val exercise get() = anyOf("session_exercise")
    private val set get() = anyOf("workout_set")
    private val day get() = random.nextLong(-5, 400) * 86_400_000L

    /** The id of a row of [table]. */
    private fun anyOf(table: String): String =
        "(SELECT id FROM $table ORDER BY id LIMIT 1 OFFSET (${random.nextInt(1_000)} % (SELECT COUNT(*) FROM $table)))"

    private val writeKinds: List<() -> String> = listOf(
        { "UPDATE workout_session SET completed_at = $day WHERE id = $session" },
        { "UPDATE workout_session SET completed_at = NULL WHERE id = $session" },
        { "UPDATE workout_session SET is_in_progress = 1 - is_in_progress WHERE id = $session" },
        { "UPDATE workout_session SET created_at = created_at - 7 WHERE id = $session" },
        { "UPDATE workout_session SET completed_at = completed_at + 604800000" },
        { "DELETE FROM workout_session WHERE id = $session" },
        { "UPDATE session_exercise SET exercise_id = 1 + exercise_id % 4 WHERE id = $exercise" },
        { "UPDATE session_exercise SET session_id = $session, position = 50 + id WHERE id = $exercise" },
        { "DELETE FROM session_exercise WHERE id = $exercise" },
        { "UPDATE workout_set SET weight = ${random.nextInt(9)} WHERE id = $set" },
        { "UPDATE workout_set SET reps = NULL WHERE id = $set" },
        { "UPDATE workout_set SET is_completed = 1 - is_completed WHERE id = $set" },
        { "UPDATE workout_set SET set_type = 'WARMUP' WHERE id = $set" },
        { "UPDATE workout_set SET session_exercise_id = $exercise WHERE id = $set" },
        { "DELETE FROM workout_set WHERE id = $set" },
        {
            "INSERT INTO workout_set (session_exercise_id, set_number, reps, weight, completed_at, is_completed, " +
                "created_at, updated_at) SELECT $exercise, 9, 5, 11, 0, 1, 0, 0"
        },
    )

    private fun rollup() =
        listOf(
            db.rowsOf("SELECT * FROM training_week ORDER BY week"),
            db.rowsOf("SELECT * FROM exercise_span ORDER BY span, exercise_id"),
        )

    private companion object {
        const val WRITES = 800
        const val BATCHES = 200
    }
}
