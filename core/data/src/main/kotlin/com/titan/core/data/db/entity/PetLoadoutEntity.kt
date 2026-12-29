package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey

/** One piece of gear worn by one pet, one per slot. Neither key is validated. */
@Entity(
    tableName = "pet_loadout",
    primaryKeys = ["pet_id", "slot"],
    foreignKeys = [
        ForeignKey(
            entity = PetEntity::class,
            parentColumns = ["id"],
            childColumns = ["pet_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class PetLoadoutEntity(
    @ColumnInfo(name = "pet_id")
    val petId: Long,
    @ColumnInfo(name = "slot")
    val slot: String,
    @ColumnInfo(name = "gear")
    val gear: String,
)
