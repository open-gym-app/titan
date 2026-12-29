package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/** Marks that one session's pet growth has been paid. Written before the growth, whether or not a pet is active. */
@Entity(
    tableName = "session_pet_claim",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SessionPetClaimEntity(
    @PrimaryKey
    @ColumnInfo(name = "session_id")
    val sessionId: Long,
)
