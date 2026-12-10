package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBackfillCount
import com.titan.core.domain.healthconnect.HealthConnectBackfillPhase
import com.titan.core.domain.healthconnect.HealthConnectBackfillPosition
import com.titan.core.domain.healthconnect.HealthConnectBackfillRequest
import com.titan.core.domain.healthconnect.HealthConnectBackfillStep
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectBodySyncRequest
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.repository.BodyMeasurementRepository
import com.titan.core.domain.repository.HealthConnectSessionRepository
import kotlinx.coroutines.CancellationException

/**
 * Shares the workouts and weigh-ins logged before the user connected Health Connect — what the
 * sync, which writes a workout when it is finished or edited and an entry when it is saved, never
 * sends on its own.
 *
 * Run batch by batch from a WorkManager job
 * ([com.titan.core.domain.healthconnect.HealthConnectBackfillRunner]), which the user starts from
 * the Health Connect screen and nothing else does: [begin] once, then [step] until it finishes,
 * the job storing the [HealthConnectBackfillPosition] between batches.
 *
 * ### The same records the sync writes, under the same keys
 *
 * Each session is written by [SyncToHealthConnectUseCase] and each entry by
 * [SyncBodyToHealthConnectUseCase], exactly as they write one that was just finished or saved:
 * the session with its calories and its cardio sets' figures, each figure where its permission is
 * granted, and each entry's weight and body fat. So every record goes under the client record id
 * those two give it, and Health Connect upserts by that id. That is the whole of the duplicate
 * guarantee: a run repeated, a run resumed from an older position after a kill, or a workout the
 * sync already wrote, replaces a record rather than adding one.
 *
 * ### What is left out
 *
 * - **Sessions imported from Health Connect**, and entries too — they are there already, under the
 *   app that recorded them. The queries leave them out, and both sync use cases would refuse them
 *   anyway.
 * - **Sessions imported from another app's file**, unless the user asks for them
 *   ([HealthConnectBackfillRequest.includeFileImports]). Apps Titan imports from can write their
 *   workouts to Health Connect themselves, and a workout imported from one that did would show
 *   twice in every app that reads Health Connect: once under the app it came from, once under
 *   Titan. Titan cannot check — reading another app's records reaches back only 30 days before
 *   the first grant — so the import marks the session
 *   ([com.titan.core.domain.model.WorkoutSession.importedFromFile]) and the user, who knows which
 *   app they used, decides. The everyday sync never writes these at all, so an edit cannot send
 *   one the user left out. A history a version 1 build imported, before that mark existed, reads
 *   as logged here: nothing on its rows tells it apart, and no published build left one (see
 *   `docs/PERSISTENCE.md`).
 * - **Workouts, if the exercise write is not granted**, and entries holding no figure whose
 *   write is — none at all if neither body figure's is: [begin] counts only what may be written,
 *   and a run with nothing writable is refused.
 *
 * ### Newest first, a batch at a time
 *
 * Newest first, because the recent workouts are the ones a user goes looking for in Health
 * Connect, and a run stopped part way has sent those. A batch is [batchSize] rows under one read
 * of the grant: the grant is read again for every batch, so access taken back in Health Connect's
 * settings stops the run within a batch, while a grant read per row would be one more call against
 * the quota per workout. A batch of sessions is written a session at a time, each its own records;
 * a batch of entries goes in one pass of the body sync, one write call for all of them.
 *
 * ### Failures
 *
 * [step] never throws, except a cancellation: a write that fails comes back as
 * [HealthConnectBackfillStep.Stopped], positioned just after the last session written, or before
 * the batch of entries whose pass threw, so whoever runs it can decide what the failure means — a
 * refusal ends the run, a rate limit is waited out — and pick up from there.
 *
 * Except one failure, which is the row's own: an `IllegalArgumentException`, which a record
 * Health Connect will not hold throws — built by the client from figures it rejects, or refused by
 * the provider as an invalid argument. Writing that row again would fail the same way, every
 * attempt and every run, and since a run goes newest first it would hold back everything older. So
 * the row is skipped: counted as dealt with, not as shared. An entry is only known to be the one
 * at fault once it is on its own, so a batch of entries that throws one is written again an entry
 * at a time.
 */
class BackfillHealthConnectUseCase(
    private val healthConnect: HealthConnect,
    private val sessions: HealthConnectSessionRepository,
    private val measurements: BodyMeasurementRepository,
    private val syncSession: SyncToHealthConnectUseCase,
    private val syncBody: SyncBodyToHealthConnectUseCase,
    private val batchSize: Int = BATCH_SIZE,
) {

    init {
        require(batchSize > 0) { "a batch must hold at least one row, was $batchSize" }
    }

    /**
     * How much there is to share from [startedFrom] on, whatever is granted — the screen says what
     * the grant leaves out. Local reads only.
     */
    suspend fun count(startedFrom: Long): HealthConnectBackfillCount {
        val toShare = sessions.countToShare(startedFrom)
        val entries = measurements.countToShare(startedFrom)
        return HealthConnectBackfillCount(
            workouts = toShare.logged,
            workoutsFromFiles = toShare.fromFiles,
            measurements = entries.withEither,
            measurementsWithWeight = entries.withWeight,
            measurementsWithBodyFat = entries.withBodyFat,
        )
    }

    /**
     * Where a run of [request] starts, with the rows it will deal with counted — the workouts if
     * the exercise write is granted, and the entries holding a body figure whose write is. A
     * refusal when nothing may be written, or Health Connect is not there; whatever the provider
     * throws otherwise, except a cancellation.
     */
    suspend fun begin(request: HealthConnectBackfillRequest): Result<HealthConnectBackfillPosition> =
        runCatching {
            val availability = healthConnect.availability()
            if (availability != HealthConnectAvailability.AVAILABLE) {
                throw HealthConnectError.Unavailable(availability)
            }
            val granted = healthConnect.grantedAccess()
            val workouts = HealthConnectAccess.WRITE_EXERCISE in granted
            val body = writableBody(granted)
            if (!workouts && body.isEmpty()) throw HealthConnectError.NotPermitted(HealthConnectAccess.WRITE_EXERCISE)

            val count = count(request.startedFrom)
            val fromFiles = if (request.includeFileImports) count.workoutsFromFiles else 0
            val workoutTotal = if (workouts) count.workouts + fromFiles else 0
            val measurementTotal = count.measurementsWritable(body)
            HealthConnectBackfillPosition(
                phase = if (workouts) HealthConnectBackfillPhase.WORKOUTS else HealthConnectBackfillPhase.MEASUREMENTS,
                total = workoutTotal + measurementTotal,
            )
        }.onFailure { if (it is CancellationException) throw it }

    /**
     * Writes the next batch of [request] after [position], and says where the run is now.
     *
     * The workouts' pass runs out into the entries', and that one into the end. A workouts' pass
     * without the exercise write — taken back since the run began — stops with
     * [HealthConnectError.NotPermitted]; an entries' pass with neither body figure's write ends the
     * run instead, since [begin] only counted entries when one was granted and a run that has sent
     * every workout has done what it can.
     */
    @Suppress("TooGenericExceptionCaught") // As [writing]: the runner tells the failures apart.
    suspend fun step(
        request: HealthConnectBackfillRequest,
        position: HealthConnectBackfillPosition,
    ): HealthConnectBackfillStep {
        if (position.phase == HealthConnectBackfillPhase.DONE) return HealthConnectBackfillStep.Finished(position)
        val granted = try {
            val availability = healthConnect.availability()
            if (availability != HealthConnectAvailability.AVAILABLE) {
                return HealthConnectBackfillStep.Stopped(position, HealthConnectError.Unavailable(availability))
            }
            healthConnect.grantedAccess()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            return HealthConnectBackfillStep.Stopped(position, failure)
        }
        // The page each pass reads is a local read outside [writing], and comes before any write.
        // One that throws — the database closed under a restore, say — stops the step where it
        // began, as a write that throws does, so the runner retries it rather than the job ending
        // on an exception this promises not to throw.
        return try {
            when (position.phase) {
                HealthConnectBackfillPhase.WORKOUTS -> shareWorkouts(request, position, granted)
                else -> shareMeasurements(request, position, writableBody(granted))
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            HealthConnectBackfillStep.Stopped(position, failure)
        }
    }

    private suspend fun shareWorkouts(
        request: HealthConnectBackfillRequest,
        position: HealthConnectBackfillPosition,
        granted: Set<HealthConnectAccess>,
    ): HealthConnectBackfillStep {
        if (HealthConnectAccess.WRITE_EXERCISE !in granted) {
            return HealthConnectBackfillStep.Stopped(
                position,
                HealthConnectError.NotPermitted(HealthConnectAccess.WRITE_EXERCISE),
            )
        }
        val batch = sessions.getToShare(
            startedFrom = request.startedFrom,
            includeFromFiles = request.includeFileImports,
            beforeStartedAt = position.beforeAt,
            beforeId = position.beforeId,
            limit = batchSize,
        )
        var current = position
        for (session in batch) {
            var written = false
            writing(current) {
                // A session Health Connect will not take as a record is skipped: see "Failures".
                written = try {
                    syncSession.writeGranted(session.id, granted, includeFromFile = request.includeFileImports) ==
                        HealthConnectSyncOutcome.WRITTEN
                } catch (_: IllegalArgumentException) {
                    false
                }
            }?.let { return it }
            current = current.copy(
                beforeAt = session.createdAt,
                beforeId = session.id,
                done = current.done + 1,
                shared = current.shared + if (written) 1 else 0,
            )
        }
        if (batch.size < batchSize) {
            current = current.copy(
                phase = HealthConnectBackfillPhase.MEASUREMENTS,
                beforeAt = Long.MAX_VALUE,
                beforeId = Long.MAX_VALUE,
            )
        }
        return HealthConnectBackfillStep.Advanced(current)
    }

    private suspend fun shareMeasurements(
        request: HealthConnectBackfillRequest,
        position: HealthConnectBackfillPosition,
        writable: List<HealthConnectBodyMetric>,
    ): HealthConnectBackfillStep {
        if (writable.isEmpty()) return finished(position)
        // Only the entries holding a figure that may be written: one holding only the other has
        // nothing to send, and [begin] did not count it.
        val batch = measurements.getToShare(
            measuredFrom = request.startedFrom,
            withWeight = HealthConnectBodyMetric.WEIGHT in writable,
            withBodyFat = HealthConnectBodyMetric.BODY_FAT in writable,
            beforeMeasuredAt = position.beforeAt,
            beforeId = position.beforeId,
            limit = batchSize,
        )
        // The whole batch in one pass, as the body sync's own job writes its entries: one write
        // call and at most one removal call for the batch, rather than up to two for every entry,
        // against the quota the run is waiting on. A pass that throws stops before the batch,
        // which the next attempt writes again under the same keys.
        val last = batch.lastOrNull() ?: return finished(position)
        var written = 0
        writing(position) {
            written = writeEntries(batch.map { HealthConnectBodySyncRequest(it.id, it.createdAt) }, writable)
        }?.let { return it }
        val current = position.copy(
            beforeAt = last.createdAt,
            beforeId = last.id,
            done = position.done + batch.size,
            shared = position.shared + written,
        )
        return if (batch.size < batchSize) finished(current) else HealthConnectBackfillStep.Advanced(current)
    }

    /**
     * Writes [requests] in one pass and answers how many were written. A pass Health Connect
     * refuses as holding a record it will not take is written again an entry at a time, so only
     * the entry at fault is left out (see "Failures").
     */
    private suspend fun writeEntries(
        requests: List<HealthConnectBodySyncRequest>,
        writable: List<HealthConnectBodyMetric>,
    ): Int =
        try {
            syncBody.writeGranted(requests, writable).count { it == HealthConnectBodySyncOutcome.WRITTEN }
        } catch (_: IllegalArgumentException) {
            if (requests.size == 1) 0 else requests.sumOf { writeEntries(listOf(it), writable) }
        }

    /**
     * Runs one session's or one batch of entries' [write], answering null when it landed and a
     * [HealthConnectBackfillStep.Stopped] at [position] — just before what it wrote — when it threw.
     * A cancellation is rethrown. Every other failure is caught, because which of them is a rate
     * limit, a refusal or a provider gone away is the runner's to tell apart: the step only says
     * where it stopped, and with what.
     */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun writing(
        position: HealthConnectBackfillPosition,
        write: suspend () -> Unit,
    ): HealthConnectBackfillStep.Stopped? =
        try {
            write()
            null
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            HealthConnectBackfillStep.Stopped(position, failure)
        }

    private fun finished(position: HealthConnectBackfillPosition) =
        HealthConnectBackfillStep.Finished(
            position.copy(
                phase = HealthConnectBackfillPhase.DONE,
                beforeAt = Long.MAX_VALUE,
                beforeId = Long.MAX_VALUE,
            ),
        )

    private fun writableBody(granted: Set<HealthConnectAccess>): List<HealthConnectBodyMetric> =
        HealthConnectBodyMetric.entries.filter { it.writeAccess in granted }

    companion object {

        /**
         * Rows per batch. Small enough that a run killed part way redoes little, and that the
         * position is stored often; large enough that the grant, read once a batch, costs a
         * fraction of the calls the writes do.
         */
        const val BATCH_SIZE: Int = 25
    }
}
