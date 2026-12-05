package com.titan.core.data.db.dao

import androidx.room.Insert
import androidx.room.Query
import com.titan.core.data.db.entity.BodyMeasurementEntity
import com.titan.core.data.db.entity.DeletedHealthConnectSessionEntity
import com.titan.core.data.db.entity.PersonalRecordEntity

/**
 * Whole-table reads, inserts and deletes over the two progression tables, and the Health Connect
 * imports' two memories of what they have dealt with. See [CatalogueBackupDao].
 *
 * `personal_record` is exported rather than recomputed, against docs/PERSISTENCE.md's note that
 * an export *may* omit it: re-running the PR engine over restored history would produce a
 * plausible record set rather than the user's, since the detection rules can move between the
 * build that wrote the file and the one that reads it. docs/export-schema.md has the argument.
 */
interface ProgressionBackupDao {

    @Query("SELECT * FROM personal_record ORDER BY id LIMIT :limit OFFSET :offset")
    suspend fun readPersonalRecords(
        limit: Int,
        offset: Int,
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

    // Not a backup table — see `HealthConnectBodyImportEntity` — but a restore still empties it.
    @Query("DELETE FROM health_connect_body_import")
    suspend fun deleteHealthConnectBodyImports()

    // The session import's memory, beside the body import's: unlike that one it is a backup
    // table — see `DeletedHealthConnectSessionEntity`.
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
