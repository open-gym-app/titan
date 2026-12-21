package com.titan.core.domain.gamification

import com.titan.core.domain.model.PetStats

/**
 * The titan's power: one figure, derived from what training has built.
 *
 * Twice its level plus a tenth of its three stats together. Derived from training alone — not
 * from fuel, gear or what it has been doing — so a past week's power can be recomputed from
 * history (#292).
 */
object TitanPower {

    /** The power of a titan at [level] with [stats]. */
    fun of(
        level: Int,
        stats: PetStats,
    ): Int {
        val total = stats.strength.toLong() + stats.endurance + stats.mobility
        return (2L * level + total / STAT_DIVISOR).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    private const val STAT_DIVISOR = 10L
}
