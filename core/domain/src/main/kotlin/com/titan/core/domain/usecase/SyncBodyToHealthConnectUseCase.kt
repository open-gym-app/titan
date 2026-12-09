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
 * Brings body measurements' Health Connect records in line with their rows: a `WeightRecord`
 * for an entry's weight and a `BodyFatRecord` for its body fat, each where the entry has one and
 * the user has allowed it.
 *
 * Run from a queued background job (see
 * [com.titan.core.domain.healthconnect.HealthConnectBodySyncScheduler]), asked for by the body
 * screen whenever an entry is logged, edited, deleted or put back, and by a file import for every
 * entry it stores. It reads the rows as they are when it runs, so it can be called again for the
 * same entries at any time.
 *
 * ### Many entries, few calls
 *
 * A pass can cover any number of entries: the grant is read once for all of them, and their
 * writes go to Health Connect in one [HealthConnect.writeBodyReadings] and their removals in one
 * [HealthConnect.deleteBodyReadings]. That is what keeps a file import of years of weigh-ins
 * inside the provider's limit on background calls.
 *
 * ### Each figure on its own
 *
 * Health Connect grants weight and body fat separately, and an entry carries either, both or
 * neither. For each figure whose write is granted, the figure is written when the entry holds
 * it and its record removed when it does not — so clearing a mistyped body fat in an edit takes
 * it out of Health Connect too, rather than leaving the old value there for good. A figure whose
 * write is not granted is left alone either way. The circumferences have no record type and are
 * never written.
 *
 * ### Removed with the entry
 *
 * An entry that is gone — deleted, or replaced under its id by a new one after "delete all
 * data" — has its records removed. That is why the job carries the entry's `created_at` as well
 * as its id: there is no row left to read it from, and the records are keyed by both (see
 * [HealthConnect.writeBodyReadings]). An undo puts the row back under the same id and date, and
 * the job that follows writes the records back.
 *
 * ### The version is `updated_at`, and only climbs
 *
 * Every save stamps it, so every edit carries a later version than the write before it and
 * replaces it. Unlike a session's rename, nothing changes a measurement without stamping it, so
 * there is no edit the clock would have to stand in for. The latest `updated_at` of a pass is
 * handed to [versions], which raises it above every version written before, and every figure of
 * the pass is written under what comes back: a clock set back between two saves would otherwise
 * stamp the second below the first, and Health Connect would ignore it. One version for the whole
 * pass rather than one per entry, because a version only has to beat its own record's last one,
 * and asking for each would be a write to storage per entry in a pass of hundreds.
 *
 * ### Read again under the version
 *
 * The version decides which of two passes over an entry Health Connect keeps, so it has to be
 * taken before the row it is written with is read, not after. Two passes can be over the same
 * entry at once: the job of an edit, and one of a file import, or the sharing of past weigh-ins.
 * Were the row read first, a pass that read it before the edit could take its version after the
 * edit's job took one, and the old figure would win over the new one. So the rows are read once to
 * learn the latest `updated_at` the version must reach, the version is taken, and they are read
 * again: what is written is what that second read found. A pass that read before an edit then
 * writes the edit, or loses to the edit's own job, which takes its version later still.
 *
 * ### What is not written
 *
 * An entry imported from Health Connect ([BodyMeasurement.fromHealthConnect]). It is there
 * already, under the app that measured it.
 *
 * ### Refusals
 *
 * As [SyncToHealthConnectUseCase]: [HealthConnectError.Unavailable], and
 * [HealthConnectError.NotPermitted] naming [HealthConnectAccess.WRITE_WEIGHT] when neither figure
 * may be written, in the [Result]; anything the provider throws there too, except a
 * cancellation.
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
        // `runCatching` with a cancellation put back, for `SyncToHealthConnectUseCase`'s reasons.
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
     * Brings every one of [requests]' records in line with its row for each of [writable], the
     * figures whose write is granted — everything [invoke] does once it has checked the provider
     * and read the grant, in one write call and one removal call — and says what was done with
     * each, in their order.
     *
     * Its own entry point for [BackfillHealthConnectUseCase], for the reason
     * [SyncToHealthConnectUseCase.writeGranted] is one: one read of the grant per batch. It throws
     * what the provider throws.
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
        // What is written is what a read after the version was taken finds: see "Read again under
        // the version".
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
            // A row under the same id with another date is a different measurement: the one the
            // job was asked about is gone, and the records it left are what this pass removes.
            // The new one has had a job of its own asked for when it was saved.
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
     * One pass's writes, by measurement id, and removals, with what was done with each entry and
     * the latest `updated_at` among the entries it writes.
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

    /** The entry is gone, and so are the records written for it. */
    REMOVED,

    /** Came from Health Connect in the first place. Nothing to write back. */
    IMPORTED,
}

/** [metric]'s figure on this entry, in [HealthConnectBodyReading.value]'s units, or null. */
internal fun BodyMeasurement.valueOf(metric: HealthConnectBodyMetric): Long? =
    when (metric) {
        HealthConnectBodyMetric.WEIGHT -> weight
        HealthConnectBodyMetric.BODY_FAT -> bodyFat?.toLong()
    }
