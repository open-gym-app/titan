// proof:target core/domain
package com.titan.core.domain.plate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** `plates/loading-is-the-best-that-fits` against every choice of plates. */
class LoadingProof {

    @Test
    fun `no choice within the target is heavier, or as heavy with fewer plates`() {
        val random = Random(1)
        repeat(4_000) {
            val unit = listOf(250_000L, 1_250_000L, 1_133_981L).random(random)
            val stock = List(random.nextInt(1, 5)) { PlateStock(unit * random.nextLong(1, 41), random.nextInt(0, 4)) }
            val inventory = PlateInventory.of(stock)
            val choices = choices(inventory.available)
            val target = BAR +
                if (random.nextBoolean()) 2 * choices.random(random).first + random.nextLong(-1_500, 1_500) else random.nextLong(-5_000_000, 400_000_000)

            val solution = PlateCalculator.solve(target, BAR, inventory)
            if (target < BAR - PlateSolution.WEIGHT_TOLERANCE) return@repeat assertTrue(solution is PlateSolution.BelowBar)

            val loaded = solution as PlateSolution.Loaded
            val best = choices
                .filter { it.first <= capacity(target) }
                .maxWith(compareBy<Pair<Long, Int>> { it.first }.thenByDescending { it.second })
            assertStocked(loaded, inventory)
            assertEquals(best, loaded.perSideWeight to loaded.perSide.sumOf { it.count })
        }
    }

    @Test
    fun `a rack too fine for the table still stays within the stock and the target`() {
        val random = Random(2)
        repeat(4_000) {
            val inventory = PlateInventory.of(List(random.nextInt(1, 13)) { PlateStock(random.nextLong(100_000, 100_000_001), random.nextInt(0, 21)) })
            val target = BAR + random.nextLong(0, 1_000_000_000)

            val loaded = PlateCalculator.solve(target, BAR, inventory) as PlateSolution.Loaded

            assertStocked(loaded, inventory)
            assertTrue(loaded.perSideWeight <= capacity(target))
        }
    }

    private fun assertStocked(loaded: PlateSolution.Loaded, inventory: PlateInventory) {
        val pairs = inventory.stock.associate { it.weight to it.pairs }
        assertTrue("$loaded", loaded.perSide.all { it.count <= pairs.getValue(it.weight) })
    }

    private fun capacity(target: Long): Long = ((target - BAR) / 2).coerceAtLeast(0) + PlateSolution.WEIGHT_TOLERANCE / 2

    private fun choices(plates: List<PlateStock>): List<Pair<Long, Int>> =
        plates.fold(listOf(0L to 0)) { choices, plate ->
            choices.flatMap { (weight, count) -> (0..plate.pairs).map { weight + it * plate.weight to count + it } }
        }

    private companion object {
        const val BAR = 20_000_000L
    }
}
