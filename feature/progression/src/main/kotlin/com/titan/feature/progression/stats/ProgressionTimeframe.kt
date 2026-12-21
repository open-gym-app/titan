package com.titan.feature.progression.stats

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** The timeframe the progression screens are all reading over, held in one place. */
@Singleton
class ProgressionTimeframe @Inject constructor() {

    private val state = MutableStateFlow(StatsTimeframe.DEFAULT)

    /** Whether this holds a selection. */
    private var isSelected = false

    /** What every progression screen is currently reading over. */
    val selected: StateFlow<StatsTimeframe> = state.asStateFlow()

    /** Change it, for every screen at once. */
    fun select(timeframe: StatsTimeframe) {
        isSelected = true
        state.value = timeframe
    }

    /**
     * Seed this from [savedState] if it holds a selection, and keep writing back to it.
     *
     * @param scope the caller's `viewModelScope`.
     */
    fun restoreThrough(
        savedState: SavedStateHandle,
        scope: CoroutineScope,
    ) {
        if (!isSelected) {
            savedState.get<String>(SAVED_STATE_KEY)
                ?.let { name -> StatsTimeframe.entries.firstOrNull { it.name == name } }
                ?.let(::select)
        }

        scope.launch { selected.collect { savedState[SAVED_STATE_KEY] = it.name } }
    }

    private companion object {

        /** Where the selection is written in each screen's handle. */
        const val SAVED_STATE_KEY = "com.titan.progressionTimeframe"
    }
}
