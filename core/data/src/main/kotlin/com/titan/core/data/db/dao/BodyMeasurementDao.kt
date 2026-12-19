package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.titan.core.data.db.entity.BodyMeasurementEntity
import com.titan.core.data.db.entity.HealthConnectBodyImportEntity
import com.titan.core.data.db.projection.MeasurementsToShareRow
import kotlinx.coroutines.flow.Flow

@Dao
interface BodyMeasurementDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(measurement: BodyMeasurementEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(measurements: List<BodyMeasurementEntity>)

    @Update
    suspend fun updateAll(measurements: List<BodyMeasurementEntity>)

    @Query("SELECT * FROM health_connect_body_import WHERE measured_at >= :measuredFrom")
    suspend fun getImportedRecords(measuredFrom: Long): List<HealthConnectBodyImportEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImportedRecords(records: List<HealthConnectBodyImportEntity>)

    @Query("DELETE FROM health_connect_body_import WHERE measured_at < :measuredBefore")
    suspend fun forgetImportedRecordsBefore(measuredBefore: Long)

    /**
     * Writes one Health Connect import in one transaction: new entries, earlier entries it gave a figure, and the
     * records it dealt with.
     */
    @Transaction
    suspend fun saveHealthConnectImport(
        added: List<BodyMeasurementEntity>,
        completed: List<BodyMeasurementEntity>,
        records: List<HealthConnectBodyImportEntity>,
        forgetBefore: Long,
    ) {
        insertAll(added)
        updateAll(completed)
        insertImportedRecords(records)
        forgetImportedRecordsBefore(forgetBefore)
    }

    @Query("SELECT * FROM body_measurement WHERE id = :id")
    suspend fun get(id: Long): BodyMeasurementEntity?

    @Query(
        "SELECT * FROM body_measurement WHERE created_at >= :measuredFrom AND created_at < :measuredUntil " +
            "ORDER BY created_at, id",
    )
    suspend fun getMeasuredBetween(
        measuredFrom: Long,
        measuredUntil: Long,
    ): List<BodyMeasurementEntity>

    /**
     * How many entries from [measuredFrom] on hold a weight or a body fat and were not imported from Health Connect, in
     * all and per figure.
     */
    @Query(
        """
        SELECT CAST(TOTAL(weight IS NOT NULL) AS INTEGER) AS with_weight,
            CAST(TOTAL(body_fat IS NOT NULL) AS INTEGER) AS with_body_fat,
            COUNT(*) AS with_either
        FROM body_measurement
        WHERE created_at >= :measuredFrom AND from_health_connect = 0
            AND (weight IS NOT NULL OR body_fat IS NOT NULL)
        """,
    )
    suspend fun countToShare(measuredFrom: Long): MeasurementsToShareRow

    /** The next [limit] of the entries [countToShare] counts, after `(beforeMeasuredAt, beforeId)`, newest first. */
    @Query(
        """
        SELECT * FROM body_measurement
        WHERE created_at >= :measuredFrom AND created_at <= :beforeMeasuredAt
            AND (created_at < :beforeMeasuredAt OR id < :beforeId)
            AND from_health_connect = 0
            AND ((:withWeight AND weight IS NOT NULL) OR (:withBodyFat AND body_fat IS NOT NULL))
        ORDER BY created_at DESC, id DESC
        LIMIT :limit
        """,
    )
    suspend fun getToShare(
        measuredFrom: Long,
        withWeight: Boolean,
        withBodyFat: Boolean,
        beforeMeasuredAt: Long,
        beforeId: Long,
        limit: Int,
    ): List<BodyMeasurementEntity>

    @Update
    suspend fun update(measurement: BodyMeasurementEntity)

    @Query("DELETE FROM body_measurement WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM body_measurement ORDER BY created_at DESC, id DESC")
    fun getAll(): Flow<List<BodyMeasurementEntity>>

    @Query("SELECT * FROM body_measurement ORDER BY created_at DESC, id DESC LIMIT 1")
    fun getLatest(): Flow<BodyMeasurementEntity?>
}
