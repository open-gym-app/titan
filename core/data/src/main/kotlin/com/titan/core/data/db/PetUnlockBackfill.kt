package com.titan.core.data.db

import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Stores what a version 1 install's training had already unlocked for the titan, as
 * [TitanDatabase.MIGRATION_1_2]'s last step.
 *
 * Version 2 unlocked the titan's places and gear by milestones, and ran its check when a session
 * finished, so without this a user who upgraded eleven weeks into a streak would have found the
 * sauna locked until their next workout. The milestones are version 2's, frozen here ([EARNED_BY]):
 * version 3 drops gear and habitats at random instead, but a version 1 install upgrading passes
 * through version 2 and keeps what version 2 would have given it. They are judged against the
 * level and the best streak from `user_progress`, and the distance of every session finished by
 * [now]. No spar can have been won before version 2, so the dojo and the scarf are never given.
 * Each unlock is stamped with [now], the moment of the upgrade: version 1 kept no record of when
 * a figure was reached.
 *
 * Raw SQL rather than the DAOs, because a migration runs on the bare database before Room has
 * finished opening it.
 */
internal object PetUnlockBackfill {

    fun run(
        db: SupportSQLiteDatabase,
        now: Long,
    ) {
        val progress = progress(db, now)
        EARNED_BY.filterValues { it(progress) }.keys.forEach { key ->
            db.execSQL(
                "INSERT OR IGNORE INTO `pet_unlock` (`key`, `unlocked_at`) VALUES (?, ?)",
                arrayOf<Any>(key, now),
            )
        }
    }

    /** The figures version 2's milestones read. */
    private data class Progress(
        val bestStreakWeeks: Int,
        val distanceCentimetres: Long,
        val level: Int,
    )

    private const val CENTIMETRES_PER_KILOMETRE = 100_000L
    private const val HUNDRED_KM = 100 * CENTIMETRES_PER_KILOMETRE
    private const val SAUNA_STREAK_WEEKS = 8
    private const val CHALK_LEVEL = 20
    private const val CAPE_LEVEL = 40
    private const val LEGEND_LEVEL = 100

    /** Version 2's milestones, by the key each unlocked, in its catalogue order. */
    private val EARNED_BY: Map<String, (Progress) -> Boolean> = linkedMapOf(
        "sauna" to { it.bestStreakWeeks >= SAUNA_STREAK_WEEKS },
        "trail" to { it.distanceCentimetres >= HUNDRED_KM },
        "summit" to { it.level >= LEGEND_LEVEL },
        "chalk" to { it.level >= CHALK_LEVEL },
        "cap" to { it.distanceCentimetres >= HUNDRED_KM },
        "cape" to { it.level >= CAPE_LEVEL },
        "medal" to { it.level >= LEGEND_LEVEL },
    )

    private fun progress(
        db: SupportSQLiteDatabase,
        now: Long,
    ): Progress {
        val distance = db.query(DISTANCE_SQL, arrayOf<Any>(now)).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0).coerceAtLeast(0) else 0
        }
        return db.query(PROGRESS_SQL).use { cursor ->
            val found = cursor.moveToFirst()
            Progress(
                bestStreakWeeks = if (found) maxOf(cursor.getInt(1), cursor.getInt(2)) else 0,
                distanceCentimetres = distance,
                level = if (found) cursor.getInt(0) else 1,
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
