package com.titan.core.data.db

import androidx.sqlite.db.SupportSQLiteDatabase
import com.titan.core.domain.gamification.Unlocks
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.UnlockProgress

/**
 * Stores what a version 1 install's training has already unlocked for the titan, as
 * [TitanDatabase.MIGRATION_1_2]'s last step.
 *
 * `EvaluateUnlocksUseCase` runs when a session finishes, so without this a user who upgraded
 * eleven weeks into a streak would find the sauna locked until their next workout. The rules are
 * the domain's own ([Unlocks.earned]) applied to the same figures the use case reads: the level
 * and the best streak from `user_progress`, and the distance of every session finished by [now].
 * No spar can have been won before version 2, so none is counted. Each unlock is stamped with
 * [now], the moment of the upgrade: version 1 kept no record of when a figure was reached.
 *
 * Raw SQL rather than the DAOs, because a migration runs on the bare database before Room has
 * finished opening it.
 */
internal object PetUnlockBackfill {

    fun run(
        db: SupportSQLiteDatabase,
        now: Long,
    ) {
        val earned = Unlocks.earned(progress(db, now))
        earned.forEach { unlockable ->
            db.execSQL(
                "INSERT OR IGNORE INTO `pet_unlock` (`key`, `unlocked_at`) VALUES (?, ?)",
                arrayOf<Any>(unlockable.key, now),
            )
        }
    }

    private fun progress(
        db: SupportSQLiteDatabase,
        now: Long,
    ): UnlockProgress {
        val distance = db.query(DISTANCE_SQL, arrayOf<Any>(now)).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0).coerceAtLeast(0) else 0
        }
        return db.query(PROGRESS_SQL).use { cursor ->
            val found = cursor.moveToFirst()
            UnlockProgress(
                bestStreakWeeks = if (found) maxOf(cursor.getInt(1), cursor.getInt(2)) else 0,
                distanceCentimetres = distance,
                level = if (found) cursor.getInt(0) else XpCalculator.FIRST_LEVEL,
                sparsWon = 0,
            )
        }
    }

    private const val PROGRESS_SQL =
        "SELECT `current_level`, `current_streak`, `longest_streak` FROM `user_progress` WHERE `id` = 1"

    /** `WorkoutSetDao.getDistanceFinishedBy`'s sum. */
    private const val DISTANCE_SQL =
        "SELECT CAST(TOTAL(COALESCE(ws.distance, 0)) AS INTEGER) FROM workout_set ws " +
            "INNER JOIN session_exercise se ON ws.session_exercise_id = se.id " +
            "INNER JOIN workout_session s ON se.session_id = s.id " +
            "WHERE ws.is_completed = 1 AND s.is_in_progress = 0 AND s.completed_at <= ?"
}
