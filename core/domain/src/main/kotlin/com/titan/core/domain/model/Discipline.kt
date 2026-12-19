package com.titan.core.domain.model

/** The training tradition a movement comes from. */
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
 * Whether this is one of the two disciplines Titan's warm-up and cool-down are drawn from, [Discipline.STRETCHING] and
 * [Discipline.PLYOMETRICS]: mobility work.
 */
val Discipline?.isMobility: Boolean
    get() = this == Discipline.STRETCHING || this == Discipline.PLYOMETRICS
