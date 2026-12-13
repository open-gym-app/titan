package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/**
 * Where the simulation of a pet's life starts — one row per pet: it had [fuel] at [updatedAt],
 * the meals in `pet_feed` from that moment on not yet counted.
 *
 * Nothing about what the titan does is stored: `TitanSimulation` works it out from this row and
 * the meals since. A hatch writes the first row; a feed moves it forward, which changes nothing a
 * reader sees and keeps the meals a read replays few.
 *
 * Cascades with its pet.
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
    /** The moment [fuel] describes, epoch millis UTC. */
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
