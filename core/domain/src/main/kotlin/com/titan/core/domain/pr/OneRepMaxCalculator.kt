package com.titan.core.domain.pr

import com.titan.core.domain.model.OneRepMaxFormula

/** Estimates a one-rep max from a heavier-than-one-rep set, per [OneRepMaxFormula]. */
object OneRepMaxCalculator {

    /** Brzycki's denominator, `37 − reps`, reaches zero at 37 reps and goes negative past it. */
    private const val BRZYCKI_FALLBACK_REPS = 37

    private const val EPLEY_REP_DIVISOR = 30f
    private const val BRZYCKI_NUMERATOR = 36f
    private const val BRZYCKI_DENOMINATOR_BASE = 37f

    /**
     * The estimated one-rep max for a set of [reps] at [weight], in whatever unit [weight] is already in (milligrams,
     * for every real caller — see [com.titan.core.domain.model.PersonalRecord.estimated1Rm]).
     *
     * @throws IllegalArgumentException if [weight] is not positive or [reps] is not at least 1.
     */
    fun calculate(
        weight: Long,
        reps: Int,
        formula: OneRepMaxFormula,
    ): Float {
        require(weight > 0) { "weight must be positive, was $weight" }
        require(reps >= 1) { "reps must be at least 1, was $reps" }

        return when (formula) {
            OneRepMaxFormula.EPLEY -> epley(weight, reps)

            OneRepMaxFormula.BRZYCKI ->
                if (reps >= BRZYCKI_FALLBACK_REPS) epley(weight, reps) else brzycki(weight, reps)
        }
    }

    private fun epley(
        weight: Long,
        reps: Int,
    ): Float = weight * (1f + reps / EPLEY_REP_DIVISOR)

    private fun brzycki(
        weight: Long,
        reps: Int,
    ): Float = weight * (BRZYCKI_NUMERATOR / (BRZYCKI_DENOMINATOR_BASE - reps))
}
