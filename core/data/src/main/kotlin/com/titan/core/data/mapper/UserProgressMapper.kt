package com.titan.core.data.mapper

import com.titan.core.data.db.entity.UserProgressEntity
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.StreakProtection
import com.titan.core.domain.model.UserProgress
import java.time.Instant
import java.time.YearMonth
import java.time.format.DateTimeParseException

/** [UserProgressEntity] to [UserProgress]. The stored level is kept. */
fun UserProgressEntity.toDomain(): UserProgress =
    repaired().let { row ->
        UserProgress(
            totalXp = row.totalXp,
            level = row.currentLevel,
            currentStreak = row.currentStreak,
            longestStreak = row.longestStreak,
            lastCountedAt = row.lastCountedAt?.let(Instant::ofEpochMilli),
            weekGoalMet = row.weekGoalMet,
        )
    }

/**
 * This row with every column pulled into range. A level inside the curve is kept even if it disagrees with the total; a
 * period that isn't a month becomes null.
 */
fun UserProgressEntity.repaired(): UserProgressEntity {
    val total = totalXp.coerceIn(0, XpCalculator.MAX_TOTAL_XP)
    return copy(
        totalXp = total,
        currentLevel = currentLevel.takeIf { it in XpCalculator.FIRST_LEVEL..XpCalculator.MAX_LEVEL }
            ?: XpCalculator.levelForTotalXp(total),
        currentStreak = currentStreak.coerceIn(0, MAX_COUNT),
        longestStreak = longestStreak.coerceIn(0, MAX_COUNT),
        weekSessions = weekSessions.coerceIn(0, MAX_COUNT),
        protectionRemaining = protectionRemaining.coerceIn(0, StreakProtection.MONTHLY_ALLOWANCE),
        protectionPeriod = protectionPeriod?.takeIf(::isMonth),
    )
}

private fun isMonth(text: String): Boolean =
    try {
        YearMonth.parse(text)
        true
    } catch (_: DateTimeParseException) {
        false
    }

/** Leaves room for the one increment a counted session makes. */
private const val MAX_COUNT = Int.MAX_VALUE - 1
