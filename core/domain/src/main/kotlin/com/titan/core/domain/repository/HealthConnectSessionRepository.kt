package com.titan.core.domain.repository

import com.titan.core.domain.healthconnect.PerformedSet
import com.titan.core.domain.model.ExerciseActivity
import com.titan.core.domain.model.SessionHeartRate
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet

/**
 * The local history, as the Health Connect sync and its two readers need to see it — a finished
 * session with what was done in it, and the cardio sets whose figures go with it — and the two
 * writes a reader makes to a session it did not import, its calories and its heart rate.
 *
 * A repository of its own rather than more methods on [SessionRepository], because what it
 * answers is narrow: a finished session together with the discipline and activity of what was done
 * in it, which is the one thing [WorkoutActivity.of] needs and the one thing the session repository
 * has no single read for, the month of finished sessions the import's duplicate check compares
 * against — by start time and stored type only, so without the exercises — and the imported
 * sessions the user deleted, which the import must not bring back.
 */
interface HealthConnectSessionRepository {

    /**
     * The finished session [sessionId] with what it was, or **null** when there is no such
     * session or it is still in progress.
     */
    suspend fun getFinished(sessionId: Long): FinishedSessionActivity?

    /**
     * The completed sets of session [sessionId] that hold a distance, an elevation gain or a step
     * count — the ones whose figures the sync writes beside the session — oldest first. Empty for a
     * session with none, or no such session.
     *
     * A read of its own rather than part of [getFinished], because only the sync wants the sets:
     * the import's duplicate check reads a month of sessions through [getFinishedStartedBetween],
     * and has no use for every set in it.
     */
    suspend fun getCardioSets(sessionId: Long): List<WorkoutSet>

    /**
     * Every completed set of session [sessionId] with what its exercise says about it, in the
     * order the sets were added rather than ticked off — what the sync makes segments from, which
     * orders them itself. Empty for a session with none, or no such session.
     */
    suspend fun getPerformedSets(sessionId: Long): List<PerformedSet>

    /**
     * Every finished session that **started** in `[startedFrom, startedUntil)`, imported ones
     * included, oldest first.
     *
     * By start, because that is what the duplicate check compares: an `ExerciseSessionRecord` and
     * the session it duplicates agree on when the workout began. Sessions alone, without the
     * exercises [getFinished] joins in: the check compares a logged session by its start only,
     * and an imported one by its stored [WorkoutSession.healthConnectActivity], so a join over a
     * month of sessions would be read and thrown away.
     */
    suspend fun getFinishedStartedBetween(
        startedFrom: Long,
        startedUntil: Long,
    ): List<WorkoutSession>

    /**
     * How many finished sessions **started** from [startedFrom] on sharing past workouts with
     * Health Connect could send: every one logged here or imported from another app's file, and
     * none imported from Health Connect, which is there already. Counted apart, because the screen
     * offers the file imports on their own — see [WorkoutSession.importedFromFile].
     *
     * A count rather than the rows: the screen shows it for three ranges before anything starts,
     * and "everything" is the whole history.
     */
    suspend fun countToShare(startedFrom: Long): SessionsToShare

    /**
     * The next [limit] sessions sharing past workouts sends — finished, **started** from
     * [startedFrom] on, not imported from Health Connect, and imported from a file only where
     * [includeFromFiles] — newest first, starting after the position `(beforeStartedAt, beforeId)`.
     *
     * Newest first, so the workouts a user is most likely to look for in Health Connect are there
     * first. Keyed on the start and the id together, the order the read walks in, so a run that
     * stops part way picks up exactly after the last session it wrote however many share a start;
     * `Long.MAX_VALUE` for both is the beginning.
     */
    suspend fun getToShare(
        startedFrom: Long,
        includeFromFiles: Boolean,
        beforeStartedAt: Long,
        beforeId: Long,
        limit: Int,
    ): List<WorkoutSession>

    /**
     * The Health Connect record id of every imported session the user deleted that **started**
     * in `[startedFrom, startedUntil)` — the ids the import must not bring back.
     *
     * The import recognises a record it already holds by the id on the session's row, and a
     * deleted session has no row left to carry it. [SessionDeletionRepository.delete] keeps the id
     * when the row goes, and this is where the import reads it. By start, over the same window the
     * import reads, for [getFinishedStartedBetween]'s reason.
     */
    suspend fun getDeletedImportIds(
        startedFrom: Long,
        startedUntil: Long,
    ): Set<String>

    /**
     * Stores sessions read from Health Connect, and says how many were new.
     *
     * Every one must carry a [WorkoutSession.healthConnectId]. A session whose id is already in
     * the history is skipped rather than refused: `health_connect_id` is unique, so two imports
     * racing each other — a double tap — store each record once between them, and the count each
     * reports is what it actually added.
     *
     * @return how many of [sessions] were inserted.
     */
    suspend fun insertImported(sessions: List<WorkoutSession>): Int

    /**
     * Stores [kilocalories], read from Health Connect, as the calories of the finished session
     * [sessionId], marked [com.titan.core.domain.model.CalorieSource.HEALTH_CONNECT] — unless what
     * the row holds is a figure a measurement must not replace
     * ([WorkoutSession.acceptsMeasuredCalories]).
     *
     * The check and the write are one statement rather than a read the caller makes first. The
     * figure is read while the recap is on screen, and the user can save their own on it in the
     * time the read takes: a check made before the read would let the measurement land on top of
     * what they typed. `updated_at` is left alone, for the reason `RecordSessionEffortUseCase`
     * leaves it: the calories are not a change to what was performed.
     *
     * @return whether the figure was stored: false for a session that is gone, still in progress,
     *   or holding a figure that stays.
     */
    suspend fun storeMeasuredCalories(
        sessionId: Long,
        kilocalories: Int,
    ): Boolean

    /**
     * Stores [heartRate], read from Health Connect, as the heart rate of the finished session
     * [sessionId], in place of whatever the row held.
     *
     * Unconditional, unlike [storeMeasuredCalories]: nothing but a read of Health Connect ever
     * writes these two columns — the user cannot type them — so there is no figure of the user's
     * for a later read to overrule, only an earlier read the watch has since completed.
     * `updated_at` is left alone, as the calories leave it.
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
 * @property exercises one entry per exercise with a completed set: its discipline and its
 *   Health Connect activity, each null where the exercise has none. Empty for an imported
 *   session, which has no exercises.
 */
data class FinishedSessionActivity(
    val session: WorkoutSession,
    val exercises: List<ExerciseActivity>,
) {

    /**
     * What the session was: what Health Connect said, for one imported from it, and otherwise
     * what its exercises make it.
     */
    val activity: WorkoutActivity
        get() = session.healthConnectActivity ?: WorkoutActivity.of(exercises)
}

/**
 * How many past sessions sharing them with Health Connect could send.
 *
 * @property logged the sessions logged in Titan.
 * @property fromFiles the sessions imported from another app's export file, which the app they
 *   came from may have written to Health Connect already.
 */
data class SessionsToShare(
    val logged: Int,
    val fromFiles: Int,
)
