package com.titan.core.domain.gamification

import com.titan.core.domain.model.Rarity

/** How often an egg hatches into each [Rarity]. */
object HatchRates {

    /** The denominator every weight below is out of — a hatch's first draw is `0 until` this. */
    const val TOTAL_WEIGHT = 100

    /** What each band is worth out of [TOTAL_WEIGHT], commonest first. */
    val WEIGHTS: Map<Rarity, Int> = mapOf(
        Rarity.COMMON to 50,
        Rarity.UNCOMMON to 28,
        Rarity.RARE to 15,
        Rarity.EPIC to 6,
        Rarity.LEGENDARY to 1,
    )

    /**
     * The band a first draw of [roll] lands in.
     *
     * Proof: `gamification/every-roll-has-its-share`.
     *
     * @param roll a value in `0 until` [TOTAL_WEIGHT].
     * @throws IllegalArgumentException outside that range: there is no "nothing" share for a stray roll to fall into.
     */
    fun rarityFor(roll: Int): Rarity {
        require(roll in 0 until TOTAL_WEIGHT) { "a hatch roll must be in 0 until $TOTAL_WEIGHT, was $roll" }
        var remaining = roll
        for ((rarity, weight) in WEIGHTS) {
            if (remaining < weight) return rarity
            remaining -= weight
        }
        error("the hatch weights sum to less than $TOTAL_WEIGHT")
    }
}
