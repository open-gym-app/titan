package com.titan.core.domain.model

/**
 * The training tradition a movement comes from. Stored in the
 * exercise.discipline column, nullable because a user-created exercise need not
 * belong to one.
 *
 * Distinct from [ExerciseType], which is a *logging mode* - how a set is
 * recorded. Five of these disciplines are all logged as
 * [ExerciseType.STRENGTH], so the two columns cannot be derived from each
 * other: without [Discipline] a plyometric box jump and a bench press are
 * indistinguishable rows.
 */
enum class Discipline {
    STRENGTH,
    POWERLIFTING,
    OLYMPIC_WEIGHTLIFTING,
    STRONGMAN,
    PLYOMETRICS,
    STRETCHING,
    CARDIO,
}

/**
 * Whether this is one of the two disciplines Titan's warm-up and cool-down are drawn from,
 * [Discipline.STRETCHING] and [Discipline.PLYOMETRICS]: mobility work rather than the training a
 * warm-up prepares for. `WarmupPlanner` and [WorkoutActivity.of] both leave these movements out of
 * what they take a session to be, because accepting a suggested warm-up appends them to it.
 */
val Discipline?.isMobility: Boolean
    get() = this == Discipline.STRETCHING || this == Discipline.PLYOMETRICS
