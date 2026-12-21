package com.titan.core.domain.backup

import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.UserProgressRow
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.StreakProtection

/** Reads a backup written before the streak counted weeks as one this build can restore. */
internal object WeeklyStreakUpgrade {

    /** The achievement ids of the session-based streak, which no build after it recognises. */
    val RETIRED_ACHIEVEMENT_IDS: Set<String> = setOf("seven_day_streak", "thirty_day_streak")

    /** [document] as this build reads it: unchanged unless it predates the weekly streak. */
    fun apply(document: ExportDocument): ExportDocument {
        if (document.userProgress.none { it.weekSessions == null }) return document
        return document.copy(
            userProgress = document.userProgress.map { it.upgraded() },
            achievement = document.achievement.filterNot { it.achievementId in RETIRED_ACHIEVEMENT_IDS },
        )
    }

    private fun UserProgressRow.upgraded(): UserProgressRow =
        if (weekSessions != null) {
            this
        } else {
            copy(
                currentStreak = 0,
                longestStreak = 0,
                weekSessions = 0,
                weekGoalMet = false,
                currentLevel = XpCalculator.levelForTotalXp(totalXp.coerceIn(0, XpCalculator.MAX_TOTAL_XP)),
                protectionRemaining = protectionRemaining.coerceAtMost(StreakProtection.MONTHLY_ALLOWANCE),
            )
        }
}
