package com.titan.core.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Base for DAO tests: builds a fresh in-memory [TitanDatabase] on a real (Robolectric) SQLite for each test, with
 * foreign-key enforcement enabled.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
abstract class RoomTestBase {

    protected lateinit var db: TitanDatabase

    @Before
    fun setUpDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TitanDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(TitanDatabase.foreignKeysCallback)
            .addCallback(TitanDatabase.singleRowProgressCallback)
            .addCallback(TitanDatabase.trainingRollupCallback)
            .build()
    }

    @After
    fun tearDownDatabase() {
        db.close()
    }

    /** Seeds a whole workout history through the DAO layer. */
    protected suspend fun seedHistory(spec: HistorySpec): SeededHistory = WorkoutHistoryFixture(db).seed(spec)

    /** Number of rows in [table]. */
    protected fun countRows(table: String): Int =
        db.query("SELECT COUNT(*) FROM $table", emptyArray()).use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }
}
