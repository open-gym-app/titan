package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectCalories
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.healthconnect.HealthConnectSegment
import com.titan.core.domain.healthconnect.HealthConnectSession
import com.titan.core.domain.healthconnect.HealthConnectSetMetric
import com.titan.core.domain.healthconnect.HealthConnectSetsConsent
import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.healthconnect.HealthConnectVersions
import com.titan.core.domain.healthconnect.SetFigures
import com.titan.core.domain.healthconnect.SetSegments
import com.titan.core.domain.healthconnect.removeSetFiguresExcept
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
 * beside it as a `TotalCaloriesBurnedRecord` and its cardio sets' distance, elevation and steps as
 * a `DistanceRecord`, an `ElevationGainedRecord` and a `StepsRecord` each.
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
 * ### Read again under the version
 *
 * The version decides which of two writes of a session Health Connect keeps, so it has to be
 * taken before the row it is written with is read, not after. Two writes can be over the same
 * session at once: the job of a rename, and the sharing of past workouts. Were the row read first,
 * a write that read it before the rename could take its version after the rename's job took one,
 * and the old name would win over the new one. So the row is read once, for whether it is written
 * at all and the `updated_at` the version must reach, the version is taken, and the row is read
 * again: what is written is what that second read found, and the sets the segments and the
 * cardio figures are made from are read after it, so a set edited between the two reads goes out
 * as edited. A write that read before an edit then writes the edit, or loses to the edit's own
 * job, which takes its version later still.
 *
 * ### What is written
 *
 * The session's span, its name as the record's title, its notes, and what kind of workout it was
 * ([com.titan.core.domain.model.WorkoutActivity.of], from the disciplines and activities of the
 * exercises with a completed set: a session on the treadmill is a run, one on the rower a row).
 *
 * ### The sets go inside the session record
 *
 * A segment per completed set, with its reps, weight, set index and RPE ([SetSegments], which says
 * when each one was), where two things hold: Health Connect here stores those fields
 * ([com.titan.core.domain.healthconnect.HealthConnect.supportsSets]), and the user has agreed to
 * share them ([HealthConnectSetsConsent]). Otherwise the record is written without segments, and a
 * rewrite after the user withdraws takes them out of it.
 *
 * A record Health Connect refuses as invalid while it holds segments — a segment type the
 * provider will not pair with the session's, a figure out of its range — is written again without
 * them. The sets are the only part of it Titan cannot check against every provider version, and
 * losing them is better than losing the workout: the sync job would otherwise fail on every
 * attempt, and the backfill skip the session as one Health Connect will not hold.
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
 * ### Each cardio set's distance, elevation and steps go with it too
 *
 * A run logged here is more than a span of time: its sets hold how far, how high and how many
 * steps. Each set with a figure and a duration has a record per figure over the time the set took,
 * held inside the session ([SetFigures], which says what has no record), under the same version as
 * the session, each figure where its own permission is granted ([HealthConnectSetMetric]) and
 * never without the session's.
 *
 * A rewrite has to take out what no longer applies — a set deleted, a figure cleared, a duration
 * removed — and nothing on this side says which records an earlier write made: the job keeps no
 * state, and the sets that would name them may be gone. So after writing, the job asks Health
 * Connect which of Titan's own records of each figure the session has
 * ([com.titan.core.domain.healthconnect.HealthConnect.readSetFigureIds]) and deletes those this
 * write did not make. That costs a read per figure granted on every write, which is a handful of
 * calls on a job that runs a few times a day, and it is exact: it finds what is there, not what a
 * record of earlier writes says should be. Deleting by every key the session's sets could have
 * instead would miss a set that is no longer there to give its id, and persisting what was written
 * would be a second answer, beside Health Connect's own, that a user deleting records in Health
 * Connect would make wrong.
 *
 * ### Steps
 *
 * Steps are the one figure another app is almost certainly counting at the same time: the phone's
 * own step counter, or a watch's. Health Connect's daily total does not add the two up. Its
 * aggregate keeps, for every stretch of time several apps' records cover, the figure of the app
 * the user ranks highest in its "App priority" list, and leaves out apps the user removed from that
 * list — "the Aggregate API accounts for any duplicate data and keeps only the data from the app
 * with the highest priority", with "the number of steps taken or the distance covered" as its own
 * example ([developer.android.com, "Aggregate data affected by user-selected apps
 * priorities"](https://developer.android.com/health-and-fitness/guides/health-connect/develop/aggregate-data)).
 * The provider's source does the same, minute by minute: `PriorityRecordsAggregator` in AOSP's
 * `packages/modules/HealthFitness` sweeps the records' boundaries and adds, for each stretch, only
 * the highest-priority record open over it, prorated, for `StepsRecord`, `DistanceRecord` and
 * `ElevationGainedRecord` alike. So the steps are written: in the day's total, a set's steps take
 * the place of the counter's over the minutes the set ran, or give way to it, depending on the
 * order the user chose. An app that sums raw step records itself would count them twice, as it
 * would any two step counters; Health Connect's guidance is to use the aggregate for exactly that
 * reason.
 *
 * Three caveats. The source read is the platform module, Android 14 and later; on Android 13 the
 * provider is the Health Connect app, which is not open source, and only the documentation above
 * speaks for it. The same aggregator also keeps one record per stretch among a single app's
 * records — the most recently modified — so Titan's own sets must not overlap, or the day's total
 * would lose a set's figure rather than gain one: [SetFigures] lays them end to end. And none of
 * this has been checked against a phone's own counter on a device; the decision rests on the
 * documentation and the source.
 *
 * ### What is not written
 *
 * - A session imported *from* Health Connect, nor its calories. It is already there, under the
 *   id of the app that recorded it, and writing it back would put the same workout in twice.
 * - A session imported from another app's file
 *   ([com.titan.core.domain.model.WorkoutSession.importedFromFile]), whatever is edited on it.
 *   The app it came from may have written it to Health Connect already, which is why sharing
 *   past workouts leaves these out unless the user ticks them in ([BackfillHealthConnectUseCase]);
 *   an edit here is no such choice. Without this, renaming one, typing its note, correcting its
 *   calories — or only opening its recap, when that reads a watch's calories over it and asks for
 *   a sync — would put a second copy in Health Connect that the user had declined. The cost falls
 *   on a user who did tick them in: an edit made afterwards reaches Health Connect when they share
 *   past workouts again, which rewrites each in place.
 * - A session still in progress, or one that does not exist. Neither is a failure: there is
 *   nothing to write yet, or any more.
 *
 * ### A session deleted while it was being written
 *
 * The row is read before the writes, and the user can delete the session while they are
 * in flight — the recap of a workout just finished is a screen with a delete on it, and this job
 * runs within seconds of the finish. [DeleteSessionUseCase] queues the removal of the records,
 * but that job can run before a write here lands, and would then delete nothing and leave the
 * record this write is about to make. So the row is read again once the writes are over — a
 * write that threw included, since a retry would find no row and could not name the record an
 * earlier write of this run had made — and a session gone by then has those records removed, on
 * the terms [DeleteSessionFromHealthConnectUseCase] removes them: the sets' figures and the
 * calories where their permission is granted, then the session. Whichever of the two jobs runs
 * last, Health Connect ends without them.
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
    private val setsConsent: HealthConnectSetsConsent,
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
        return Result.success(writeGranted(sessionId, granted, includeFromFile = false))
    }

    /**
     * Writes session [sessionId]'s records under [granted], which holds
     * [HealthConnectAccess.WRITE_EXERCISE] — everything [invoke] does once it has checked the
     * provider and read the grant, and the same in every respect but one: a session imported from
     * another app's file is written only where [includeFromFile], which is the user's answer to
     * the backfill's question, and never for [invoke] (see "What is not written").
     *
     * Its own entry point for [BackfillHealthConnectUseCase], which writes a batch of sessions
     * under one read of the grant rather than one read per session: Health Connect counts every
     * call against the app's quota, and a year of workouts is hundreds of them. Unlike [invoke] it
     * throws what the provider throws, cancellation included, since the backfill decides itself
     * whether a failure is worth waiting out.
     */
    internal suspend fun writeGranted(
        sessionId: Long,
        granted: Set<HealthConnectAccess>,
        includeFromFile: Boolean,
    ): HealthConnectSyncOutcome {
        val read = sessions.getFinished(sessionId) ?: return HealthConnectSyncOutcome.NOT_FINISHED
        notWritten(read.session, includeFromFile)?.let { return it }
        val version = versions.next(atLeast = clock.nowMillis().coerceAtLeast(read.session.updatedAt))
        // What is written is what a read after the version was taken finds: see "Read again under
        // the version".
        val finished = sessions.getFinished(sessionId) ?: return HealthConnectSyncOutcome.NOT_FINISHED
        return notWritten(finished.session, includeFromFile) ?: writeFinished(finished, version, granted)
    }

    /**
     * Writes [finished]'s records under [version] and [granted], and removes them again if the
     * session was deleted while they were being written.
     */
    private suspend fun writeFinished(
        finished: FinishedSessionActivity,
        version: Long,
        granted: Set<HealthConnectAccess>,
    ): HealthConnectSyncOutcome {
        val session = finished.session
        val sessionId = session.id
        // Non-null for a finished row — `getFinished` reads only those.
        val completedAt = checkNotNull(session.completedAt) { "finished session ${session.id} has no completed_at" }
        val endedAt = HealthConnectSession.endOf(startedAt = session.createdAt, finishedAt = completedAt)

        // Read again once the writes are over, whether or not they all landed: see "A session
        // deleted while it was being written". A write that threw after an earlier one landed is
        // checked too, because its retry would find no row and could not name what to remove.
        // A cancelled run reads it too, past its cancellation, for the same reason: its retry, or
        // the request that replaced it, would find no row either.
        val writes = runCatching { writeRecords(finished, endedAt, version, granted) }
        val gone = withContext(NonCancellable) { sessions.getFinished(sessionId) == null }
        writes.exceptionOrNull()?.let { failure ->
            if (failure !is CancellationException) return@let
            if (gone) {
                runCatching {
                    removals?.requestDelete(
                        sessionId = session.id,
                        startedAt = session.createdAt,
                        finishedAt = completedAt,
                    )
                }
            }
            throw failure
        }
        if (gone) {
            removeRecords(session, endedAt, granted)
            return HealthConnectSyncOutcome.NOT_FINISHED
        }
        writes.getOrThrow()
        return HealthConnectSyncOutcome.WRITTEN
    }

    /**
     * Removes the records this run wrote for [session], deleted while they were being written:
     * its sets' figures and calories over `[session.createdAt, endedAt)`, each where its
     * permission is [granted], then the session.
     *
     * A removal that fails, or is cancelled, is queued with [removals] before the failure goes
     * on, because a retry of this job would find no row and could not name the records. Without
     * a queue the failure goes on alone.
     */
    private suspend fun removeRecords(
        session: WorkoutSession,
        endedAt: Long,
        granted: Set<HealthConnectAccess>,
    ) {
        val failure = runCatching {
            healthConnect.removeSessionFigures(session.id, session.createdAt, endedAt, granted)
            healthConnect.deleteSession(sessionId = session.id, startedAt = session.createdAt)
        }.exceptionOrNull() ?: return
        val queue = removals ?: throw failure
        queue.requestDelete(
            sessionId = session.id,
            startedAt = session.createdAt,
            finishedAt = checkNotNull(session.completedAt),
        )
        if (failure is CancellationException) throw failure
    }

    /**
     * Why [session] is not written — Health Connect's own, or a file import the user did not ask
     * to share — or null when it is.
     */
    private fun notWritten(
        session: WorkoutSession,
        includeFromFile: Boolean,
    ): HealthConnectSyncOutcome? =
        when {
            session.isImported -> HealthConnectSyncOutcome.IMPORTED
            session.importedFromFile && !includeFromFile -> HealthConnectSyncOutcome.FROM_FILE
            else -> null
        }

    /**
     * Writes [finished]'s session record over `[createdAt, endedAt)` under [version], then its
     * calories and its sets' figures, each where its permission is [granted].
     */
    private suspend fun writeRecords(
        finished: FinishedSessionActivity,
        endedAt: Long,
        version: Long,
        granted: Set<HealthConnectAccess>,
    ) {
        val session = finished.session
        val record = HealthConnectSession(
            startedAt = session.createdAt,
            endedAt = endedAt,
            activity = finished.activity,
            title = session.name,
            notes = session.notes,
            segments = segmentsOf(session, endedAt),
        )
        try {
            healthConnect.writeSession(sessionId = session.id, version = version, session = record)
        } catch (refused: IllegalArgumentException) {
            // A record refused only for its sets goes without them: see "The sets go inside the
            // session record". One refused without any is the row's own fault, and is thrown.
            if (record.segments.isEmpty()) throw refused
            healthConnect.writeSession(
                sessionId = session.id,
                version = version,
                session = record.copy(segments = emptyList()),
            )
        }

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

        writeSetFigures(session.id, session.createdAt, endedAt, version, granted)
    }

    private suspend fun segmentsOf(
        session: WorkoutSession,
        endedAt: Long,
    ): List<HealthConnectSegment> {
        // A support check that throws reads as no support, as on the settings screen: the session
        // record is still written, without the sets, rather than not at all.
        val supported = runCatching { healthConnect.supportsSets() }.getOrDefault(false)
        if (!supported || !setsConsent.isGiven()) return emptyList()
        return SetSegments.of(sessions.getPerformedSets(session.id), session.createdAt, endedAt)
    }

    /**
     * Writes the figures of session [sessionId]'s cardio sets that [granted] allows, then removes
     * every earlier record of those figures this write did not make — see "Each cardio set's
     * distance, elevation and steps go with it too". A figure whose permission is not granted is
     * left alone either way: Health Connect asks for the write permission to delete.
     */
    private suspend fun writeSetFigures(
        sessionId: Long,
        startedAt: Long,
        endedAt: Long,
        version: Long,
        granted: Set<HealthConnectAccess>,
    ) {
        val metrics = HealthConnectSetMetric.entries.filterTo(mutableSetOf()) { it.writeAccess in granted }
        if (metrics.isEmpty()) return
        val figures = SetFigures.of(sessions.getCardioSets(sessionId), startedAt, endedAt, metrics)
        if (figures.isNotEmpty()) healthConnect.writeSetFigures(sessionId, startedAt, version, figures)
        metrics.forEach { metric ->
            healthConnect.removeSetFiguresExcept(
                metric = metric,
                sessionId = sessionId,
                sessionStartedAt = startedAt,
                sessionEndedAt = endedAt,
                keep = figures.filter { it.metric == metric }.mapTo(mutableSetOf()) { it.setId },
            )
        }
    }

    private companion object {
        val CALORIES = SessionEffortValidator.CALORIES_MIN..SessionEffortValidator.CALORIES_MAX
    }
}

/** What [SyncToHealthConnectUseCase] did with a session it was allowed to look at. */
enum class HealthConnectSyncOutcome {

    /**
     * Written, or rewritten over an earlier write of the same session — with its calories and its
     * sets' figures, or the records of the ones it no longer has removed, where each is granted.
     */
    WRITTEN,

    /**
     * Still in progress, or gone. Nothing to write — or, for a session deleted while its records
     * were being written, those records removed again.
     */
    NOT_FINISHED,

    /** Came from Health Connect in the first place. Nothing to write back. */
    IMPORTED,

    /**
     * Came from another app's file, which may have written it to Health Connect already. Not
     * written unless the user asked for these when sharing past workouts.
     */
    FROM_FILE,
}
