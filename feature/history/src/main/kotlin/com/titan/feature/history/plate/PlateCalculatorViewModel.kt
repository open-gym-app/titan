package com.titan.feature.history.plate

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.ui.state.savedScreenState
import com.titan.feature.history.navigation.NO_SUGGESTED_TARGET
import com.titan.feature.history.navigation.PlateCalculatorDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/** The plate calculator's state: a target the screen owns, and the equipment the store does. */
@HiltViewModel
class PlateCalculatorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    /** The weight the caller wanted looked up, or null when the screen was opened cold. */
    private val suggestedTarget: Long? = savedStateHandle
        .toRoute<PlateCalculatorDestination>()
        .target
        .takeIf { it != NO_SUGGESTED_TARGET }

    /** What the screen owns. */
    private val screenState =
        savedStateHandle.savedScreenState(viewModelScope) { ScreenState(target = suggestedTarget) }

    val uiState: StateFlow<PlateCalculatorUiState> = combine(
        preferencesRepository.observe(),
        screenState,
    ) { preferences, screen ->
        PlateCalculatorUiState(
            target = screen.target ?: openingTarget(preferences),
            preferences = preferences,
            sheet = screen.sheet,
            message = screen.message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = PlateCalculatorUiState(
            target = screenState.value.target ?: openingTarget(UserPreferences()),
            sheet = screenState.value.sheet,
        ),
    )

    fun onEvent(event: PlateCalculatorEvent) {
        when (event) {
            is PlateCalculatorEvent.TargetStepped -> step(event.delta)

            is PlateCalculatorEvent.TargetEntered ->
                screenState.update { it.copy(target = event.milligrams.coerceAtLeast(0), sheet = null) }

            is PlateCalculatorEvent.BarWeightSelected -> save { setBarWeight(event.milligrams) }

            is PlateCalculatorEvent.PlatePairsSelected ->
                save { setPlatePairs(event.weight, event.pairs) }

            PlateCalculatorEvent.InventoryReset -> save { setPlateInventory(null) }

            is PlateCalculatorEvent.SheetRequested -> screenState.update { it.copy(sheet = event.sheet) }

            PlateCalculatorEvent.SheetDismissed ->
                screenState.update { it.copy(sheet = null, message = null) }

            PlateCalculatorEvent.MessageShown -> screenState.update { it.copy(message = null) }
        }
    }

    /** Move the target by [delta], never below nothing. */
    private fun step(delta: Long) {
        val opening = openingTarget(uiState.value.preferences)
        screenState.update { screen ->
            screen.copy(target = ((screen.target ?: opening) + delta).coerceAtLeast(0))
        }
    }

    /** Run a settings write, and say. */
    private fun save(write: suspend UserPreferencesRepository.() -> Unit) {
        viewModelScope.launch {
            try {
                preferencesRepository.write()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                screenState.update { it.copy(message = PlateCalculatorMessage.SAVE_FAILED) }
            }
        }
    }

    /** What the screen opens on when nobody suggested a weight: a plate a side. */
    private fun openingTarget(preferences: UserPreferences): Long {
        val heaviest = preferences.plates.available.firstOrNull()?.weight ?: 0L
        return preferences.barWeight + heaviest * PLATES_IN_A_PAIR
    }

    /**
     * What the screen shows and what the store does not know about. [message] is a one-shot the screen shows and
     * reports back, and is the one field that must not come back.
     */
    @Serializable
    private data class ScreenState(
        val target: Long? = null,
        val sheet: PlateCalculatorSheet? = null,
        @Transient
        val message: PlateCalculatorMessage? = null,
    )

    private companion object {
        /**
         * Long enough to survive a rotation without re-reading, short enough that a backgrounded screen is not holding
         * a store observer open.
         */
        val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds

        /** One on each end. */
        const val PLATES_IN_A_PAIR = 2
    }
}
