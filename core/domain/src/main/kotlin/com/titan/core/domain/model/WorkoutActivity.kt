package com.titan.core.domain.model

/** What kind of workout a session was, in the vocabulary Health Connect files sessions under. */
enum class WorkoutActivity {
    STRENGTH_TRAINING,
    WEIGHTLIFTING,
    CALISTHENICS,
    STRETCHING,
    YOGA,
    PILATES,
    HIGH_INTENSITY_INTERVAL_TRAINING,
    RUNNING,
    WALKING,
    HIKING,
    BIKING,
    SWIMMING,
    ROWING,
    ELLIPTICAL,
    STAIR_CLIMBING,
    SKATING,
    OTHER,
    ;

    companion object {

        /** What a session logged in Titan was, from the exercises it completed a set of. */
        fun of(exercises: Collection<ExerciseActivity>): WorkoutActivity {
            val work = exercises.filterNot { it.discipline.isMobility }
            return when {
                exercises.isEmpty() -> STRENGTH_TRAINING

                exercises.all { it.discipline == Discipline.STRETCHING } -> STRETCHING

                work.isNotEmpty() && work.all { it.discipline == Discipline.CARDIO } ->
                    work.mapTo(HashSet()) { it.activity }.singleOrNull() ?: OTHER

                work.isNotEmpty() &&
                    work.all {
                        it.discipline == Discipline.POWERLIFTING || it.discipline == Discipline.OLYMPIC_WEIGHTLIFTING
                    } -> WEIGHTLIFTING

                else -> STRENGTH_TRAINING
            }
        }
    }
}

/**
 * What one exercise done in a session says about what the session was: the two columns of its `exercise` row that
 * [WorkoutActivity.of] reads.
 *
 * @property discipline the exercise's [Exercise.discipline], null for one that has none.
 * @property activity the exercise's [Exercise.workoutActivity], null for one that has none.
 */
data class ExerciseActivity(
    val discipline: Discipline?,
    val activity: WorkoutActivity?,
)
