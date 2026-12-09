package com.titan.core.domain.model

/**
 * What kind of workout a session was, in the vocabulary Health Connect files sessions under.
 *
 * A Titan session has no such field of its own: it is a list of exercises, and what it *was*
 * follows from them — see [of]. The value is needed at two edges only. On the way out it is the
 * `exerciseType` of the `ExerciseSessionRecord` a finished session is written as; on the way in
 * it is what an imported session is stored with, because a session that came from another app
 * has no exercises to work it out from, and the import's duplicate check compares it.
 *
 * Deliberately coarser than Health Connect's own list of some eighty types. Every constant here is
 * one somebody might plausibly have logged in another app *and* want to see in their history;
 * the rest arrive as [OTHER], which keeps the session and its times and loses only a label the
 * history screen would not have drawn differently anyway.
 *
 * Persisted by name in `workout_session.health_connect_activity` and in
 * `exercise.workout_activity`, so a constant is never renamed — `PersistedEnumTest` pins them.
 */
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

        /**
         * What a session logged in Titan was, from the exercises it completed a set of.
         *
         * A discipline says which tradition a movement comes from, not which machine it was done
         * on: [Discipline.CARDIO] covers a treadmill run, a rower and a stair climber alike. So a
         * session of cardio is told apart by each exercise's own [ExerciseActivity.activity] — the
         * `exercise.workout_activity` the seed gives a cardio exercise Health Connect has a type
         * for — and the rest by discipline:
         *
         * - Every exercise [Discipline.STRETCHING]: [STRETCHING].
         * - Every exercise [Discipline.CARDIO] but the warm-up, and all of one activity: that
         *   activity — a session of treadmill runs is [RUNNING], one on the rower [ROWING]. The
         *   warm-up is the [Discipline.STRETCHING] and [Discipline.PLYOMETRICS] movements, which
         *   are left out of this reading as `WarmupPlanner` leaves them out of its own: accepting
         *   the warm-up and cool-down Titan suggests for a run appends them to the session, and a
         *   run with a stretch at the end is still a run.
         * - Every exercise [Discipline.CARDIO] but the warm-up otherwise: [OTHER]. A run then a
         *   ride is no one of the two, and an exercise with no activity — a prowler sprint, rope
         *   jumping, which Health Connect has no type for — counts as one more activity, so a
         *   session of only those is [OTHER] too. Guessing would write a wrong label into another
         *   app.
         * - Every exercise [Discipline.POWERLIFTING] or [Discipline.OLYMPIC_WEIGHTLIFTING] but the
         *   warm-up: [WEIGHTLIFTING]. Titan suggests a warm-up for a squat session as it does for
         *   a run, so a session of squats and deadlifts with the stretches it was offered is
         *   still one of the two.
         * - Anything else, a mix included: [STRENGTH_TRAINING]. A session that is mostly
         *   lifting with a stretch or a run at the end is a lifting session, and an exercise with
         *   no discipline — a custom one — is one the user made in a weightlifting log. A session
         *   of only warm-up movements with no stretch to make it [STRETCHING] is here too.
         *
         * An empty collection is [STRENGTH_TRAINING] too. A finished session always has a set,
         * so it can only come from a session somebody else's code closed out without one.
         */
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
 * What one exercise done in a session says about what the session was: the two columns of its
 * `exercise` row that [WorkoutActivity.of] reads.
 *
 * @property discipline the exercise's [Exercise.discipline], null for one that has none.
 * @property activity the exercise's [Exercise.workoutActivity], null for one that has none.
 */
data class ExerciseActivity(
    val discipline: Discipline?,
    val activity: WorkoutActivity?,
)
