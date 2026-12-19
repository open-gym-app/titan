package com.titan.core.domain.gamification

import com.titan.core.domain.model.Rarity

/** How often each [Rarity] drops. */
object DropRates {

    /** The denominator every weight below is out of — a roll is `0 until` this. */
    const val TOTAL_WEIGHT = 1000

    /** What each band is worth out of [TOTAL_WEIGHT], commonest first. */
    val WEIGHTS: Map<Rarity, Int> = mapOf(
        Rarity.COMMON to 100,
        Rarity.UNCOMMON to 60,
        Rarity.RARE to 30,
        Rarity.EPIC to 8,
        Rarity.LEGENDARY to 2,
    )

    /** The share of [TOTAL_WEIGHT] that drops something. */
    val DROP_WEIGHT: Int = WEIGHTS.values.sum()
}
