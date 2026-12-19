package com.titan.core.data.db

import androidx.sqlite.db.SupportSQLiteDatabase
import com.titan.core.domain.gamification.VersionTwoMilestones
import com.titan.core.domain.gamification.XpCalculator

/**
 * Stores what a version 1 install's training had already unlocked for the titan, stamped [now], as
 * [TitanDatabase.MIGRATION_1_2]'s last step. Judged by version 2's milestones ([VersionTwoMilestones]). Raw SQL.
 */
internal object PetUnlockBackfill {

    fun run(
        db: SupportSQLiteDatabase,
        now: Long,
    ) {
        earned(db, now).forEach { key ->
            db.execSQL(
                "INSERT OR IGNORE INTO `pet_unlock` (`key`, `unlocked_at`) VALUES (?, ?)",
                arrayOf<Any>(key, now),
            )
        }
    }

    private fun earned(
        db: SupportSQLiteDatabase,
        now: Long,
    ): List<String> {
        val distance = db.query(DISTANCE_SQL, arrayOf<Any>(now)).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0).coerceAtLeast(0) else 0
        }
        return db.query(PROGRESS_SQL).use { cursor ->
            val found = cursor.moveToFirst()
            VersionTwoMilestones.earned(
                level = if (found) cursor.getInt(0) else XpCalculator.FIRST_LEVEL,
                bestStreakWeeks = if (found) maxOf(cursor.getInt(1), cursor.getInt(2)) else 0,
                distanceCentimetres = distance,
            )
        }
    }

    private const val PROGRESS_SQL =
        "SELECT `current_level`, `current_streak`, `longest_streak` FROM `user_progress` WHERE `id` = 1"

    /** The distance of the completed sets of every session finished by a time. */
    private const val DISTANCE_SQL =
        "SELECT CAST(TOTAL(COALESCE(ws.distance, 0)) AS INTEGER) FROM workout_set ws " +
            "INNER JOIN session_exercise se ON ws.session_exercise_id = se.id " +
            "INNER JOIN workout_session s ON se.session_id = s.id " +
            "WHERE ws.is_completed = 1 AND s.is_in_progress = 0 AND s.completed_at <= ?"
}
