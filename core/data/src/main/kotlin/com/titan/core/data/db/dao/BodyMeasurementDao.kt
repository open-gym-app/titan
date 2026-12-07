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

    // Not a range over an index: the import drops every row older than its window before it
    // reads again, so the table holds a month of records at most. See the entity.
    @Query("SELECT * FROM health_connect_body_import WHERE measured_at >= :measuredFrom")
    suspend fun getImportedRecords(measuredFrom: Long): List<HealthConnectBodyImportEntity>

    // IGNORE because a record already here was dealt with by an earlier import, and still is.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImportedRecords(records: List<HealthConnectBodyImportEntity>)

    @Query("DELETE FROM health_connect_body_import WHERE measured_at < :measuredBefore")
    suspend fun forgetImportedRecordsBefore(measuredBefore: Long)

    /**
     * What one Health Connect import writes, as one transaction: the new entries, the earlier
     * imported entries it gave a figure, and the records it dealt with. All of it or none — a
     * record kept without its entry would never be imported, and an entry kept without its
     * record would come back once the user deleted it.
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

    // A range over `index_body_measurement_created_at`, read in the index's own order.
    @Query(
        "SELECT * FROM body_measurement WHERE created_at >= :measuredFrom AND created_at < :measuredUntil " +
            "ORDER BY created_at, id",
    )
    suspend fun getMeasuredBetween(
        measuredFrom: Long,
        measuredUntil: Long,
    ): List<BodyMeasurementEntity>

    /**
     * How many entries measured from [measuredFrom] on hold a weight or a body fat and were not
     * imported from Health Connect — what sharing past data with it can send — in all and per
     * figure, since each figure's write is granted on its own. A range over
     * `index_body_measurement_created_at`. `TOTAL` rather than `SUM`, so an empty range counts zero
     * instead of NULL.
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

    /**
     * The next [limit] of the entries [countToShare] counts that hold a weight where [withWeight]
     * or a body fat where [withBodyFat], after `(beforeMeasuredAt, beforeId)`, newest first —
     * `WorkoutSessionDao.getToShare`'s paging, over the same kind of index.
     */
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

    // `id` breaks the tie on `created_at`, which two entries share as soon as a user logs a
    // weigh-in and a set of circumferences for the same moment: without it "the latest entry"
    // is whichever row the plan happens to reach first, so the form could pre-fill from the
    // one the user did not just write. `id` is the rowid, so `created_at DESC, id DESC` is
    // exactly the reverse of `index_body_measurement_created_at` and costs no sort.
    @Query("SELECT * FROM body_measurement ORDER BY created_at DESC, id DESC")
    fun getAll(): Flow<List<BodyMeasurementEntity>>

    @Query("SELECT * FROM body_measurement ORDER BY created_at DESC, id DESC LIMIT 1")
    fun getLatest(): Flow<BodyMeasurementEntity?>
}
