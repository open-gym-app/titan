package com.titan.core.domain.model

/**
 * One earlier time an exercise was performed: its working sets, in the order they were done.
 *
 * @property sets completed working sets in set order, never empty.
 */
data class PastPerformance(val sets: List<WorkoutSet>) {
    init {
        require(sets.isNotEmpty()) { "a past performance must hold at least one working set" }
    }
}
