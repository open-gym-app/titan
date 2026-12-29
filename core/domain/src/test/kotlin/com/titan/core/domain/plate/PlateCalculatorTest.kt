package com.titan.core.domain.plate

import com.titan.core.domain.model.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The solver, against racks that exist and targets people actually call out. */
class PlateCalculatorTest {

    private val metric = PlateInventory.METRIC
    private val imperial = PlateInventory.IMPERIAL
    private val olympicBar = kg(20.0)

    /** The 45 lb plate as the rack holds it — see `PlateInventory.rack`. */
    private val fortyFivePound = imperial.stock.first().weight

    private fun solve(
        target: Long,
        bar: Long = olympicBar,
        rack: PlateInventory = metric,
    ) = PlateCalculator.solve(target = target, barWeight = bar, inventory = rack)

    @Test
    fun `a hundred kilos is two twenties a side`() {
        val solution = solve(kg(100.0)) as PlateSolution.Loaded

        assertEquals(listOf(kg(20.0) to 2), solution.perSide())
        assertEquals(kg(100.0), solution.achieved)
        assertTrue(solution.isExact)
        assertFalse(solution.isBarOnly)
    }

    @Test
    fun `a change plate is used when the target needs one`() {
        val solution = solve(kg(102.5)) as PlateSolution.Loaded

        assertEquals(listOf(kg(20.0) to 2, kg(1.25) to 1), solution.perSide())
        assertEquals(kg(102.5), solution.achieved)
        assertTrue(solution.isExact)
    }

    @Test
    fun `a loading is listed heaviest first, the way it goes on the bar`() {
        val solution = solve(kg(142.5)) as PlateSolution.Loaded

        assertEquals(
            solution.perSide().map { it.first }.sortedDescending(),
            solution.perSide().map { it.first },
        )
        assertEquals(kg(142.5), solution.achieved)
    }

    @Test
    fun `an unreachable target is loaded short and says by how much`() {
        val solution = solve(kg(101.0)) as PlateSolution.Loaded

        assertEquals(listOf(kg(20.0) to 2), solution.perSide())
        assertEquals(kg(100.0), solution.achieved)
        assertEquals(kg(1.0), solution.shortfall)
        assertFalse(solution.isExact)
    }

    @Test
    fun `a rack that runs out is loaded with what is left`() {
        val solution = solve(kg(100.0), rack = rackOf(kg(20.0) to 1)) as PlateSolution.Loaded

        assertEquals(listOf(kg(20.0) to 1), solution.perSide())
        assertEquals(kg(60.0), solution.achieved)
        assertEquals(kg(40.0), solution.shortfall)
    }

    @Test
    fun `a bar with no plates to load reports the whole target as short`() {
        val solution = solve(kg(100.0), rack = PlateInventory(emptyList())) as PlateSolution.Loaded

        assertTrue(solution.isBarOnly)
        assertEquals(olympicBar, solution.achieved)
        assertEquals(kg(80.0), solution.shortfall)
    }

    @Test
    fun `a target under the bar is refused rather than loaded`() {
        val solution = solve(kg(15.0))

        assertEquals(PlateSolution.BelowBar(target = kg(15.0), barWeight = olympicBar), solution)
    }

    @Test
    fun `the bar on its own is a loading, not a failure`() {
        val solution = solve(olympicBar) as PlateSolution.Loaded

        assertTrue(solution.isBarOnly)
        assertTrue(solution.isExact)
        assertEquals(0L, solution.shortfall)
    }

    @Test
    fun `a target just over the bar reports the gap rather than inventing a plate`() {
        val solution = solve(olympicBar + kg(1.0)) as PlateSolution.Loaded

        assertTrue(solution.isBarOnly)
        assertEquals(kg(1.0), solution.shortfall)
    }

    @Test
    fun `a bar of no weight is refused`() {
        assertThrows(IllegalArgumentException::class.java) { solve(kg(100.0), bar = 0) }
    }

    @Test
    fun `two twenty five is two forty-fives a side`() {
        val solution = solve(lb(225.0), bar = lb(45.0), rack = imperial) as PlateSolution.Loaded

        assertEquals(listOf(fortyFivePound to 2), solution.perSide())
        assertTrue(solution.isExact)
    }

    @Test
    fun `an imperial rack reaches the odd poundage with its small plates`() {
        val solution = solve(lb(185.0), bar = lb(45.0), rack = imperial) as PlateSolution.Loaded

        assertEquals(listOf(fortyFivePound to 1, imperial.stock[2].weight to 1), solution.perSide())
        assertTrue(solution.isExact)
    }

    @Test
    fun `an imperial target off the rack's grid reports the shortfall in pounds`() {
        val solution = solve(lb(227.0), bar = lb(45.0), rack = imperial) as PlateSolution.Loaded

        assertEquals(listOf(fortyFivePound to 2), solution.perSide())
        assertFalse(solution.isExact)
        assertEquals(
            lb(2.0).toDouble(),
            solution.shortfall.toDouble(),
            PlateSolution.WEIGHT_TOLERANCE.toDouble(),
        )
    }

    @Test
    fun `a target the biggest plate cannot start is still found`() {
        val solution = solve(
            target = kg(80.0),
            rack = rackOf(kg(25.0) to 1, kg(15.0) to 2),
        ) as PlateSolution.Loaded

        assertEquals(listOf(kg(15.0) to 2), solution.perSide())
        assertTrue(solution.isExact)
    }

    @Test
    fun `the fewest plates wins when two loadings weigh the same`() {
        val solution = solve(
            target = kg(110.0),
            rack = rackOf(kg(25.0) to 2, kg(20.0) to 2, kg(15.0) to 4),
        ) as PlateSolution.Loaded

        assertEquals(2, solution.perSide.sumOf { it.count })
        assertTrue(solution.isExact)
    }

    @Test
    fun `a target a fraction of a gram off the rack counts as reached`() {
        val solution = solve(kg(100.0) + 800L) as PlateSolution.Loaded

        assertEquals(kg(100.0), solution.achieved)
        assertTrue(solution.isExact)
        assertEquals(0L, solution.shortfall)
    }

    @Test
    fun `a target a gram past the rack does not`() {
        val solution = solve(kg(100.0) + 2_000L) as PlateSolution.Loaded

        assertEquals(2_000L, solution.shortfall)
        assertFalse(solution.isExact)
    }

    @Test
    fun `a rack whose sizes share nothing is still answered`() {
        val awkward = rackOf(100_001L to 20, 100_000L to 20)

        val solution = solve(kg(500.0), rack = awkward) as PlateSolution.Loaded

        assertEquals(listOf(100_001L to 20, 100_000L to 20), solution.perSide())
    }

    @Test
    fun `the default rack follows the unit system`() {
        assertEquals(metric, PlateInventory.defaultFor(UnitSystem.METRIC))
        assertEquals(imperial, PlateInventory.defaultFor(UnitSystem.IMPERIAL))
    }
}
