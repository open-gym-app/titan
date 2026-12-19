package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** A session imported from Health Connect that the user deleted, kept. Exported with a backup, and never dropped. */
@Entity(tableName = "deleted_health_connect_session")
data class DeletedHealthConnectSessionEntity(
    @PrimaryKey
    @ColumnInfo(name = "health_connect_id")
    val healthConnectId: String,
    @ColumnInfo(name = "started_at")
    val startedAt: Long,
)
