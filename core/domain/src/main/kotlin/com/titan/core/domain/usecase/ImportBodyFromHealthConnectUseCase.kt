package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectBodyRecord
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.repository.BodyMeasurementRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.validation.BodyMeasurementValidator
import kotlinx.coroutines.CancellationException
import kotlin.time.Duration.Companion.days

/**
 * Brings the weights and body-fat readings other apps wrote to Health Connect in the last
 * [ImportFromHealthConnectUseCase.WINDOW_DAYS] days into the body measurement history.
 */
class ImportBodyFromHealthConnectUseCase(
    private val healthConnect: HealthConnect,
    private val measurements: BodyMeasurementRepository,
    private val clock: Clock = Clock.SYSTEM,
) {

    suspend operator fun invoke(): Result<HealthConnectBodyImport> {
        // Cancellation is rethrown; any other failure is returned.
        return runCatching {
            val availability = healthConnect.availability()
            if (availability != HealthConnectAvailability.AVAILABLE) {
                Result.failure(HealthConnectError.Unavailable(availability))
            } else {
                import()
            }
        }.getOrElse { failure ->
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }

    private suspend fun import(): Result<HealthConnectBodyImport> {
        val granted = healthConnect.grantedAccess()
        val readable = HealthConnectBodyMetric.entries.filter { it.readAccess in granted }
        if (readable.isEmpty()) {
            return Result.failure(HealthConnectError.NotPermitted(HealthConnectAccess.READ_WEIGHT))
        }

        val now = clock.nowMillis()
        val from = now - ImportFromHealthConnectUseCase.WINDOW_DAYS.days.inWholeMilliseconds
        val records = readable.flatMap {
            healthConnect.readBodyReadings(
                it,
                measuredFrom = from,
                measuredUntil = now + 1,
            )
        }
        val local = measurements.getMeasuredBetween(measuredFrom = from, measuredUntil = now + 1)
        val dealtWithBefore = measurements.getImportedRecords(measuredFrom = from)
        val known = dealtWithBefore.mapTo(HashSet()) { it.id }

        val seen = HashSet<DuplicateKey>()
        local.forEach { entry ->
            HealthConnectBodyMetric.entries.forEach { metric ->
                if (entry.valueOf(metric) != null) seen += DuplicateKey(entry.createdAt, metric)
            }
        }
        dealtWithBefore.forEach { seen += DuplicateKey(it.measuredAt, it.metric) }

        val dealtWith = records
            .filter { !it.writtenByThisApp && it.isInBounds() && it.id !in known }
            .sortedBy { it.reading.measuredAt }
        val fresh = dealtWith.filter { seen.add(DuplicateKey(it.reading.measuredAt, it.reading.metric)) }

        val importedAt = local.filter { it.fromHealthConnect }.associateBy { it.createdAt }
        val (completing, adding) = fresh
            .groupBy { it.reading.measuredAt }
            .entries
            .partition { it.key in importedAt }

        val entries = adding.map { (measuredAt, readings) -> readings.toEntry(measuredAt, now) }
        measurements.saveHealthConnectImport(
            added = entries,
            completed = completing.map { (measuredAt, readings) ->
                importedAt.getValue(measuredAt).completedWith(readings, now)
            },
            records = dealtWith,
            forgetBefore = from,
        )
        return Result.success(
            HealthConnectBodyImport(
                imported = entries.size + completing.size,
                skipped = records.size - fresh.size,
            ),
        )
    }

    /** Whether the form would accept this figure, by [BodyMeasurementValidator]'s own bounds. */
    private fun HealthConnectBodyRecord.isInBounds(): Boolean =
        when (reading.metric) {
            HealthConnectBodyMetric.WEIGHT ->
                reading.value in BodyMeasurementValidator.WEIGHT_MIN_MG..BodyMeasurementValidator.WEIGHT_MAX_MG

            HealthConnectBodyMetric.BODY_FAT ->
                reading.value in
                    BodyMeasurementValidator.BODY_FAT_MIN.toLong()..BodyMeasurementValidator.BODY_FAT_MAX.toLong()
        }

    /** One instant's readings as one entry. */
    private fun List<HealthConnectBodyRecord>.toEntry(
        measuredAt: Long,
        now: Long,
    ): BodyMeasurement =
        BodyMeasurement(
            weight = valueOf(HealthConnectBodyMetric.WEIGHT),
            bodyFat = valueOf(HealthConnectBodyMetric.BODY_FAT)?.toInt(),
            createdAt = measuredAt,
            updatedAt = now,
            fromHealthConnect = true,
        )

    /** An entry an earlier import made, with the figures [readings] add to it. */
    private fun BodyMeasurement.completedWith(
        readings: List<HealthConnectBodyRecord>,
        now: Long,
    ): BodyMeasurement =
        copy(
            weight = weight ?: readings.valueOf(HealthConnectBodyMetric.WEIGHT),
            bodyFat = bodyFat ?: readings.valueOf(HealthConnectBodyMetric.BODY_FAT)?.toInt(),
            updatedAt = now,
        )

    /** The first of these records' [metric] figures, or null when none holds one. */
    private fun List<HealthConnectBodyRecord>.valueOf(metric: HealthConnectBodyMetric): Long? =
        firstOrNull { it.reading.metric == metric }?.reading?.value

    private data class DuplicateKey(
        val measuredAt: Long,
        val metric: HealthConnectBodyMetric,
    )
}

/**
 * What one run of [ImportBodyFromHealthConnectUseCase] did.
 *
 * @property imported entries added to the history — one per instant, which can hold a weight and a body fat both — plus
 *   earlier imported entries given a figure they lacked.
 * @property skipped records read and not added: Titan's own, already dealt with, duplicates, or out of bounds.
 */
data class HealthConnectBodyImport(
    val imported: Int,
    val skipped: Int,
)
