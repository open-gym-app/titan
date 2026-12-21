package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One Health Connect body record the import has already dealt with. Any other record of the same [metric] at the same
 * [measuredAt] is skipped too. Rows outside the import's window are dropped. Not exported, and cleared by a restore.
 */
@Entity(tableName = "health_connect_body_import")
data class HealthConnectBodyImportEntity(
    @PrimaryKey
    @ColumnInfo(name = "record_id")
    val recordId: String,
    @ColumnInfo(name = "measured_at")
    val measuredAt: Long,
    /** A `HealthConnectBodyMetric` name. */
    @ColumnInfo(name = "metric")
    val metric: String,
)
