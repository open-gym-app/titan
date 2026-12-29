package com.titan.feature.progression.quests

import androidx.compose.runtime.Immutable
import com.titan.core.domain.gamification.LevelTitle
import com.titan.core.domain.gamification.StreakCalculator
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.Collectible
import com.titan.core.domain.model.QuestPeriod
import com.titan.core.domain.model.QuestProgress
import com.titan.core.domain.model.StreakProtection
import com.titan.core.domain.model.UserProgress

/**
 * Everything the quest log draws.
 *
 * @property progress the level, XP and streak.
 * @property levelTitle the rank [progress]'s level carries, from the catalogue.
 * @property quests the board, in catalogue order, each with its progress and whether it is banked.
 * @property achievementsUnlocked how many milestones the user holds.
 * @property achievementsTotal how many there are — the `3 / 6` on the row that leads to them.
 * @property protection what is left of this month's streak allowance, already replenished for the month the screen is
 *   drawing in — the ViewModel applies [StreakProtection.replenishedFor], as `GamificationRepository.observeStreak`
 *   requires of every consumer that renders the count.
 * @property recentLoot the latest drops, newest first, each paired with the catalogue entry that describes it.
 * @property isStreakLive whether [UserProgress.currentStreak] is still standing, judged by the ViewModel against the
 *   clock.
 * @property sessionsThisWeek the workouts counted towards this week's goal so far.
 * @property isWeekGoalMet whether this week has already joined the streak.
 * @property weeklyGoal how many workouts this week needs to join the streak, as the user has it set.
 * @property isLoading the first emission has not landed.
 */
@Immutable
data class QuestLogUiState(
    val progress: UserProgress = UserProgress(),
    val levelTitle: LevelTitle? = null,
    val quests: List<QuestProgress> = emptyList(),
    val achievementsUnlocked: Int = 0,
    val achievementsTotal: Int = 0,
    val protection: StreakProtection = StreakProtection(),
    val recentLoot: List<LootDrop> = emptyList(),
    val isStreakLive: Boolean = true,
    val sessionsThisWeek: Int = 0,
    val isWeekGoalMet: Boolean = false,
    val weeklyGoal: Int = StreakCalculator.DEFAULT_WEEKLY_GOAL,
    val isLoading: Boolean = true,
) {

    /** The board, one entry per cadence that has quests in it, in [QuestPeriod] declaration order. */
    val boards: List<QuestPeriodBoard>
        get() = quests
            .groupBy { it.quest.period }
            .let { byPeriod ->
                QuestPeriod.entries.mapNotNull { period ->
                    byPeriod[period]?.takeIf { it.isNotEmpty() }?.let { QuestPeriodBoard(period, it) }
                }
            }

    /** Whether the quest section has nothing to draw. */
    val showsEmptyQuests: Boolean get() = !isLoading && quests.isEmpty()

    /** Whether the user is on their best-ever run. */
    val isOnBestStreak: Boolean
        get() = progress.currentStreak > 0 && progress.currentStreak >= progress.longestStreak

    /** Whether the recent-loot section is drawn at all. */
    val showsLoot: Boolean get() = !isLoading && recentLoot.isNotEmpty()
}

/**
 * One drop, with what the catalogue says about it.
 *
 * @property item the drop as stored.
 * @property collectible the catalogue entry behind [CollectedItem.collectibleId], or null for a drop this build cannot
 *   name.
 */
@Immutable
data class LootDrop(
    val item: CollectedItem,
    val collectible: Collectible?,
)

/**
 * One cadence's board: what is still open, what has been banked, and the score across both.
 *
 * @property period the cadence these belong to.
 * @property rows every quest of that cadence, in catalogue order, cleared and not.
 */
@Immutable
data class QuestPeriodBoard(
    val period: QuestPeriod,
    val rows: List<QuestProgress>,
) {

    /** The quests still to clear, in catalogue order. */
    val live: List<QuestProgress> get() = rows.filterNot(QuestProgress::isComplete)

    /** The quests already banked this period, in catalogue order. */
    val cleared: List<QuestProgress> get() = rows.filter(QuestProgress::isComplete)

    /** How many are banked. */
    val clearedCount: Int get() = rows.count(QuestProgress::isComplete)

    /** How many there are in total. */
    val total: Int get() = rows.size

    /** Whether every quest of this cadence is banked. */
    val isCleared: Boolean get() = clearedCount == total

    /** What is still reachable this period, in XP. */
    val remainingXp: Int get() = live.sumOf { it.quest.xpReward }

    /** The score as a proportion, for the header's bar. */
    val fraction: Float get() = if (total == 0) 0f else clearedCount.toFloat() / total
}
