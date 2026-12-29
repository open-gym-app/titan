package com.titan.core.domain.gamification

import com.titan.core.domain.model.Collectible
import com.titan.core.domain.model.CollectibleKind
import com.titan.core.domain.model.DropSource
import com.titan.core.domain.model.Rarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The catalogue as data: what it contains, and that every band the table prices is stocked. */
class CollectiblesTest {

    @Test
    fun `the trophy pool ships eight collectibles, and the catalogue adds eight foods`() {
        assertEquals(8, Collectibles.TROPHY_POOL.size)
        assertEquals(8, Collectibles.FOOD.size)
        assertEquals(Collectibles.TROPHY_POOL + Collectibles.FOOD, Collectibles.ALL)
    }

    @Test
    fun `no two collectibles share an id`() {
        assertEquals(Collectibles.ALL.size, Collectibles.ALL.map(Collectible::id).toSet().size)
    }

    @Test
    fun `every catalogue entry is reachable by its own id`() {
        for (collectible in Collectibles.ALL) {
            assertEquals(collectible, Collectibles.byId(collectible.id))
        }
    }

    @Test
    fun `an id this build does not know reads back as nothing rather than throwing`() {
        assertNull(Collectibles.byId("a_collectible_from_the_future"))
    }

    @Test
    fun `the ids are the ones the collected_item table holds`() {
        assertEquals(
            setOf(
                "chalk_block",
                "spare_collar",
                "worn_wristband",
                "lifting_strap",
                "steel_shaker",
                "pet_egg",
                "golden_dumbbell",
                "iron_crown",
                "steak",
                "rice",
                "shake",
                "eggs",
                "oats",
                "honey",
                "banana",
                "berries",
            ),
            Collectibles.ALL.map(Collectible::id).toSet(),
        )
    }

    @Test
    fun `an id is spelled the way every other stored key in this app is`() {
        val key = Regex("[a-z][a-z0-9]*(_[a-z0-9]+)*")
        Collectibles.ALL.forEach { collectible ->
            assertTrue("${collectible.id} is not a lower snake case key", key.matches(collectible.id))
        }
    }

    @Test
    fun `the source keys are the ones collected_item source holds`() {
        assertEquals(
            setOf("session_finished"),
            DropSource.entries.map(DropSource::key).toSet(),
        )
    }

    @Test
    fun `every trigger the engine knows about actually drops something`() {
        assertEquals(DropSource.entries.toSet(), Collectibles.ALL.map(Collectible::source).toSet())
    }

    @Test
    fun `the trophy pool is listed commonest band first`() {
        val rarities = Collectibles.TROPHY_POOL.map { it.rarity.ordinal }
        assertEquals(rarities.sorted(), rarities)
    }

    @Test
    fun `every band the table prices is stocked for every trigger`() {
        DropSource.entries.forEach { source ->
            val stocked = Collectibles.TROPHY_POOL.filter { it.source == source }.map(Collectible::rarity).toSet()
            assertEquals("$source does not stock every priced band", DropRates.WEIGHTS.keys, stocked)
        }
    }

    @Test
    fun `a rarer band is never stocked wider than a commoner one`() {
        DropSource.entries.forEach { source ->
            val bySize = Collectibles.TROPHY_POOL
                .filter { it.source == source }
                .groupingBy(Collectible::rarity)
                .eachCount()

            Rarity.entries.zipWithNext { commoner, rarer ->
                assertTrue(
                    "$source stocks $rarer wider than $commoner",
                    bySize[rarer].orZero() <= bySize[commoner].orZero(),
                )
            }
        }
    }

    @Test
    fun `the egg is the one egg, the trophies are trophies, and food is food`() {
        assertEquals(listOf(Collectibles.PET_EGG), Collectibles.ALL.filter { it.kind == CollectibleKind.EGG })
        assertTrue(Collectibles.TROPHY_POOL.minus(Collectibles.PET_EGG).all { it.kind == CollectibleKind.TROPHY })
        assertEquals(Collectibles.FOOD, Collectibles.ALL.filter { it.kind == CollectibleKind.FOOD })
    }

    @Test
    fun `no food is in the trophy pool, so food moves no trophy or egg odds`() {
        assertTrue(Collectibles.TROPHY_POOL.none { it.kind == CollectibleKind.FOOD })
    }

    @Test
    fun `each food restores the fuel the canvas gives it, most filling first`() {
        assertEquals(
            listOf(
                "steak" to 40,
                "rice" to 30,
                "shake" to 25,
                "eggs" to 20,
                "oats" to 15,
                "honey" to 12,
                "banana" to 10,
                "berries" to 8,
            ),
            Collectibles.FOOD.map { it.id to it.fuel },
        )
    }

    @Test
    fun `fuel belongs to food and to nothing else`() {
        assertThrows(IllegalArgumentException::class.java) {
            Collectible("odd", Rarity.COMMON, DropSource.SESSION_FINISHED, kind = CollectibleKind.TROPHY, fuel = 5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Collectible("odd", Rarity.COMMON, DropSource.SESSION_FINISHED, kind = CollectibleKind.FOOD)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Collectible("odd", Rarity.COMMON, DropSource.SESSION_FINISHED, kind = CollectibleKind.FOOD, fuel = 0)
        }
    }

    @Test
    fun `the egg's and each trophy's per-session odds are what they were before food`() {
        fun odds(collectible: Collectible): Double {
            val band = Collectibles.TROPHY_POOL.filter { it.rarity == collectible.rarity }
            return DropRates.WEIGHTS.getValue(collectible.rarity).toDouble() / DropRates.TOTAL_WEIGHT / band.size
        }

        assertEquals(0.03, odds(Collectibles.PET_EGG), 1e-12)
        assertEquals(0.17, Collectibles.TROPHY_POOL.minus(Collectibles.PET_EGG).sumOf(::odds), 1e-12)
        assertEquals(0.1 / 3, odds(Collectibles.CHALK_BLOCK), 1e-12)
        assertEquals(0.002, odds(Collectibles.IRON_CROWN), 1e-12)
    }

    @Test
    fun `a collectible without an id is not a collectible`() {
        assertThrows(IllegalArgumentException::class.java) {
            Collectible(id = " ", rarity = Rarity.COMMON, source = DropSource.SESSION_FINISHED)
        }
    }

    /** How wide a band is stocked, counting an unstocked one as the zero it is. */
    private fun Int?.orZero(): Int = this ?: 0
}
