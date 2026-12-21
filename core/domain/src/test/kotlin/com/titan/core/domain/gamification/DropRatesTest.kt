package com.titan.core.domain.gamification

import com.titan.core.domain.model.Rarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The economy's one tuning table, held to the shape its documentation claims. */
class DropRatesTest {

    @Test
    fun `every band is priced`() {
        assertEquals(Rarity.entries.toSet(), DropRates.WEIGHTS.keys)
    }

    @Test
    fun `the bands are laid out commonest first`() {
        assertEquals(Rarity.entries, DropRates.WEIGHTS.keys.toList())
    }

    @Test
    fun `a band nobody can roll is not a band`() {
        DropRates.WEIGHTS.forEach { (rarity, weight) ->
            assertTrue("$rarity is priced at $weight and can never drop", weight > 0)
        }
    }

    @Test
    fun `a rarer band is rarer`() {
        DropRates.WEIGHTS.values.zipWithNext { commoner, rarer ->
            assertTrue("$rarer is priced at or above $commoner", rarer < commoner)
        }
    }

    @Test
    fun `the bands fit inside the roll`() {
        assertTrue(
            "the bands sum to ${DropRates.DROP_WEIGHT}, past a roll of ${DropRates.TOTAL_WEIGHT}",
            DropRates.DROP_WEIGHT <= DropRates.TOTAL_WEIGHT,
        )
    }

    @Test
    fun `the drop weight is the sum of the bands`() {
        assertEquals(DropRates.WEIGHTS.values.sum(), DropRates.DROP_WEIGHT)
    }

    @Test
    fun `dropping is the exception rather than the rule`() {
        assertTrue("every trigger drops something", DropRates.DROP_WEIGHT > 0)
        assertTrue(
            "${DropRates.DROP_WEIGHT} of ${DropRates.TOTAL_WEIGHT} triggers pay out",
            DropRates.DROP_WEIGHT * 2 < DropRates.TOTAL_WEIGHT,
        )
    }
}
