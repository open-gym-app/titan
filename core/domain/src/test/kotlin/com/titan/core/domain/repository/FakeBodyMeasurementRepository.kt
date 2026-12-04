package com.titan.core.domain.repository

import com.titan.core.domain.healthconnect.HealthConnectBodyRecord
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

    /** The Health Connect records the imports dealt with, by id, to when they were measured. */
    val importedRecords = mutableMapOf<String, Long>()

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

    override suspend fun insert(measurement: BodyMeasurement): Long {
        val id = nextId++
        entries.value += measurement.copy(id = id)
        return id
    }

    override suspend fun getImportedRecordIds(measuredFrom: Long): Set<String> =
        importedRecords.filterValues { it >= measuredFrom }.keys.toSet()

    override suspend fun saveHealthConnectImport(
        added: List<BodyMeasurement>,
        completed: List<BodyMeasurement>,
        records: List<HealthConnectBodyRecord>,
        forgetBefore: Long,
    ) {
        if (added.isNotEmpty()) insertBatches += added
        added.forEach { insert(it) }
        completed.forEach { update(it) }
        records.forEach { importedRecords.putIfAbsent(it.id, it.reading.measuredAt) }
        importedRecords.values.removeAll { it < forgetBefore }
    }

    override suspend fun update(measurement: BodyMeasurement) {
        entries.value = entries.value.map { if (it.id == measurement.id) measurement else it }
    }

    override suspend fun delete(id: Long) {
        entries.value = entries.value.filterNot { it.id == id }
    }
}
