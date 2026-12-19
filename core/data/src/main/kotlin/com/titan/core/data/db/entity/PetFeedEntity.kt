package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** One food drop eaten. Keyed by the drop. */
@Entity(
    tableName = "pet_feed",
    foreignKeys = [
        ForeignKey(
            entity = CollectedItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["collected_item_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = PetEntity::class,
            parentColumns = ["id"],
            childColumns = ["pet_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("pet_id")],
)
data class PetFeedEntity(
    @PrimaryKey
    @ColumnInfo(name = "collected_item_id")
    val collectedItemId: Long,
    @ColumnInfo(name = "pet_id")
    val petId: Long?,
    /** Epoch millis, UTC. */
    @ColumnInfo(name = "fed_at")
    val fedAt: Long,
)

/** The newest drop of a food the user has looked at; a newer one reads as new. */
@Entity(tableName = "food_seen")
data class FoodSeenEntity(
    @PrimaryKey
    @ColumnInfo(name = "collectible_id")
    val collectibleId: String,
    @ColumnInfo(name = "seen_up_to")
    val seenUpTo: Long,
)
