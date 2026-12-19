package com.titan.feature.progression.body

import com.titan.core.domain.model.BodyMeasurement
import com.titan.feature.progression.stats.StatsTimeframe

/** What the user can do to the body screen. */
sealed interface BodyMeasurementsEvent {

    /** A timeframe was tapped. */
    data class TimeframeSelected(val timeframe: StatsTimeframe) : BodyMeasurementsEvent

    /** The `+` in the top bar: open the form on a new entry. */
    data object LogRequested : BodyMeasurementsEvent

    /** A history row was tapped: open the form on that entry. */
    data class EditRequested(val measurement: BodyMeasurement) : BodyMeasurementsEvent

    /** The form was dismissed without saving. */
    data object FormDismissed : BodyMeasurementsEvent

    /** The form's save button, with the entry it assembled. */
    data class Saved(val measurement: BodyMeasurement) : BodyMeasurementsEvent

    /** A history row was swiped away. */
    data class Deleted(val id: Long) : BodyMeasurementsEvent

    /** The undo on the deletion's snackbar was pressed: put the entry back. */
    data object DeleteUndone : BodyMeasurementsEvent

    /** The deletion's snackbar went away without its undo being pressed. */
    data object DeleteDismissed : BodyMeasurementsEvent

    /** The screen came back to the foreground: ask again whether Health Connect is there. */
    data object HealthConnectRechecked : BodyMeasurementsEvent
}
