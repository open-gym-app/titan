package com.titan.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.notification.ReminderScheduler
import com.titan.core.domain.repository.LocalDataRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.usecase.CatchUpRewardsUseCase
import com.titan.core.domain.usecase.SettlePetEvolutionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The preferences the whole app renders against, held for as long as the process runs. */
@HiltViewModel
class MainViewModel @Inject constructor(
    userPreferencesRepository: UserPreferencesRepository,
    localDataRepository: LocalDataRepository,
    reminderScheduler: ReminderScheduler,
    settlePetEvolution: SettlePetEvolutionUseCase,
    catchUpRewards: CatchUpRewardsUseCase,
) : ViewModel() {

    private val _hasDeletionFailed = MutableStateFlow(false)

    /** Whether finishing an interrupted "delete all data" failed, until [onDeletionFailureSeen]. */
    val hasDeletionFailed: StateFlow<Boolean> = _hasDeletionFailed.asStateFlow()

    /** A "delete all data" the last run did not get to finish, which everything else waits for. */
    private val deletion = viewModelScope.launch {
        runCatching { localDataRepository.finishInterruptedDelete() }.onFailure { _hasDeletionFailed.value = true }
    }

    init {
        viewModelScope.launch {
            deletion.join()
            launch { runCatching { reminderScheduler.sync() } }
            launch { runCatching { settlePetEvolution() } }
            launch { runCatching { catchUpRewards() } }
        }
    }

    val uiState: StateFlow<MainUiState> = userPreferencesRepository.observe()
        .onStart { deletion.join() }
        .runningFold<UserPreferences, MainUiState>(MainUiState.Loading) { previous, preferences ->
            MainUiState.Ready(
                preferences = preferences,
                startsOnOnboarding = (previous as? MainUiState.Ready)?.startsOnOnboarding
                    ?: !preferences.onboardingCompleted,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = MainUiState.Loading,
        )

    fun onDeletionFailureSeen() {
        _hasDeletionFailed.value = false
    }
}

/** Whether the stored preferences have been read yet. */
sealed interface MainUiState {

    data object Loading : MainUiState

    /**
     * @param preferences the stored settings, re-read on every change.
     * @param startsOnOnboarding whether this launch began before onboarding was completed.
     */
    data class Ready(
        val preferences: UserPreferences,
        val startsOnOnboarding: Boolean,
    ) : MainUiState
}
