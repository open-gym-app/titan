package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One level-up or achievement rolled for a titan drop: the claim that stops it being rolled
 * twice, what it dropped, and whether the drop's reveal has played.
 *
 * Keyed by the event (`level:<n>`, `achievement:<id>`), so a second claim of the same event is
 * refused. Neither key is validated against this build, for `achievement`'s reason.
 */
@Entity(tableName = "unlock_drop")
data class UnlockDropEntity(
    @PrimaryKey
    @ColumnInfo(name = "event")
    val event: String,
    /** The gear or habitat it dropped, or null for nothing. */
    @ColumnInfo(name = "item_key")
    val itemKey: String?,
    /** Epoch millis, UTC: when it was rolled. */
    @ColumnInfo(name = "rolled_at")
    val rolledAt: Long,
    /** Whether the reveal has played. A roll that dropped nothing has nothing to show, and is seen. */
    @ColumnInfo(name = "seen")
    val seen: Boolean,
)
