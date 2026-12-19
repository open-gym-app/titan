package com.titan.feature.progression.quests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.gamification.Achievements
import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.gamification.LevelTitles
import com.titan.core.domain.gamification.StreakCalculator
import com.titan.core.domain.model.UserProgress
import com.titan.core.domain.repository.CollectedItemRepository
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.QuestProgressUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.YearMonth
import javax.inject.Inject

/** The quest log's state: level and rank, the streak, the quest board, and the milestone count. */
@HiltViewModel
class QuestLogViewModel @Inject constructor(
    gamificationRepository: GamificationRepository,
    collectedItems: CollectedItemRepository,
    questProgress: QuestProgressUseCase,
    userPreferences: UserPreferencesRepository,
    private val clock: Clock,
) : ViewModel() {

    val uiState: StateFlow<QuestLogUiState> =
        combine(
            gamificationRepository.observeProgress().map { it ?: UserProgress() },
            gamificationRepository.observeUnlockedAchievements(),
            questProgress(),
            gamificationRepository.observeStreak().combine(
                userPreferences.observe().map { it.weeklyWorkoutGoal }.distinctUntilChanged(),
            ) { streak, goal -> streak to goal },
            collectedItems.observeRecent(RECENT_LOOT_LIMIT),
        ) { progress, unlocked, quests, (streak, weeklyGoal), loot ->
            val heldIds = unlocked.mapTo(mutableSetOf()) { it.achievementId }
            val now = Instant.ofEpochMilli(clock.nowMillis())
            QuestLogUiState(
                progress = progress,
                levelTitle = LevelTitles.forLevel(progress.level),
                quests = quests,
                isStreakLive = StreakCalculator.isLive(progress.lastCountedAt, progress.weekGoalMet, asOf = now),
                sessionsThisWeek = StreakCalculator.sessionsThisWeek(
                    streak.lastCountedAt,
                    streak.weekSessions,
                    asOf = now,
                ),
                isWeekGoalMet = StreakCalculator.isWeekGoalMet(streak.lastCountedAt, streak.weekGoalMet, asOf = now),
                weeklyGoal = weeklyGoal,
                achievementsUnlocked = Achievements.ALL.count { it.id in heldIds },
                achievementsTotal = Achievements.ALL.size,
                protection = streak.protection.replenishedFor(streakMonthOf(now)),
                recentLoot = loot.map { LootDrop(item = it, collectible = Collectibles.byId(it.collectibleId)) },
                isLoading = false,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = QuestLogUiState(),
        )

    /** [at] as a month in the zone the streak and its allowance are both judged in. */
    private fun streakMonthOf(at: Instant): YearMonth = YearMonth.from(at.atZone(StreakCalculator.STREAK_ZONE))

    private companion object {

        const val STOP_TIMEOUT_MILLIS = 5_000L

        /** How many drops the recent-loot section shows. */
        const val RECENT_LOOT_LIMIT = 3
    }
}
