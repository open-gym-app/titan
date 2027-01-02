package com.titan.core.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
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
}
