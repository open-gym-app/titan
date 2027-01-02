package com.titan.core.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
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
            assertTrue("$templates", templates.any { "_template_id" in it })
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
