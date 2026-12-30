// proof:target core/domain
package com.titan.core.domain.gamification

import com.titan.core.domain.model.CollectibleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** `gamification/catalogue-is-complete` for every entry. */
class CatalogueProof {

    @Test
    fun `every rarity an egg hatches into has a species`() =
        HatchRates.WEIGHTS.keys.forEach { rarity -> assertTrue("$rarity", PetSpeciesCatalogue.ALL.any { it.rarity == rarity }) }

    @Test
    fun `every food has fuel`() {
        val food = Collectibles.ALL.filter { it.kind == CollectibleKind.FOOD }
        assertEquals(Collectibles.FOOD.toSet(), food.toSet())
        assertTrue(food.all { (it.fuel ?: 0) > 0 })
    }

    @Test
    fun `no two entries share a key`() =
        listOf(
            Collectibles.ALL.map { it.id },
            PetSpeciesCatalogue.ALL.map { it.id },
            Achievements.ALL.map { it.id },
            Quests.ALL.map { it.id },
            Unlocks.ALL.map { it.key },
        ).forEach { keys -> assertEquals(keys.size, keys.toSet().size) }
}
