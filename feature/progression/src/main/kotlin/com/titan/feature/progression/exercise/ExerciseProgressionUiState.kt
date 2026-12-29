package com.titan.feature.progression.exercise

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseAttempt
import com.titan.core.domain.model.ExerciseProgression
import com.titan.core.domain.model.TrainedExercise
import com.titan.feature.progression.stats.StatsTimeframe

/**
 * Everything the per-exercise drill-down draws, as one value.
 *
 * @param timeframe the window the series below are read over.
 * @param isLoading true until every read has answered once.
 * @param exercise the lift being read, or null for the chooser.
 * @param choices every exercise the user has logged, most recently trained first.
 * @param progression the readings, or null while [exercise] is.
 * @param isExerciseSelected whether a lift is being read, which [exercise] cannot answer while the reads are in flight:
 *   a screen loading one lift and a screen showing the chooser both carry a null [exercise].
 */
@Immutable
data class ExerciseProgressionUiState(
    val timeframe: StatsTimeframe = StatsTimeframe.DEFAULT,
    val isLoading: Boolean = true,
    val exercise: Exercise? = null,
    val choices: List<TrainedExercise> = emptyList(),
    val progression: ExerciseProgression? = null,
    val isExerciseSelected: Boolean = exercise != null,
) {

    /** Why there is not enough here to draw, or null when there is. */
    val emptiness: ExerciseEmptiness? = when {
        progression == null -> null
        progression.isEmpty && progression.totalSets == 0 -> ExerciseEmptiness.NEVER_TRAINED
        progression.isEmpty -> ExerciseEmptiness.QUIET_PERIOD
        !progression.hasTrend -> ExerciseEmptiness.SINGLE_SESSION
        else -> null
    }

    /** The attempts as the table reads them: newest first, and only the recent ones. */
    val recentAttempts: List<ExerciseAttempt> =
        progression?.attempts?.asReversed()?.take(MAX_RECENT_ATTEMPTS).orEmpty()
}

/** How many sessions the table draws. */
private const val MAX_RECENT_ATTEMPTS = 8

/** Why one lift's screen has nothing much to say. */
enum class ExerciseEmptiness {

    /** Never logged, in any window. */
    NEVER_TRAINED,

    /** Trained before, but not in this window. */
    QUIET_PERIOD,

    /** Exactly one session in the window. */
    SINGLE_SESSION,
}
