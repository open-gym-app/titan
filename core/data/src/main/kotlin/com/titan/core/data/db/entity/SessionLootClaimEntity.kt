package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/** Marks that one session's drop table has been rolled. */
@Entity(
    tableName = "session_loot_claim",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SessionLootClaimEntity(
    @PrimaryKey
    @ColumnInfo(name = "session_id")
    val sessionId: Long,
)
