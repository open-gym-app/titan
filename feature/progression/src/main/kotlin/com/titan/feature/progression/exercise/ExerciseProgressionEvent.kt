package com.titan.feature.progression.exercise

import com.titan.feature.progression.stats.StatsTimeframe

/** What the user can do to the per-exercise drill-down. */
sealed interface ExerciseProgressionEvent {

    /** A timeframe was tapped. */
    data class TimeframeSelected(val timeframe: StatsTimeframe) : ExerciseProgressionEvent

    /** A lift was picked out of the chooser. */
    data class ExerciseSelected(val exerciseId: Long) : ExerciseProgressionEvent

    /** The switcher in the top bar: put the chooser back up. */
    data object ExerciseCleared : ExerciseProgressionEvent
}
