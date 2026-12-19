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

/** Shares the workouts and weigh-ins logged before the user connected Health Connect. */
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

    /** How much there is to share from [startedFrom] on, whatever is granted. */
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

    /** Where a run of [request] starts, with the rows it will deal with counted. */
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

    /** Writes the next batch of [request] after [position], and says where the run is now. */
    @Suppress("TooGenericExceptionCaught")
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
        val batch = measurements.getToShare(
            measuredFrom = request.startedFrom,
            withWeight = HealthConnectBodyMetric.WEIGHT in writable,
            withBodyFat = HealthConnectBodyMetric.BODY_FAT in writable,
            beforeMeasuredAt = position.beforeAt,
            beforeId = position.beforeId,
            limit = batchSize,
        )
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

    /** Writes [requests] in one pass and answers how many were written. */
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

        /** Rows per batch. */
        const val BATCH_SIZE: Int = 25
    }
}
