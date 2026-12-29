package com.titan.core.domain.validation

/** What a performed set of an exercise has to record: the dimension its logging mode is built around. */
enum class SetDimension {

    /** How many times it was performed. */
    REPS,

    /** How long it was held or sustained, in seconds. */
    DURATION,
}
