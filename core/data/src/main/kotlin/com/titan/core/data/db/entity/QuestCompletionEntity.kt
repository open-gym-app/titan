package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index

/**
 * One quest completed in one period. Progress is derived, never stored.
 *
 * @property questId the stable key from [com.titan.core.domain.model.Quest.id].
 * @property periodStart the **epoch day** of the period's first day, in UTC, matching the `week_start` the weekly
 *   aggregates are keyed by.
 * @property completedAt when the quest was **earned** — the finishing session's own timestamp, in epoch milliseconds,
 *   not the moment the row was written.
 */
@Entity(
    tableName = "quest_completion",
    primaryKeys = ["quest_id", "period_start"],
    indices = [Index("period_start")],
)
data class QuestCompletionEntity(
    @ColumnInfo(name = "quest_id")
    val questId: String,
    @ColumnInfo(name = "period_start")
    val periodStart: Long,
    @ColumnInfo(name = "completed_at")
    val completedAt: Long,
)
