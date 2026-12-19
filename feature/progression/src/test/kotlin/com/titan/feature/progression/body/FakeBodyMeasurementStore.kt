package com.titan.feature.progression.body

import com.titan.core.domain.healthconnect.HealthConnectBodyRecord
import com.titan.core.domain.healthconnect.HealthConnectImportedBodyRecord
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.repository.BodyMeasurementRepository
import com.titan.core.domain.repository.MeasurementsToShare
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** The measurement history, in memory. */
class FakeBodyMeasurementStore(initial: List<BodyMeasurement> = emptyList()) : BodyMeasurementRepository {

    private val entries = MutableStateFlow(initial)
    private var nextId: Long = (initial.maxOfOrNull { it.id } ?: 0L) + 1

    /** Every entry written through [insert] or [update], in call order. */
    val writes = mutableListOf<BodyMeasurement>()

    /** Every id passed to [delete], in call order. */
    val deletions = mutableListOf<Long>()

    /** Held across a write, for a test that needs the store to still be answering. */
    var gate: CompletableDeferred<Unit>? = null

    override fun getAll(): Flow<List<BodyMeasurement>> = entries.map { rows -> rows.sortedWith(NEWEST_FIRST) }

    override fun getLatest(): Flow<BodyMeasurement?> = getAll().map(List<BodyMeasurement>::firstOrNull)

    override suspend fun get(id: Long): BodyMeasurement? = entries.value.firstOrNull { it.id == id }

    override suspend fun getMeasuredBetween(
        measuredFrom: Long,
        measuredUntil: Long,
    ): List<BodyMeasurement> =
        entries.value.filter { it.createdAt in measuredFrom until measuredUntil }.sortedWith(NEWEST_FIRST.reversed())

    override suspend fun getImportedRecords(measuredFrom: Long): List<HealthConnectImportedBodyRecord> = emptyList()

    override suspend fun countToShare(measuredFrom: Long): MeasurementsToShare =
        error("the body screen never shares the past")

    override suspend fun getToShare(
        measuredFrom: Long,
        withWeight: Boolean,
        withBodyFat: Boolean,
        beforeMeasuredAt: Long,
        beforeId: Long,
        limit: Int,
    ): List<BodyMeasurement> = error("the body screen never shares the past")

    override suspend fun saveHealthConnectImport(
        added: List<BodyMeasurement>,
        completed: List<BodyMeasurement>,
        records: List<HealthConnectBodyRecord>,
        forgetBefore: Long,
    ) {
        added.forEach { insert(it) }
        completed.forEach { update(it) }
    }

    override suspend fun insert(measurement: BodyMeasurement): Long {
        gate?.await()
        writes += measurement
        val id = nextId++
        entries.update { it + measurement.copy(id = id) }
        return id
    }

    override suspend fun update(measurement: BodyMeasurement) {
        gate?.await()
        writes += measurement
        entries.update { rows -> rows.map { if (it.id == measurement.id) measurement else it } }
    }

    override suspend fun delete(id: Long) {
        deletions += id
        entries.update { rows -> rows.filterNot { it.id == id } }
    }

    private companion object {
        /** `ORDER BY created_at DESC, id DESC`, the DAO's own clause. */
        val NEWEST_FIRST: Comparator<BodyMeasurement> =
            compareByDescending(BodyMeasurement::createdAt).thenByDescending(BodyMeasurement::id)
    }
}
