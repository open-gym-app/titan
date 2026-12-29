package com.titan.core.domain.plate

import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.milligramsPerUnit
import kotlin.math.roundToLong

/**
 * What the user has to load a bar with: every plate size they can reach, heaviest first.
 *
 * @property stock the sizes, strictly heaviest first, each appearing once.
 */
data class PlateInventory(val stock: List<PlateStock>) {
    init {
        require(stock.size <= MAX_DENOMINATIONS) {
            "an inventory may hold at most $MAX_DENOMINATIONS sizes, had ${stock.size}"
        }
        require(stock.zipWithNext().all { (heavier, lighter) -> heavier.weight > lighter.weight }) {
            "an inventory must be ordered heaviest first with no size repeated, was " +
                stock.map { it.weight }
        }
    }

    /** The sizes the user actually has. */
    val available: List<PlateStock> get() = stock.filter { it.pairs > 0 }

    /** Everything on the rack at once. */
    val totalWeight: Long get() = stock.sumOf { it.totalWeight }

    /** The smallest change this rack can make to a loaded bar: twice its smallest [available] plate. */
    val loadStep: Long? get() = available.lastOrNull()?.let { it.weight * PlateStock.PLATES_PER_PAIR }

    /** This inventory with [weight]'s count set to [pairs], adding the size if it is new. */
    fun withPairs(
        weight: Long,
        pairs: Int,
    ): PlateInventory =
        if (stock.any { it.weight == weight }) {
            PlateInventory(stock.map { if (it.weight == weight) it.copy(pairs = pairs) else it })
        } else {
            of(stock + PlateStock(weight = weight, pairs = pairs))
        }

    companion object {

        /** The most plate sizes an inventory holds. */
        const val MAX_DENOMINATIONS: Int = 12

        /** An inventory from plates in any order, with duplicates merged by taking the larger count. */
        fun of(stock: List<PlateStock>): PlateInventory =
            PlateInventory(
                stock.groupBy { it.weight }
                    .map { (weight, duplicates) ->
                        PlateStock(weight = weight, pairs = duplicates.maxOf { it.pairs })
                    }
                    .sortedByDescending { it.weight },
            )

        /** The rack a user gets before they have said anything about their own. */
        fun defaultFor(unitSystem: UnitSystem): PlateInventory =
            when (unitSystem) {
                UnitSystem.METRIC -> METRIC
                UnitSystem.IMPERIAL -> IMPERIAL
            }

        /** 20 / 10 / 5 / 2.5 / 1.25 kg. */
        val METRIC: PlateInventory = rack(
            unitSystem = UnitSystem.METRIC,
            smallest = 1.25,
            plates = arrayOf(20.0 to 8, 10.0 to 10, 5.0 to 10, 2.5 to 10, 1.25 to 10),
        )

        /** 45 / 35 / 25 / 10 / 5 / 2.5 lb. */
        val IMPERIAL: PlateInventory = rack(
            unitSystem = UnitSystem.IMPERIAL,
            smallest = 2.5,
            plates = arrayOf(45.0 to 6, 35.0 to 2, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
        )

        /**
         * A default rack, written in the units it is stamped in.
         *
         * @param smallest the size every other one is a multiple of, in [unitSystem]'s unit.
         */
        private fun rack(
            unitSystem: UnitSystem,
            smallest: Double,
            plates: Array<Pair<Double, Int>>,
        ): PlateInventory {
            val unit = (smallest * unitSystem.milligramsPerUnit).roundToLong()
            return PlateInventory(
                plates.map { (weight, pairs) ->
                    PlateStock(weight = (weight / smallest).roundToLong() * unit, pairs = pairs)
                },
            )
        }
    }
}
