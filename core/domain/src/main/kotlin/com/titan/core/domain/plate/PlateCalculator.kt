package com.titan.core.domain.plate

/**
 * What to hang on each end of the bar to reach a target weight. Everything here is integer milligrams, and an imperial
 * weight is never a whole number of them.
 */
object PlateCalculator {

    /**
     * The loading for [target] on a [barWeight] bar, out of [inventory].
     *
     * Proof: `plates/loading-is-the-best-that-fits`.
     *
     * @param target the weight the user wants on the bar, in milligrams.
     * @throws IllegalArgumentException if [barWeight] is not positive.
     */
    fun solve(
        target: Long,
        barWeight: Long,
        inventory: PlateInventory,
    ): PlateSolution {
        require(barWeight > 0) { "the bar must weigh something, was $barWeight mg" }

        if (target < barWeight - PlateSolution.WEIGHT_TOLERANCE) {
            return PlateSolution.BelowBar(target = target, barWeight = barWeight)
        }

        val capacity = ((target - barWeight) / PlateStock.PLATES_PER_PAIR).coerceAtLeast(0) +
            PlateSolution.WEIGHT_TOLERANCE / PlateStock.PLATES_PER_PAIR
        val plates = inventory.available

        val perSide = if (plates.isEmpty()) emptyList() else load(capacity, plates)
        return PlateSolution.Loaded(target = target, barWeight = barWeight, perSide = perSide)
    }

    /**
     * The heaviest set of plates that fits in [capacity] on one end, using the fewest plates.
     *
     * @param plates sizes held in at least one pair, heaviest first.
     */
    private fun load(
        capacity: Long,
        plates: List<PlateStock>,
    ): List<PlateCount> {
        val step = plates.map { it.weight }.reduce(::greatestCommonDivisor)

        val onePerSide = plates.sumOf { it.weight * it.pairs }
        val span = minOf(capacity, onePerSide) / step
        if (span > MAX_CELLS) return greedy(capacity, plates)

        val cells = span.toInt()
        var reachable = IntArray(cells + 1) { UNREACHABLE }
        reachable[0] = 0
        val used = Array(plates.size) { IntArray(cells + 1) }

        plates.forEachIndexed { index, plate ->
            reachable = admit(
                reachable = reachable,
                counts = used[index],
                weight = (plate.weight / step).toInt(),
                pairs = plate.pairs,
            )
        }

        return readBack(plates, used, reachable.indexOfLast { it != UNREACHABLE }, step)
    }

    /**
     * One more size added to the table: [reachable] extended with up to [pairs] plates of [weight] steps each.
     *
     * @param counts the row of [load]'s `used` table for this size, filled in as a side effect.
     * @return the table for every size up to and including this one.
     */
    private fun admit(
        reachable: IntArray,
        counts: IntArray,
        weight: Int,
        pairs: Int,
    ): IntArray {
        val next = IntArray(reachable.size) { UNREACHABLE }

        for (cell in reachable.indices) {
            for (taken in 0..pairs) {
                val remainder = cell - taken * weight
                if (remainder < 0) break

                val without = reachable[remainder]
                val total = if (without == UNREACHABLE) UNREACHABLE else without + taken
                if (total != UNREACHABLE && (next[cell] == UNREACHABLE || total <= next[cell])) {
                    next[cell] = total
                    counts[cell] = taken
                }
            }
        }

        return next
    }

    /** The chosen plates, from the table [load] filled in. */
    private fun readBack(
        plates: List<PlateStock>,
        used: Array<IntArray>,
        best: Int,
        step: Long,
    ): List<PlateCount> {
        var cell = best
        val loading = mutableListOf<PlateCount>()

        for (index in plates.indices.reversed()) {
            val taken = used[index][cell]
            if (taken > 0) {
                loading += PlateCount(weight = plates[index].weight, count = taken)
                cell -= taken * (plates[index].weight / step).toInt()
            }
        }

        return loading.reversed()
    }

    /** The heaviest-first loading, taken one size at a time. */
    private fun greedy(
        capacity: Long,
        plates: List<PlateStock>,
    ): List<PlateCount> {
        var remaining = capacity
        val loading = mutableListOf<PlateCount>()

        for (plate in plates) {
            val count = minOf(plate.pairs.toLong(), remaining / plate.weight).toInt()
            if (count > 0) {
                loading += PlateCount(weight = plate.weight, count = count)
                remaining -= count * plate.weight
            }
        }

        return loading
    }

    /** Euclid, iteratively. */
    private tailrec fun greatestCommonDivisor(
        a: Long,
        b: Long,
    ): Long = if (b == 0L) a else greatestCommonDivisor(b, a % b)

    /** No combination of plates makes this weight. */
    private const val UNREACHABLE = -1

    /** How large the search table may get before [greedy] takes over. */
    private const val MAX_CELLS = 65_536L
}
