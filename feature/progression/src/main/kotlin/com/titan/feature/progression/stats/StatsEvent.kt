package com.titan.feature.progression.stats

/** What the user can do to the stats hub. */
sealed interface StatsEvent {

    /** A timeframe was tapped. */
    data class TimeframeSelected(val timeframe: StatsTimeframe) : StatsEvent
}
