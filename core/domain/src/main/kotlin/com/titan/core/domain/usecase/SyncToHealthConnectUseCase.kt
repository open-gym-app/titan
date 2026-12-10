package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectCalories
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.healthconnect.HealthConnectSession
import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.healthconnect.HealthConnectVersions
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.FinishedSessionActivity
import com.titan.core.domain.repository.HealthConnectSessionRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.validation.SessionEffortValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Writes one finished session to Health Connect as an `ExerciseSessionRecord`, with its calories
 * beside it as a `TotalCaloriesBurnedRecord`.
 *
 * Run from a queued background job (see [com.titan.core.domain.healthconnect.HealthConnectSyncScheduler]),
 * which is asked for by every place a session's records go out of date: [FinishSessionUseCase]
 * when a workout is closed out, whichever way it was closed — the workout screen's END or the
 * idle nudge's "Finish now" — and [RenameSessionUseCase], the recap's note,
 * [RecordSessionEffortUseCase]'s calories and [ReadSessionFromHealthConnectUseCase]'s when what the
 * records say changes afterwards. It can be called again for the same session at any time: the
 * records are keyed by the session, so a second write replaces the first rather than adding a
 * copy.
 *
 * ### The version is the time of the write, and only climbs
 *
 * Health Connect keeps the write with the higher version, so the version has to grow with every
 * write that should win — and every write here should, since each one reads the row as it is
 * now. The row's `updated_at` does not grow with a rename or a note: both leave it alone on
 * purpose, as a change to how the workout is described rather than to what was performed (see
 * [RenameSessionUseCase]). The clock does. It is held to at least `updated_at`, so the first
 * write is never below what the row itself says, and handed to [versions], which raises it above
 * every version written before: a clock set back between two writes would otherwise give the
 * second a lower version, which Health Connect ignores, and leave the record stale.
 *
 * ### What is written
 *
 * The session's span, its name as the record's title, its notes, and what kind of workout it was
 * ([com.titan.core.domain.model.WorkoutActivity.of], from the disciplines and activities of the
 * exercises with a completed set: a session on the treadmill is a run, one on the rower a row).
 * Not the sets: an `ExerciseSessionRecord` has segments and laps, but no slot for a weight or a
 * rep count, and a segment per exercise would be a timeline Titan never recorded — sets are
 * logged when they are done, not timed from a start.
 *
 * ### The calories go with the session, and only with it
 *
 * When the session record is written and [HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED] is
 * granted, the session's calories are written over the same span and under the same version, so
 * the two records always describe one workout and a rewrite replaces both. A session with no
 * figure — never estimated, or cleared on the recap — has its calories record removed instead:
 * the job does not know whether an earlier write left one, and removing a record that is not
 * there is no error. A figure outside [SessionEffortValidator]'s bounds, which only a restored
 * file can carry, is treated as none, since Health Connect refuses an energy below zero and the
 * app would not have accepted it either.
 *
 * So is a figure read *from* Health Connect ([CalorieSource.HEALTH_CONNECT]). It is there already,
 * under the app that measured it, and the same figure again under Titan's name would be one
 * workout's energy twice in the day's total — an app that adds up the records it reads would show
 * it so. Its record is removed instead, which is what takes the estimate the finish wrote back out
 * once a watch's figure has replaced it.
 *
 * Without the calories permission the session is still written, and its calories are left
 * alone. Without the exercise permission nothing is written at all, so Health Connect never
 * holds a figure for a workout it does not have. The session goes first for the same reason: a
 * calories write that fails comes back as a failure to retry, and the retry writes both again.
 *
 * ### What is not written
 *
 * - A session imported *from* Health Connect, nor its calories. It is already there, under the
 *   id of the app that recorded it, and writing it back would put the same workout in twice.
 * - A session still in progress, or one that does not exist. Neither is a failure: there is
 *   nothing to write yet, or any more.
 *
 * ### A session deleted while it was being written
 *
 * The row is read once, before the writes, and the user can delete the session while they are
 * in flight — the recap of a workout just finished is a screen with a delete on it, and this job
 * runs within seconds of the finish. [DeleteSessionUseCase] queues the removal of the records,
 * but that job can run before a write here lands, and would then delete nothing and leave the
 * record this write is about to make. So the row is read again once the writes are over — a
 * write that threw included, since a retry would find no row and could not name the record an
 * earlier write of this run had made — and a session gone by then has those records removed, on
 * the terms [DeleteSessionFromHealthConnectUseCase] removes them: the calories where their
 * permission is granted, then the session. Whichever of the two jobs runs last, Health Connect
 * ends without them.
 *
 * A removal here that fails is handed to [removals], the queue [DeleteSessionUseCase] asks,
 * rather than to this job's retry, for the same reason: the retry would find no row and could
 * not name the records, where the queued delete carries the start they are keyed by. So is the
 * removal for a run cancelled mid-write — stopped by WorkManager, or replaced by a later request
 * — once the row is found gone: a write that landed before the cancellation is a record the
 * delete's own job may already have looked for and missed.
 *
 * ### Refusals
 *
 * [HealthConnectError.Unavailable] and [HealthConnectError.NotPermitted] come back in the
 * [Result] rather than as exceptions — both are the ordinary state of an app whose user never
 * connected it, and the finish path drops them without a word. Anything the provider throws comes
 * back in the [Result] too, except a cancellation, which is not a failure and is rethrown.
 */
class SyncToHealthConnectUseCase(
    private val healthConnect: HealthConnect,
    private val sessions: HealthConnectSessionRepository,
    private val versions: HealthConnectVersions,
    private val clock: Clock = Clock.SYSTEM,
    private val removals: HealthConnectSyncScheduler? = null,
) {

    suspend operator fun invoke(sessionId: Long): Result<HealthConnectSyncOutcome> {
        // `runCatching` for a provider's failure, with the one thing it gets wrong put right: a
        // cancellation is not a failure, and a caller whose scope has gone must not be told the
        // call came back. The availability check is inside it too — it asks the package
        // manager, which can throw, and a throw from here would escape a finish that has
        // already been saved.
        return runCatching {
            val availability = healthConnect.availability()
            if (availability != HealthConnectAvailability.AVAILABLE) {
                Result.failure(HealthConnectError.Unavailable(availability))
            } else {
                write(sessionId)
            }
        }.getOrElse { failure ->
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }

    private suspend fun write(sessionId: Long): Result<HealthConnectSyncOutcome> {
        val granted = healthConnect.grantedAccess()
        if (HealthConnectAccess.WRITE_EXERCISE !in granted) {
            return Result.failure(HealthConnectError.NotPermitted(HealthConnectAccess.WRITE_EXERCISE))
        }

        val finished = sessions.getFinished(sessionId)
            ?: return Result.success(HealthConnectSyncOutcome.NOT_FINISHED)
        val session = finished.session
        if (session.isImported) return Result.success(HealthConnectSyncOutcome.IMPORTED)

        // Read again once the writes are over, whether or not they all landed: see "A session
        // deleted while it was being written". A write that threw after an earlier one landed is
        // checked too, because its retry would find no row and could not name what to remove.
        // A cancelled run reads it too, past its cancellation, for the same reason: its retry, or
        // the request that replaced it, would find no row either.
        val writes = runCatching { writeRecords(finished, granted) }
        val gone = withContext(NonCancellable) { sessions.getFinished(sessionId) == null }
        writes.exceptionOrNull()?.let { failure ->
            if (failure !is CancellationException) return@let
            if (gone) runCatching { removals?.requestDelete(sessionId = session.id, startedAt = session.createdAt) }
            throw failure
        }
        if (gone) {
            removeRecords(session, granted)
            return Result.success(HealthConnectSyncOutcome.NOT_FINISHED)
        }
        writes.getOrThrow()
        return Result.success(HealthConnectSyncOutcome.WRITTEN)
    }

    /**
     * Removes the records this run wrote for [session], deleted while they were being written:
     * the calories where their permission is [granted], then the session.
     *
     * A removal that fails, or is cancelled, is queued with [removals] before the failure goes
     * on, because a retry of this job would find no row and could not name the records. Without
     * a queue the failure goes on alone.
     */
    private suspend fun removeRecords(
        session: WorkoutSession,
        granted: Set<HealthConnectAccess>,
    ) {
        val failure = runCatching {
            if (HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED in granted) {
                healthConnect.deleteCalories(sessionId = session.id, startedAt = session.createdAt)
            }
            healthConnect.deleteSession(sessionId = session.id, startedAt = session.createdAt)
        }.exceptionOrNull() ?: return
        val queue = removals ?: throw failure
        queue.requestDelete(sessionId = session.id, startedAt = session.createdAt)
        if (failure is CancellationException) throw failure
    }

    /** Writes [finished]'s session record, then its calories where their permission is [granted]. */
    private suspend fun writeRecords(
        finished: FinishedSessionActivity,
        granted: Set<HealthConnectAccess>,
    ) {
        val session = finished.session
        // Non-null for a finished row — `getFinished` reads only those.
        val completedAt = checkNotNull(session.completedAt) { "finished session ${session.id} has no completed_at" }
        val version = versions.next(atLeast = clock.nowMillis().coerceAtLeast(session.updatedAt))
        // At least a second long. Health Connect refuses a session that ends where it starts, and
        // a backwards clock adjustment mid-workout can leave a finish stamped before its start —
        // `FinishSessionUseCase` clamps the duration it reports for the same reason. The workout
        // happened; a second-long record of it is closer to the truth than no record at all.
        val endedAt = completedAt.coerceAtLeast(session.createdAt + MIN_DURATION_MILLIS)
        healthConnect.writeSession(
            sessionId = session.id,
            version = version,
            session = HealthConnectSession(
                startedAt = session.createdAt,
                endedAt = endedAt,
                activity = finished.activity,
                title = session.name,
                notes = session.notes,
            ),
        )

        if (HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED in granted) {
            val kilocalories = session.calories
                ?.takeIf { it in CALORIES && session.caloriesSource != CalorieSource.HEALTH_CONNECT }
            if (kilocalories == null) {
                healthConnect.deleteCalories(sessionId = session.id, startedAt = session.createdAt)
            } else {
                healthConnect.writeCalories(
                    sessionId = session.id,
                    version = version,
                    calories = HealthConnectCalories(
                        startedAt = session.createdAt,
                        endedAt = endedAt,
                        kilocalories = kilocalories,
                        source = session.caloriesSource,
                    ),
                )
            }
        }
    }

    private companion object {
        const val MIN_DURATION_MILLIS = 1_000L

        val CALORIES = SessionEffortValidator.CALORIES_MIN..SessionEffortValidator.CALORIES_MAX
    }
}

/** What [SyncToHealthConnectUseCase] did with a session it was allowed to look at. */
enum class HealthConnectSyncOutcome {

    /**
     * Written, or rewritten over an earlier write of the same session — with its calories, or
     * their record removed, when that is granted too.
     */
    WRITTEN,

    /**
     * Still in progress, or gone. Nothing to write — or, for a session deleted while its records
     * were being written, those records removed again.
     */
    NOT_FINISHED,

    /** Came from Health Connect in the first place. Nothing to write back. */
    IMPORTED,
}
