package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/**
 * The habitat drawn behind one pet: at most one per pet, chosen among the owned habitats, and
 * kept apart from what the pet wears. [habitat] is not validated, for `species_id`'s reason.
 * Cascades with its pet.
 */
@Entity(
    tableName = "pet_backdrop",
    foreignKeys = [
        ForeignKey(
            entity = PetEntity::class,
            parentColumns = ["id"],
            childColumns = ["pet_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class PetBackdropEntity(
    @PrimaryKey
    @ColumnInfo(name = "pet_id")
    val petId: Long,
    @ColumnInfo(name = "habitat")
    val habitat: String,
)
