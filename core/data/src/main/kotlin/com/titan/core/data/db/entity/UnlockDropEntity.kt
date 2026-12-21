package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** One level-up or achievement rolled for a titan drop, keyed by its event (`level:<n>`, `achievement:<id>`). */
@Entity(tableName = "unlock_drop")
data class UnlockDropEntity(
    @PrimaryKey
    @ColumnInfo(name = "event")
    val event: String,
    /** The gear or habitat it dropped, or null for nothing. */
    @ColumnInfo(name = "item_key")
    val itemKey: String?,
    /** Epoch millis, UTC. */
    @ColumnInfo(name = "rolled_at")
    val rolledAt: Long,
    /** Whether the reveal has played. */
    @ColumnInfo(name = "seen")
    val seen: Boolean,
)
