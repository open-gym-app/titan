package com.titan.core.domain.gamification

import com.titan.core.domain.model.Collectible
import com.titan.core.domain.model.DropSource
import com.titan.core.domain.model.Rarity
import com.titan.core.domain.random.RandomSource

/**
 * What a trigger drops, if anything.
 *
 * @property random where the two numbers come from.
 * @property catalogue what can drop.
 */
class DropTableEvaluator(
    private val random: RandomSource = RandomSource.SYSTEM,
    private val catalogue: List<Collectible> = Collectibles.TROPHY_POOL,
) {

    /**
     * Rolls [source]'s drop table once.
     *
     * @return the collectible that dropped, or null if nothing did.
     */
    fun roll(source: DropSource): Collectible? {
        val rarity = rollRarity() ?: return null
        val pool = catalogue.filter { it.source == source && it.rarity == rarity }
        if (pool.isEmpty()) return null

        return pool[random.nextInt(pool.size)]
    }

    /**
     * Draws a band from [DropRates.WEIGHTS], or null for the remainder that drops nothing.
     *
     * Proof: `gamification/every-roll-has-its-share`.
     */
    private fun rollRarity(): Rarity? {
        var remaining = random.nextInt(DropRates.TOTAL_WEIGHT)
        for ((rarity, weight) in DropRates.WEIGHTS) {
            if (remaining < weight) return rarity
            remaining -= weight
        }
        return null
    }
}
