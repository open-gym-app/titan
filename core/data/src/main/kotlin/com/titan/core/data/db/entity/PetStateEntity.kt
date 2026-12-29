package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/**
 * The checkpoint a pet's simulation starts from: it had [fuel] at [updatedAt], with the meals from that moment on not
 * yet counted.
 */
@Entity(
    tableName = "pet_state",
    foreignKeys = [
        ForeignKey(
            entity = PetEntity::class,
            parentColumns = ["id"],
            childColumns = ["pet_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class PetStateEntity(
    @PrimaryKey
    @ColumnInfo(name = "pet_id")
    val petId: Long,
    @ColumnInfo(name = "fuel")
    val fuel: Int,
    /** Epoch millis, UTC. */
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
