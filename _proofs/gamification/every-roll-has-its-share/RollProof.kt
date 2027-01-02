// proof:target core/domain
package com.titan.core.domain.gamification

import com.titan.core.domain.model.Rarity
import com.titan.core.domain.random.RandomSource
import org.junit.Assert.assertEquals
import org.junit.Test

/** `gamification/every-roll-has-its-share` for every roll. */
class RollProof {

    @Test
    fun `each rarity hatches for as many rolls as its weight`() {
        assertEquals(HatchRates.WEIGHTS, (0 until HatchRates.TOTAL_WEIGHT).groupingBy(HatchRates::rarityFor).eachCount())
    }

    @Test
    fun `each rarity drops for as many rolls as its weight`() {
        val catalogue = Rarity.entries.map { rarity -> Collectibles.TROPHY_POOL.first().copy(id = rarity.name, rarity = rarity) }
        val source = catalogue.first().source
        val drops = (0 until DropRates.TOTAL_WEIGHT).mapNotNull { roll ->
            val rolls = ArrayDeque(listOf(roll, 0))
            DropTableEvaluator(RandomSource { rolls.removeFirst() }, catalogue).roll(source)?.rarity
        }
        assertEquals(DropRates.WEIGHTS, drops.groupingBy { it }.eachCount())
    }
}
