package com.titan.core.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.titan.core.domain.model.PrType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

/** The indexes SQLite picks for the queries whose speed depends on them, read from `EXPLAIN QUERY PLAN`. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class QueryPlanTest {

    private lateinit var db: TitanDatabase

    /** Every statement Room has run. */
    private val statements = CopyOnWriteArrayList<String>()

    @Before
    fun openDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TitanDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(TitanDatabase.trainingRollupCallback)
            .setQueryCallback({ sql, _ -> statements += sql }, Runnable::run)
            .build()
    }

    @After
    fun closeDatabase() = db.close()

    @Test
    fun `the exercises holding a record are found by one index lookup each`() =
        runBlocking {
            db.personalRecordDao().observeRecordedExerciseNames().first()

            val plan = planOf("SELECT name FROM exercise")
            val records = plan.filter { "personal_record" in it }

            assertTrue("$plan", records.size == 1 && records.single().searches("personal_record", by = "exercise_id"))
            assertTrue("$plan", "COVERING INDEX index_personal_record_exercise_id" in records.single())
            assertTrue("$plan", plan.none { "TEMP B-TREE" in it })
        }

    @Test
    fun `each attempt's top set is looked up through its session`() =
        runBlocking {
            db.workoutSetDao().getAttemptsByExercise(exerciseId = 1, startEpochDay = 0, endEpochDayExclusive = 1).first()

            val plan = planOf("WITH attempt AS")

            assertTrue("$plan", plan.any { it.searches("cse", by = "session_id") })
            assertTrue("$plan", plan.any { it.searches("candidate", by = "session_exercise_id") })
        }

    @Test
    fun `the days the rollup does not hold are read by when their sessions finished`() =
        runBlocking {
            val sets = db.workoutSetDao()
            val sessions = db.workoutSessionDao()
            val queries = listOf<Flow<Any?>>(
                sets.getVolumeByWeek(startEpochDay = 0, endEpochDayExclusive = 30),
                sets.getVolumeIn(startEpochDay = 0, endEpochDayExclusive = 30),
                sets.getVolumeByMuscleGroup(startEpochDay = 0, endEpochDayExclusive = 30),
                sets.countSetsByExercise(exerciseId = 1),
                sets.getTrainedExercises(),
                sessions.getTrainingByWeek(startEpochDay = 0, endEpochDayExclusive = 30),
                sessions.getTrainingMillis(startEpochDay = 0, endEpochDayExclusive = 30),
                sessions.getFirstTrainingDay(),
            )

            queries.forEach { query ->
                statements.clear()
                query.first()
                val plan = planOf("completed_at")
                val reads = plan.filter(SESSION_READ::matches)

                assertTrue("$plan", reads.isNotEmpty())
                assertTrue("$plan", reads.all { "(completed_at>?" in it || "(completed_at<?" in it })
            }
        }

    @Test
    fun `the pantry reads the drops of each food in order from an index`() =
        runBlocking {
            db.pantryDao().observeStock(listOf("steak", "eggs")).first()

            val plan = planOf("AS newest_id")

            assertTrue("$plan", plan.any { it.searches("ci", by = "collectible_id") })
            assertTrue("$plan", plan.any { it.searches("latest", by = "collectible_id") })
            assertTrue("$plan", plan.none { "TEMP B-TREE" in it })
        }

    @Test
    fun `a backup page is sought by primary key`() =
        runBlocking {
            val dao = db.backupDao()
            val pages = mapOf<String, suspend () -> List<Any>>(
                "workout_session" to { dao.readSessions(limit = 1, from = 1) },
                "session_exercise" to { dao.readSessionExercises(limit = 1, from = 1) },
                "workout_set" to { dao.readSets(limit = 1, from = 1) },
                "personal_record" to { dao.readPersonalRecords(limit = 1, from = 1) },
                "session_xp_claim" to { dao.readXpClaims(limit = 1, from = 1) },
                "session_loot_claim" to { dao.readLootClaims(limit = 1, from = 1) },
                "session_pet_claim" to { dao.readPetClaims(limit = 1, from = 1) },
                "collected_item" to { dao.readCollectedItems(limit = 1, from = 1) },
                "pet_feed" to { dao.readPetFeeds(limit = 1, from = 1) },
            )

            pages.forEach { (table, read) ->
                assertTrue(read().isEmpty())
                val plan = planOf("SELECT * FROM $table ").map { it.replace("SEARCH TABLE ", "SEARCH ") }
                assertEquals(listOf("SEARCH $table USING INTEGER PRIMARY KEY (rowid>?)"), plan)
            }
        }

    @Test
    fun `Home reads the week, the history and the templates from an index`() =
        runBlocking {
            val dao = db.workoutSessionDao()
            dao.getStartedSince(from = 1).first()
            dao.hasClosedSession().first()
            dao.getLastStartByTemplate().first()

            val week = planOf("WHERE created_at >= ")
            val history = planOf("SELECT EXISTS(SELECT 1 FROM workout_session WHERE is_in_progress = 0)")
            val templates = planOf("AS last_started")

            assertTrue("$week", week.any { it.startsWith("SEARCH ") && "(created_at>?)" in it })
            assertTrue("$history", history.any { it.searches("workout_session", by = "is_in_progress") })
            assertTrue("$templates", templates.any { it.searches("latest", by = "template_id") && "_created_at" in it })
            assertTrue("$week $templates", (week + templates).none { "TEMP B-TREE" in it })
        }

    @Test
    fun `the history reads its headings in order from an index`() =
        runBlocking {
            val dao = db.workoutSessionDao()
            dao.getHeadings(from = 0, before = 1).first()
            dao.getClosedStart(skipped = 59).first()

            val headings = planOf("AS is_imported")
            val start = planOf("LIMIT 1 OFFSET")

            assertTrue("$headings", headings.any { "(created_at>? AND created_at<?)" in it })
            assertTrue("$start", start.any { "_created_at" in it })
            assertTrue("$headings $start", (headings + start).none { "TEMP B-TREE" in it })
        }

    @Test
    fun `the figures of the sessions shown are looked up from those sessions`() =
        runBlocking {
            db.workoutSetDao().getTotalsBySession(listOf(1, 2)).first()
            db.personalRecordDao().observeSessionIdsWithRecords(listOf(1, 2)).first()

            val totals = planOf("AS timed_seconds")
            val badges = planOf("SELECT DISTINCT session_exercise.session_id")

            assertTrue("$totals", totals.any { it.searches("se", by = "session_id") })
            assertTrue("$totals", totals.any { it.searches("ws", by = "session_exercise_id") })
            assertTrue("$badges", badges.any { it.searches("session_exercise", by = "session_id") })
            assertTrue("$badges", badges.any { it.searches("workout_set", by = "session_exercise_id") })
            assertTrue("$badges", badges.any { it.searches("personal_record", by = "workout_set_id") })
        }

    @Test
    fun `the headline records are sought by exercise and kind`() =
        runBlocking {
            db.personalRecordDao().getHeadlineRecords().first()

            val plan = planOf("WITH RECURSIVE recorded")

            assertTrue("$plan", plan.any { "(exercise_id>?)" in it })
            assertEquals("$plan", PrType.entries.size, plan.count { "(exercise_id=? AND pr_type=?)" in it })
            assertTrue("$plan", plan.none { it.startsWith("SCAN ") && "personal_record" in it })
        }

    @Test
    fun `the best record of a kind is sought by exercise and kind`() =
        runBlocking {
            db.personalRecordDao().getBestByTypeOnce(exerciseId = 1, prType = "MAX_WEIGHT")

            val plan = planOf("WHERE candidate.exercise_id = ? AND candidate.pr_type = ?")

            assertTrue("$plan", plan.any { it.startsWith("SEARCH ") && "(exercise_id=? AND pr_type=?)" in it })
        }

    @Test
    fun `the last sets of an exercise are sought in the latest sessions, then through the exercise`() =
        runBlocking {
            val dao = db.workoutSetDao()
            dao.getPreviousSetsForSession(sessionId = 1).first()
            dao.getRecentSetsByExercise(exerciseId = 1, sessionId = null, limit = 1).first()

            listOf(planOf("WITH last_slot AS"), planOf("WITH recent AS")).forEach { plan ->
                assertTrue("$plan", plan.any { it.startsWith("SEARCH ") && "(created_at>?)" in it })
                assertTrue("$plan", plan.any { it.searches("prev", by = "session_id") })
                assertTrue("$plan", plan.any { it.searches("prev", by = "exercise_id") })
                val sets = plan.filter { " pws " in it }
                assertTrue("$plan", sets.size >= 2 && sets.all { it.searches("pws", by = "session_exercise_id") })
            }
        }

    @Test
    fun `finished sessions are counted from an index alone`() =
        runBlocking {
            val dao = db.workoutSessionDao()
            dao.countFinishedBy(atMillis = 1, atMost = 1)
            dao.countFinishedIn(startEpochDay = 0, endEpochDayExclusive = 1).first()

            listOf(planOf("completed_at <= "), planOf("s.completed_at < ")).forEach { plan ->
                assertTrue("$plan", plan.any { "COVERING INDEX" in it && "(completed_at" in it })
            }
        }

    @Test
    fun `the latest finished session is the first of an index`() =
        runBlocking {
            val dao = db.personalRecordDao()
            dao.observeLastFinishedSessionId().first()
            val signal = planOf("SELECT id FROM workout_session")
            dao.getRecordsPage(type = null, limit = 1, offset = 0)
            val page = planOf("AS previous_value")

            assertTrue("$signal", signal.any { "_completed_at" in it })
            assertTrue("$signal", signal.none { it.endsWith("TEMP B-TREE FOR ORDER BY") })
            assertTrue("$page", page.any { "workout_session" in it && "_completed_at" in it })
            assertTrue("$page", page.any { "(exercise_id=? AND pr_type=? AND achieved_at<?)" in it })
        }

    @Test
    fun `a range of sessions is read by its dates`() =
        runBlocking {
            db.workoutSessionDao().getFinishedStartedBetween(startedFrom = 0, startedUntil = 1)
            db.personalRecordDao().deleteForSessionsFinishedFrom(finishedAt = 0)

            val started = planOf("AND created_at < ")
            val forgotten = planOf("DELETE FROM personal_record")

            assertTrue("$started", started.any { "(created_at>? AND created_at<?)" in it })
            assertTrue("$forgotten", forgotten.any { "(completed_at>?)" in it })
        }

    @Test
    fun `the sets a deletion replays are read from the sessions that finished in the stretch`() =
        runBlocking {
            val dao = db.sessionDeletionDao()
            dao.getPerformedBetween(exerciseIds = listOf(1), finishedFrom = 0, finishedUntil = 1)
            dao.getFinishAfter(from = 0, until = 1, skipped = 1)

            val sets = planOf("se.exercise_id AS exercise_id")
            val slice = planOf("SELECT completed_at FROM workout_session")

            assertTrue("$sets", "(completed_at>? AND completed_at<?)" in sets.first())
            assertTrue("$sets", sets.any { it.searches("se", by = "session_id") })
            assertTrue("$sets", sets.any { it.searches("ws", by = "session_exercise_id") })
            assertTrue("$slice", slice.single().let { "COVERING INDEX" in it && "(completed_at>?" in it })
        }

    @Test
    fun `a week of the rollup is recomputed from the sessions finished in it`() {
        val sql = db.openHelper.writableDatabase
        TrainingRollup.install(sql)

        val opened = sql.query("EXPLAIN INSERT INTO training_week_refresh (week) VALUES (1)").use { cursor ->
            val opcode = cursor.getColumnIndexOrThrow("opcode")
            val root = cursor.getColumnIndexOrThrow("p2")
            buildList {
                while (cursor.moveToNext()) {
                    if (cursor.getString(opcode) == "OpenRead") add(cursor.getInt(root))
                }
            }
        }
        val indexes = sql.query(
            "SELECT rootpage, name FROM sqlite_master WHERE type = 'index' AND tbl_name = 'workout_session'",
        ).use { cursor -> buildMap { while (cursor.moveToNext()) put(cursor.getInt(0), cursor.getString(1)) } }

        val picked = opened.mapNotNull(indexes::get)
        assertEquals("$picked", 3, picked.size)
        assertTrue("$picked", picked.all { "_completed_at" in it })
    }

    /** Whether this step looks [table] up by [by]. */
    private fun String.searches(
        table: String,
        by: String,
    ): Boolean = startsWith("SEARCH ") && " $table USING " in this && "($by=?" in this

    /** The steps of the plan for the one statement run that contains [text]. */
    private fun planOf(text: String): List<String> {
        val sql = statements.distinct().single { text in it }
        return db.query("EXPLAIN QUERY PLAN $sql", emptyArray<Any>()).use { cursor ->
            val detail = cursor.getColumnIndexOrThrow("detail")
            buildList { while (cursor.moveToNext()) add(cursor.getString(detail)) }
        }
    }

    private companion object {

        /** A step that reads `workout_session`, under its name or as `s`. */
        val SESSION_READ = Regex("(SCAN|SEARCH) (TABLE )?(workout_session|s)\\b.*")
    }
}
