package com.titan.feature.progression.quests

import com.titan.core.domain.fake.unused
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.StreakState
import com.titan.core.domain.model.UnlockedAchievement
import com.titan.core.domain.model.UserProgress
import com.titan.core.domain.repository.CollectedItemRepository
import com.titan.core.domain.repository.GamificationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

/** The gamification progress, over flows a test writes to. */
class FakeGamificationReads : GamificationRepository by unused() {

    val progress = MutableStateFlow(UserProgress())
    val unlocked = MutableStateFlow(emptyList<UnlockedAchievement>())
    val streak = MutableStateFlow(StreakState())

    override fun observeProgress(): Flow<UserProgress> = progress

    override fun observeUnlockedAchievements(): Flow<List<UnlockedAchievement>> = unlocked

    override fun observeStreak(): Flow<StreakState> = streak
}

/** The drop inventory, over a list a test writes to. */
class FakeCollectedItemReads : CollectedItemRepository by unused() {

    val recent = MutableStateFlow(emptyList<CollectedItem>())

    var requestedLimit: Int? = null
        private set

    override fun observeRecent(limit: Int): Flow<List<CollectedItem>> {
        requestedLimit = limit
        return recent
    }

    override suspend fun find(id: Long): CollectedItem? = recent.value.firstOrNull { it.id == id }

    override fun observeUnhatchedEggs(): Flow<List<CollectedItem>> = flowOf(emptyList())
}

private fun readOnly(): Nothing = throw UnsupportedOperationException("the quest log reads; it does not write")
