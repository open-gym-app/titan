package com.titan.feature.history.plate

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.plate.PlateCalculator
import com.titan.core.domain.plate.PlateSolution

/**
 * Everything the plate calculator draws.
 *
 * @param target the weight the user wants on the bar, in milligrams.
 * @param preferences the bar and the rack, from the store.
 * @param sheet which editor is open, if any.
 * @param message a one-shot outcome to show and forget.
 */
@Immutable
data class PlateCalculatorUiState(
    val target: Long = UserPreferences.DEFAULT_BAR_WEIGHT,
    val preferences: UserPreferences = UserPreferences(),
    val sheet: PlateCalculatorSheet? = null,
    val message: PlateCalculatorMessage? = null,
) {
    /** What goes on the bar, and how close that gets. */
    val solution: PlateSolution = PlateCalculator.solve(
        target = target,
        barWeight = preferences.barWeight,
        inventory = preferences.plates,
    )

    /** Every size the rack knows, heaviest first. */
    val denominations: List<Long> get() = preferences.plates.stock.map { it.weight }
}

/** The one editor this screen opens. */
enum class PlateCalculatorSheet {

    /** The bar and the rack. */
    EQUIPMENT,

    /** The target, typed. */
    TARGET,
}

/** Something that happened and needs saying once. */
enum class PlateCalculatorMessage {

    /** A write to the settings store threw. */
    SAVE_FAILED,
}
