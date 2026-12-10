package com.titan.core.domain.repository

import com.titan.core.domain.healthconnect.HealthConnectBodyRecord
import com.titan.core.domain.healthconnect.HealthConnectImportedBodyRecord
import com.titan.core.domain.model.BodyMeasurement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * In-memory [BodyMeasurementRepository] for domain tests: the history as a list, handed back
 * newest first as the contract says.
 *
 * [failing] makes every read throw, for the callers whose contract is to survive a store that
 * cannot be read.
 */
class FakeBodyMeasurementRepository(
    initial: List<BodyMeasurement> = emptyList(),
    private val failing: Boolean = false,
) : BodyMeasurementRepository {

    private val entries = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull(BodyMeasurement::id) ?: 0L) + 1

    /** Every non-empty batch of new entries [saveHealthConnectImport] was handed. */
    val insertBatches = mutableListOf<List<BodyMeasurement>>()

    /** The Health Connect records the imports dealt with, by id. */
    val importedRecords = mutableMapOf<String, HealthConnectImportedBodyRecord>()

    val all: List<BodyMeasurement> get() = entries.value

    override fun getAll(): Flow<List<BodyMeasurement>> =
        entries.map { rows ->
            check(!failing) { "the body measurement store cannot be read" }
            rows.sortedByDescending(BodyMeasurement::createdAt)
        }

    override fun getLatest(): Flow<BodyMeasurement?> = getAll().map(List<BodyMeasurement>::firstOrNull)

    override suspend fun get(id: Long): BodyMeasurement? = entries.value.firstOrNull { it.id == id }

    override suspend fun getMeasuredBetween(
        measuredFrom: Long,
        measuredUntil: Long,
    ): List<BodyMeasurement> =
        entries.value.filter { it.createdAt in measuredFrom until measuredUntil }
            .sortedBy(BodyMeasurement::createdAt)

    override suspend fun countToShare(measuredFrom: Long): MeasurementsToShare {
        val shareable = shareable(measuredFrom)
        return MeasurementsToShare(
            withWeight = shareable.count { it.weight != null },
            withBodyFat = shareable.count { it.bodyFat != null },
            withEither = shareable.size,
        )
    }

    override suspend fun getToShare(
        measuredFrom: Long,
        withWeight: Boolean,
        withBodyFat: Boolean,
        beforeMeasuredAt: Long,
        beforeId: Long,
        limit: Int,
    ): List<BodyMeasurement> =
        shareable(measuredFrom)
            .filter { (withWeight && it.weight != null) || (withBodyFat && it.bodyFat != null) }
            .filter { it.createdAt < beforeMeasuredAt || (it.createdAt == beforeMeasuredAt && it.id < beforeId) }
            .sortedWith(compareByDescending<BodyMeasurement> { it.createdAt }.thenByDescending { it.id })
            .take(limit)

    /** The entries with a figure Health Connect holds, not imported from it, measured from [measuredFrom]. */
    private fun shareable(measuredFrom: Long): List<BodyMeasurement> =
        entries.value.filter {
            !it.fromHealthConnect && (it.weight != null || it.bodyFat != null) && it.createdAt >= measuredFrom
        }

    override suspend fun insert(measurement: BodyMeasurement): Long {
        val id = nextId++
        entries.value += measurement.copy(id = id)
        return id
    }

    override suspend fun getImportedRecords(measuredFrom: Long): List<HealthConnectImportedBodyRecord> =
        importedRecords.values.filter { it.measuredAt >= measuredFrom }

    override suspend fun saveHealthConnectImport(
        added: List<BodyMeasurement>,
        completed: List<BodyMeasurement>,
        records: List<HealthConnectBodyRecord>,
        forgetBefore: Long,
    ) {
        if (added.isNotEmpty()) insertBatches += added
        added.forEach { insert(it) }
        completed.forEach { update(it) }
        records.forEach {
            importedRecords.putIfAbsent(
                it.id,
                HealthConnectImportedBodyRecord(it.id, it.reading.measuredAt, it.reading.metric),
            )
        }
        importedRecords.values.removeAll { it.measuredAt < forgetBefore }
    }

    override suspend fun update(measurement: BodyMeasurement) {
        entries.value = entries.value.map { if (it.id == measurement.id) measurement else it }
    }

    override suspend fun delete(id: Long) {
        entries.value = entries.value.filterNot { it.id == id }
    }
}
