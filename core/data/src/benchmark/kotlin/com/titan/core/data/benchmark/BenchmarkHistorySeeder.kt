package com.titan.core.data.benchmark

import com.titan.core.data.db.HistorySpec
import com.titan.core.data.db.TitanDatabase
import com.titan.core.data.db.WorkoutHistoryFixture
import com.titan.core.domain.repository.UserPreferencesRepository

/** Seeds a three-year history on the device. */
class BenchmarkHistorySeeder(
    private val database: TitanDatabase,
    private val preferences: UserPreferencesRepository,
) {

    /**
     * Seeds [spec], unless the database already holds exactly it.
     *
     * @return how many `workout_set` rows the database holds afterwards.
     */
    suspend fun seed(spec: HistorySpec): Int {
        preferences.setOnboardingCompleted(true)

        if (countRows(WORKOUT_SET_TABLE) == spec.setCount) return spec.setCount

        database.clearAllTables()
        WorkoutHistoryFixture(database).seed(spec)
        rebaseHistoryOntoNow(spec)
        return countRows(WORKOUT_SET_TABLE)
    }

    /** Slides every seeded timestamp forward by the same offset. */
    private fun rebaseHistoryOntoNow(spec: HistorySpec) {
        val offsetMillis = System.currentTimeMillis() - WorkoutHistoryFixture.sessionCreatedAt(spec.sessionCount)
        val db = database.openHelper.writableDatabase
        db.execSQL(
            "UPDATE workout_session SET created_at = created_at + ?, updated_at = updated_at + ?, " +
                "last_active_at = last_active_at + ?, " +
                "completed_at = CASE WHEN completed_at IS NULL THEN NULL ELSE completed_at + ? END",
            arrayOf(offsetMillis, offsetMillis, offsetMillis, offsetMillis),
        )
        db.execSQL(
            "UPDATE workout_set SET completed_at = completed_at + ?, created_at = created_at + ?, " +
                "updated_at = updated_at + ?",
            arrayOf(offsetMillis, offsetMillis, offsetMillis),
        )
        db.execSQL(
            "UPDATE session_exercise SET created_at = created_at + ?, updated_at = updated_at + ?",
            arrayOf(offsetMillis, offsetMillis),
        )
        db.execSQL("UPDATE personal_record SET achieved_at = achieved_at + ?", arrayOf(offsetMillis))
    }

    /** Rows in [table], through raw SQL: no DAO exposes a count over a whole table. */
    private fun countRows(table: String): Int =
        database.query("SELECT COUNT(*) FROM $table", emptyArray()).use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }

    private companion object {
        const val WORKOUT_SET_TABLE = "workout_set"
    }
}
