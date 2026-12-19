package com.titan.feature.progression.achievements

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.gamification.Achievements
import com.titan.core.domain.repository.GamificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** The achievements shelf's state: the catalogue, marked against what the user holds. */
@HiltViewModel
class AchievementsViewModel @Inject constructor(gamificationRepository: GamificationRepository) : ViewModel() {

    val uiState: StateFlow<AchievementsUiState> =
        gamificationRepository.observeUnlockedAchievements()
            .map { unlocked ->
                val heldAt = unlocked.associate { it.achievementId to it.unlockedAt.toEpochMilli() }
                AchievementsUiState(
                    entries = Achievements.ALL.map { achievement ->
                        AchievementEntry(
                            achievement = achievement,
                            isUnlocked = achievement.id in heldAt,
                            unlockedAt = heldAt[achievement.id],
                        )
                    },
                    isLoading = false,
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = AchievementsUiState(),
            )

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
