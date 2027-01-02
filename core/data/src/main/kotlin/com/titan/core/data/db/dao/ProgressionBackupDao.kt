package com.titan.core.data.db.dao

import androidx.room.Insert
import androidx.room.Query
import com.titan.core.data.db.entity.BodyMeasurementEntity
import com.titan.core.data.db.entity.DeletedHealthConnectSessionEntity
import com.titan.core.data.db.entity.PersonalRecordEntity

/**
 * Whole-table reads, inserts and deletes over the progression tables and the Health Connect imports' memories, for
 * backup only.
 */
interface ProgressionBackupDao {

    @Query("SELECT * FROM personal_record WHERE id >= :from ORDER BY id LIMIT :limit")
    suspend fun readPersonalRecords(
        limit: Int,
        from: Long,
    ): List<PersonalRecordEntity>

    @Insert
    suspend fun insertPersonalRecords(rows: List<PersonalRecordEntity>)

    @Query("DELETE FROM personal_record")
    suspend fun deletePersonalRecords()

    @Query("SELECT * FROM body_measurement ORDER BY id LIMIT :limit OFFSET :offset")
    suspend fun readBodyMeasurements(
        limit: Int,
        offset: Int,
    ): List<BodyMeasurementEntity>

    @Insert
    suspend fun insertBodyMeasurements(rows: List<BodyMeasurementEntity>)

    @Query("DELETE FROM body_measurement")
    suspend fun deleteBodyMeasurements()

    @Query("DELETE FROM health_connect_body_import")
    suspend fun deleteHealthConnectBodyImports()

    @Query(
        "SELECT * FROM deleted_health_connect_session ORDER BY health_connect_id LIMIT :limit OFFSET :offset",
    )
    suspend fun readDeletedHealthConnectSessions(
        limit: Int,
        offset: Int,
    ): List<DeletedHealthConnectSessionEntity>

    @Insert
    suspend fun insertDeletedHealthConnectSessions(rows: List<DeletedHealthConnectSessionEntity>)

    @Query("DELETE FROM deleted_health_connect_session")
    suspend fun deleteDeletedHealthConnectSessions()
}
