package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One hatched pet. The unique index on [hatchedFromItemId] makes an egg hatch once. [speciesId] is not validated. At
 * most one row is active, kept by the transactions in `PetDao`.
 */
@Entity(
    tableName = "pet",
    foreignKeys = [
        ForeignKey(
            entity = CollectedItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["hatched_from_item_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(value = ["hatched_from_item_id"], unique = true)],
)
data class PetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "species_id")
    val speciesId: String,
    @ColumnInfo(name = "hatched_from_item_id")
    val hatchedFromItemId: Long,
    /** Epoch millis, UTC. */
    @ColumnInfo(name = "hatched_at")
    val hatchedAt: Long,
    @ColumnInfo(name = "xp")
    val xp: Long = 0,
    /** Base stats, before anything worn is counted. */
    @ColumnInfo(name = "strength")
    val strength: Int = 0,
    @ColumnInfo(name = "endurance")
    val endurance: Int = 0,
    @ColumnInfo(name = "mobility")
    val mobility: Int = 0,
    @ColumnInfo(name = "nickname")
    val nickname: String? = null,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean = false,
    /** Epoch millis, UTC: when the user let this pet go. The row stays. */
    @ColumnInfo(name = "released_at")
    val releasedAt: Long? = null,
    /** `PetBranch.key`: the way the pet grew at the adult stage; null before. */
    @ColumnInfo(name = "branch")
    val branch: String? = null,
    /** Whether it trained in three weeks out of four up to the titan stage. */
    @ColumnInfo(name = "steadfast", defaultValue = "0")
    val steadfast: Boolean = false,
    /** The key of the last form the user was shown it evolve into; null for none. */
    @ColumnInfo(name = "form_seen")
    val formSeen: String? = null,
)
