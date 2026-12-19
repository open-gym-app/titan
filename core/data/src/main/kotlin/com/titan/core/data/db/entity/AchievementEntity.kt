package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One achievement the user has unlocked. Keyed by the achievement id.
 *
 * @property achievementId the stable key from [com.titan.core.domain.model.Achievement.id].
 * @property unlockedAt when the milestone was **earned** — the finishing session's own timestamp, in epoch
 *   milliseconds, not the moment the row was written.
 */
@Entity(tableName = "achievement")
data class AchievementEntity(
    @PrimaryKey
    @ColumnInfo(name = "achievement_id")
    val achievementId: String,
    @ColumnInfo(name = "unlocked_at")
    val unlockedAt: Long,
)
