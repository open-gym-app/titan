package com.titan.feature.progression.exercise.component

import com.titan.core.domain.model.ExerciseAttempt

/** What an exercise's attempts are compared by: the volume of a lift, or the distance or the time of a timed exercise. */
internal enum class AttemptMeasure {
    VOLUME,
    DISTANCE,
    TIME,
    ;

    companion object {
        /** Volume, unless no attempt lifted anything and at least one was timed. */
        fun of(attempts: List<ExerciseAttempt>): AttemptMeasure =
            when {
                attempts.any { it.volume > 0 } -> VOLUME
                attempts.any { it.distance > 0 } -> DISTANCE
                attempts.any { it.timedSeconds > 0 } -> TIME
                else -> VOLUME
            }
    }
}
