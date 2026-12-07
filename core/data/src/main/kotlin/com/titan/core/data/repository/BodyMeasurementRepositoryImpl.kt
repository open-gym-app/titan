package com.titan.core.data.repository

import com.titan.core.data.db.dao.BodyMeasurementDao
import com.titan.core.data.db.entity.HealthConnectBodyImportEntity
import com.titan.core.data.mapper.BodyMeasurementMapper
import com.titan.core.data.mapper.decodeEnum
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectBodyRecord
import com.titan.core.domain.healthconnect.HealthConnectImportedBodyRecord
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.repository.BodyMeasurementRepository
import com.titan.core.domain.repository.MeasurementsToShare
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * The body measurement history, over [BodyMeasurementDao].
 *
 * Ordering is the DAO's, not this class's — both queries are `ORDER BY created_at DESC, id DESC`
 * over the index that serves them, so there is no sort in Kotlin over rows SQLite has already
 * ordered.
 */
class BodyMeasurementRepositoryImpl @Inject constructor(
    private val bodyMeasurementDao: BodyMeasurementDao,
    private val bodyMeasurementMapper: BodyMeasurementMapper,
) : BodyMeasurementRepository {

    override fun getAll(): Flow<List<BodyMeasurement>> =
        bodyMeasurementDao.getAll().map { rows -> rows.map(bodyMeasurementMapper::toDomain) }

    override fun getLatest(): Flow<BodyMeasurement?> =
        bodyMeasurementDao.getLatest().map { row -> row?.let(bodyMeasurementMapper::toDomain) }

    override suspend fun get(id: Long): BodyMeasurement? =
        bodyMeasurementDao.get(id)?.let(bodyMeasurementMapper::toDomain)

    override suspend fun getMeasuredBetween(
        measuredFrom: Long,
        measuredUntil: Long,
    ): List<BodyMeasurement> =
        bodyMeasurementDao.getMeasuredBetween(measuredFrom, measuredUntil).map(bodyMeasurementMapper::toDomain)

    override suspend fun countToShare(measuredFrom: Long): MeasurementsToShare =
        bodyMeasurementDao.countToShare(measuredFrom).let {
            MeasurementsToShare(withWeight = it.withWeight, withBodyFat = it.withBodyFat, withEither = it.withEither)
        }

    override suspend fun getToShare(
        measuredFrom: Long,
        withWeight: Boolean,
        withBodyFat: Boolean,
        beforeMeasuredAt: Long,
        beforeId: Long,
        limit: Int,
    ): List<BodyMeasurement> =
        bodyMeasurementDao.getToShare(measuredFrom, withWeight, withBodyFat, beforeMeasuredAt, beforeId, limit)
            .map(bodyMeasurementMapper::toDomain)

    override suspend fun insert(measurement: BodyMeasurement): Long =
        bodyMeasurementDao.insert(bodyMeasurementMapper.toEntity(measurement))

    // A row naming a figure this build does not know is left out: it can only hold a reading of a
    // record type this build never imports.
    override suspend fun getImportedRecords(measuredFrom: Long): List<HealthConnectImportedBodyRecord> =
        bodyMeasurementDao.getImportedRecords(measuredFrom).mapNotNull { row ->
            decodeEnum<HealthConnectBodyMetric>(row.metric)?.let {
                HealthConnectImportedBodyRecord(id = row.recordId, measuredAt = row.measuredAt, metric = it)
            }
        }

    override suspend fun saveHealthConnectImport(
        added: List<BodyMeasurement>,
        completed: List<BodyMeasurement>,
        records: List<HealthConnectBodyRecord>,
        forgetBefore: Long,
    ) {
        bodyMeasurementDao.saveHealthConnectImport(
            added = added.map(bodyMeasurementMapper::toEntity),
            completed = completed.map(bodyMeasurementMapper::toEntity),
            records = records.map {
                HealthConnectBodyImportEntity(it.id, it.reading.measuredAt, it.reading.metric.name)
            },
            forgetBefore = forgetBefore,
        )
    }

    override suspend fun update(measurement: BodyMeasurement) {
        bodyMeasurementDao.update(bodyMeasurementMapper.toEntity(measurement))
    }

    override suspend fun delete(id: Long) {
        bodyMeasurementDao.delete(id)
    }
}
