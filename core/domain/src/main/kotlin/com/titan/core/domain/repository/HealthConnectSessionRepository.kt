package com.titan.core.domain.repository

import com.titan.core.domain.healthconnect.PerformedSet
import com.titan.core.domain.model.ExerciseActivity
import com.titan.core.domain.model.SessionHeartRate
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet

/** The local history as the Health Connect use cases read it, and the calories and heart rate they write back. */
interface HealthConnectSessionRepository {

    /**
     * The finished session [sessionId] with what it was, or null when there is no such session or it is still in
     * progress.
     */
    suspend fun getFinished(sessionId: Long): FinishedSessionActivity?

    /**
     * The completed sets of session [sessionId] that hold a distance, an elevation gain or a step count — the ones
     * whose figures the sync writes beside the session — oldest first.
     */
    suspend fun getCardioSets(sessionId: Long): List<WorkoutSet>

    /**
     * Every completed set of session [sessionId] with what its exercise says about it, in the order the sets were
     * added.
     */
    suspend fun getPerformedSets(sessionId: Long): List<PerformedSet>

    /** Every finished session that started in `[startedFrom, startedUntil)`, imported ones included, oldest first. */
    suspend fun getFinishedStartedBetween(
        startedFrom: Long,
        startedUntil: Long,
    ): List<WorkoutSession>

    /**
     * How many finished sessions started from [startedFrom] on can be shared: every one logged here or imported from a
     * file.
     */
    suspend fun countToShare(startedFrom: Long): SessionsToShare

    /**
     * The next [limit] sessions sharing past workouts sends — finished, started from [startedFrom] on, not imported
     * from Health Connect, and imported from a file only where [includeFromFiles] — newest first, starting after the
     * position `(beforeStartedAt, beforeId)`.
     */
    suspend fun getToShare(
        startedFrom: Long,
        includeFromFiles: Boolean,
        beforeStartedAt: Long,
        beforeId: Long,
        limit: Int,
    ): List<WorkoutSession>

    /**
     * The Health Connect record id of every imported session the user deleted that started in `[startedFrom,
     * startedUntil)` — the ids the import must not bring back.
     */
    suspend fun getDeletedImportIds(
        startedFrom: Long,
        startedUntil: Long,
    ): Set<String>

    /**
     * Stores sessions read from Health Connect, and says how many were new.
     *
     * @return how many of [sessions] were inserted.
     */
    suspend fun insertImported(sessions: List<WorkoutSession>): Int

    /**
     * Stores [kilocalories], read from Health Connect, as the calories of the finished session [sessionId], marked
     * [com.titan.core.domain.model.CalorieSource.HEALTH_CONNECT] — unless what the row holds is a figure a measurement
     * must not replace ([WorkoutSession.acceptsMeasuredCalories]).
     *
     * @return whether the figure was stored: false for a session that is gone, still in progress, or holding a figure
     *   that stays.
     */
    suspend fun storeMeasuredCalories(
        sessionId: Long,
        kilocalories: Int,
    ): Boolean

    /**
     * Stores [heartRate], read from Health Connect, as the heart rate of the finished session [sessionId], in place of
     * whatever the row held.
     *
     * @return whether the figure was stored: false for a session that is gone or still in progress.
     */
    suspend fun storeHeartRate(
        sessionId: Long,
        heartRate: SessionHeartRate,
    ): Boolean
}

/**
 * A finished session and what the exercises it completed a set of say about it.
 *
 * @property exercises one entry per exercise with a completed set: its discipline and its Health Connect activity, each
 *   null where the exercise has none.
 */
data class FinishedSessionActivity(
    val session: WorkoutSession,
    val exercises: List<ExerciseActivity>,
) {

    /**
     * What the session was: what Health Connect said, for one imported from it, and otherwise what its exercises make
     * it.
     */
    val activity: WorkoutActivity
        get() = session.healthConnectActivity ?: WorkoutActivity.of(exercises)
}

/**
 * How many past sessions sharing them with Health Connect could send.
 *
 * @property logged the sessions logged in Titan.
 * @property fromFiles the sessions imported from another app's export file, which the app they came from may have
 *   written to Health Connect already.
 */
data class SessionsToShare(
    val logged: Int,
    val fromFiles: Int,
)
