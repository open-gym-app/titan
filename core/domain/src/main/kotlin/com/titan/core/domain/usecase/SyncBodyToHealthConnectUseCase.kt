package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectBodyReading
import com.titan.core.domain.healthconnect.HealthConnectBodyRemoval
import com.titan.core.domain.healthconnect.HealthConnectBodySyncRequest
import com.titan.core.domain.healthconnect.HealthConnectBodyWrite
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.healthconnect.HealthConnectVersions
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.repository.BodyMeasurementRepository
import kotlinx.coroutines.CancellationException

/**
 * Brings body measurements' Health Connect records in line with their rows: a `WeightRecord` for an entry's weight and
 * a `BodyFatRecord` for its body fat, each where the entry has one and the user has allowed it.
 */
class SyncBodyToHealthConnectUseCase(
    private val healthConnect: HealthConnect,
    private val measurements: BodyMeasurementRepository,
    private val versions: HealthConnectVersions,
) {

    /** One entry's pass: [invoke] over a list of one, and what was done with it. */
    suspend operator fun invoke(
        measurementId: Long,
        measuredAt: Long,
    ): Result<HealthConnectBodySyncOutcome> =
        invoke(listOf(HealthConnectBodySyncRequest(measurementId, measuredAt))).map { it.single() }

    /** A pass over every one of [requests], and what was done with each, in their order. */
    suspend operator fun invoke(
        requests: List<HealthConnectBodySyncRequest>,
    ): Result<List<HealthConnectBodySyncOutcome>> {
        // Cancellation is rethrown; any other failure is returned.
        return runCatching {
            val availability = healthConnect.availability()
            if (availability != HealthConnectAvailability.AVAILABLE) {
                Result.failure(HealthConnectError.Unavailable(availability))
            } else {
                sync(requests)
            }
        }.getOrElse { failure ->
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }

    private suspend fun sync(requests: List<HealthConnectBodySyncRequest>): Result<List<HealthConnectBodySyncOutcome>> {
        val granted = healthConnect.grantedAccess()
        val writable = HealthConnectBodyMetric.entries.filter { it.writeAccess in granted }
        if (writable.isEmpty()) {
            return Result.failure(HealthConnectError.NotPermitted(HealthConnectAccess.WRITE_WEIGHT))
        }
        return Result.success(writeGranted(requests, writable))
    }

    /**
     * Brings every one of [requests]' records in line with its row for each of [writable], and says what was done with
     * each, in their order.
     */
    internal suspend fun writeGranted(
        requests: List<HealthConnectBodySyncRequest>,
        writable: List<HealthConnectBodyMetric>,
    ): List<HealthConnectBodySyncOutcome> {
        val read = plan(requests, writable)
        if (read.readings.isEmpty()) {
            if (read.removals.isNotEmpty()) healthConnect.deleteBodyReadings(read.removals)
            return read.outcomes
        }
        val version = versions.next(atLeast = read.latestUpdate)
        val pass = plan(requests, writable)
        if (pass.removals.isNotEmpty()) healthConnect.deleteBodyReadings(pass.removals)
        if (pass.readings.isNotEmpty()) {
            healthConnect.writeBodyReadings(
                pass.readings.map { (measurementId, reading) ->
                    HealthConnectBodyWrite(
                        measurementId,
                        version,
                        reading,
                    )
                },
            )
        }
        return pass.outcomes
    }

    /** What a pass over [requests] would write and remove for each of [writable], from the rows as they are now. */
    private suspend fun plan(
        requests: List<HealthConnectBodySyncRequest>,
        writable: List<HealthConnectBodyMetric>,
    ): BodyPass {
        val readings = mutableListOf<Pair<Long, HealthConnectBodyReading>>()
        var latestUpdate = Long.MIN_VALUE
        val removals = mutableListOf<HealthConnectBodyRemoval>()
        val outcomes = requests.map { (measurementId, measuredAt) ->
            val entry = measurements.get(measurementId)?.takeIf { it.createdAt == measuredAt }
            when {
                entry == null -> {
                    writable.forEach { removals += HealthConnectBodyRemoval(measurementId, measuredAt, it) }
                    HealthConnectBodySyncOutcome.REMOVED
                }

                entry.fromHealthConnect -> HealthConnectBodySyncOutcome.IMPORTED

                else -> {
                    writable.forEach { metric ->
                        val value = entry.valueOf(metric)
                        if (value == null) {
                            removals += HealthConnectBodyRemoval(measurementId, measuredAt, metric)
                        } else {
                            readings += measurementId to HealthConnectBodyReading(metric, measuredAt, value)
                            latestUpdate = maxOf(latestUpdate, entry.updatedAt)
                        }
                    }
                    HealthConnectBodySyncOutcome.WRITTEN
                }
            }
        }
        return BodyPass(outcomes, readings, removals, latestUpdate)
    }

    /**
     * One pass's writes, by measurement id, and removals, with what was done with each entry and the latest
     * `updated_at` among the entries it writes.
     */
    private class BodyPass(
        val outcomes: List<HealthConnectBodySyncOutcome>,
        val readings: List<Pair<Long, HealthConnectBodyReading>>,
        val removals: List<HealthConnectBodyRemoval>,
        val latestUpdate: Long,
    )
}

/** What [SyncBodyToHealthConnectUseCase] did with an entry it was allowed to look at. */
enum class HealthConnectBodySyncOutcome {

    /** Each granted figure written, or removed where the entry no longer holds it. */
    WRITTEN,

    /** The entry is gone. */
    REMOVED,

    /** Came from Health Connect in the first place. */
    IMPORTED,
}

/** [metric]'s figure on this entry, in [HealthConnectBodyReading.value]'s units, or null. */
internal fun BodyMeasurement.valueOf(metric: HealthConnectBodyMetric): Long? =
    when (metric) {
        HealthConnectBodyMetric.WEIGHT -> weight
        HealthConnectBodyMetric.BODY_FAT -> bodyFat?.toLong()
    }
