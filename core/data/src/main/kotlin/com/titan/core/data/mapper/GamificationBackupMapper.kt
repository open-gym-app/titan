package com.titan.core.data.mapper

import com.titan.core.data.db.entity.AchievementEntity
import com.titan.core.data.db.entity.CollectedItemEntity
import com.titan.core.data.db.entity.QuestCompletionEntity
import com.titan.core.data.db.entity.UserProgressEntity
import com.titan.core.domain.backup.model.AchievementRow
import com.titan.core.domain.backup.model.CollectedItemRow
import com.titan.core.domain.backup.model.QuestCompletionRow
import com.titan.core.domain.backup.model.UserProgressRow

/**
 * The gamification tables to backup rows and back. `current_level` travels as stored. The restore [repaired]s values
 * that no build writes.
 */
fun UserProgressEntity.toRow(): UserProgressRow =
    UserProgressRow(
        id = id,
        totalXp = totalXp,
        currentLevel = currentLevel,
        currentStreak = currentStreak,
        longestStreak = longestStreak,
        lastCountedAt = lastCountedAt,
        weekSessions = weekSessions,
        weekGoalMet = weekGoalMet,
        protectionRemaining = protectionRemaining,
        protectionPeriod = protectionPeriod,
        protectionConsumedAt = protectionConsumedAt,
    )

fun UserProgressRow.toEntity(): UserProgressEntity =
    UserProgressEntity(
        id = id,
        totalXp = totalXp,
        currentLevel = currentLevel,
        currentStreak = currentStreak,
        longestStreak = longestStreak,
        lastCountedAt = lastCountedAt,
        weekSessions = weekSessions ?: 0,
        weekGoalMet = weekGoalMet,
        protectionRemaining = protectionRemaining,
        protectionPeriod = protectionPeriod,
        protectionConsumedAt = protectionConsumedAt,
    ).repaired()

fun AchievementEntity.toRow(): AchievementRow = AchievementRow(achievementId = achievementId, unlockedAt = unlockedAt)

fun AchievementRow.toEntity(): AchievementEntity =
    AchievementEntity(achievementId = achievementId, unlockedAt = unlockedAt)

fun QuestCompletionEntity.toRow(): QuestCompletionRow =
    QuestCompletionRow(questId = questId, periodStart = periodStart, completedAt = completedAt)

fun QuestCompletionRow.toEntity(): QuestCompletionEntity =
    QuestCompletionEntity(questId = questId, periodStart = periodStart, completedAt = completedAt)

fun CollectedItemEntity.toRow(): CollectedItemRow =
    CollectedItemRow(
        id = id,
        collectibleId = collectibleId,
        source = source,
        acquiredAt = acquiredAt,
        sessionId = sessionId,
    )

fun CollectedItemRow.toEntity(): CollectedItemEntity =
    CollectedItemEntity(
        id = id,
        collectibleId = collectibleId,
        source = source,
        acquiredAt = acquiredAt,
        sessionId = sessionId,
    )
