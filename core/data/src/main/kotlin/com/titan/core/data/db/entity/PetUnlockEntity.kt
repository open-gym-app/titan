package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One thing the user's training has unlocked for the titan, a place or a piece of gear, kept once
 * earned. Keyed by the unlockable's stable key, so writing it again is a no-op; a key this build
 * does not know survives a restore, for `achievement`'s reason.
 */
@Entity(tableName = "pet_unlock")
data class PetUnlockEntity(
    @PrimaryKey
    @ColumnInfo(name = "key")
    val key: String,
    /** Epoch millis, UTC: when it was first earned. */
    @ColumnInfo(name = "unlocked_at")
    val unlockedAt: Long,
    /** The drop event (`level:<n>`, `achievement:<id>`) that gave it, or null for one earned before drops. */
    @ColumnInfo(name = "origin")
    val origin: String? = null,
    /** Epoch millis, UTC: when the user first opened it in the inventory, or null while it is new. */
    @ColumnInfo(name = "seen_at")
    val seenAt: Long? = null,
)
