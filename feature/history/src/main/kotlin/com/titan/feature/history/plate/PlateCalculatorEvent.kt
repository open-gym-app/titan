package com.titan.feature.history.plate

/** Everything the plate calculator can report. Every weight here is milligrams, already converted. */
sealed interface PlateCalculatorEvent {

    /** A stepper was pressed. [delta] is signed, in milligrams. */
    data class TargetStepped(val delta: Long) : PlateCalculatorEvent

    /** A weight was typed. */
    data class TargetEntered(val milligrams: Long) : PlateCalculatorEvent

    /** The bar was changed, from a preset or a stepper. */
    data class BarWeightSelected(val milligrams: Long) : PlateCalculatorEvent

    /** How many pairs of one size the user has. */
    data class PlatePairsSelected(
        val weight: Long,
        val pairs: Int,
    ) : PlateCalculatorEvent

    /** "Use the standard set": forget the stored rack. */
    data object InventoryReset : PlateCalculatorEvent

    /** An editor was asked for. */
    data class SheetRequested(val sheet: PlateCalculatorSheet) : PlateCalculatorEvent

    /** The open editor was dismissed. */
    data object SheetDismissed : PlateCalculatorEvent

    /** The snackbar has been shown; drop [PlateCalculatorUiState.message]. */
    data object MessageShown : PlateCalculatorEvent
}
