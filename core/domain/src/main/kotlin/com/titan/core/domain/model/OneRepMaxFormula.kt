package com.titan.core.domain.model

/** Which formula estimates a true one-rep max from a set that was not one. */
enum class OneRepMaxFormula {

    /** `weight × (1 + reps / 30)`. */
    EPLEY,

    /** `weight × 36 / (37 − reps)`, falling back to [EPLEY] from 37 reps on. */
    BRZYCKI,
}
