package com.titan.core.domain.plate

import com.titan.core.domain.model.MILLIGRAMS_PER_KILOGRAM
import com.titan.core.domain.model.MILLIGRAMS_PER_POUND
import kotlin.math.roundToLong

/** [value] kilograms, in milligrams. */
fun kg(value: Double): Long = (value * MILLIGRAMS_PER_KILOGRAM).roundToLong()

/** [value] pounds, in milligrams. */
fun lb(value: Double): Long = (value * MILLIGRAMS_PER_POUND).roundToLong()

/** A rack of [weight]-milligram plates and nothing else. */
fun rackOf(vararg plates: Pair<Long, Int>): PlateInventory =
    PlateInventory.of(plates.map { (weight, pairs) -> PlateStock(weight = weight, pairs = pairs) })

/** What [PlateSolution.Loaded.perSide] holds, as `weight to count` pairs, for a readable assert. */
fun PlateSolution.perSide(): List<Pair<Long, Int>> =
    (this as PlateSolution.Loaded).perSide.map { it.weight to it.count }
