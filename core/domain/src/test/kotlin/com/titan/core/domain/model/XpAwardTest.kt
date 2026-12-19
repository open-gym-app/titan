package com.titan.core.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** [XpAward.leveledUp] on its own, over awards the use case cannot currently produce. */
class XpAwardTest {

    @Test
    fun `an award that gained no level did not level up`() {
        val award = XpAward(awarded = 5, totalXp = 95, previousLevel = 1, level = 1)

        assertFalse(award.leveledUp)
    }

    @Test
    fun `an award that clears two thresholds is still one level-up`() {
        val award = XpAward(awarded = 250, totalXp = 445, previousLevel = 2, level = 4)

        assertTrue(award.leveledUp)
    }
}
