package com.titan.core.domain.plate

import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UserPreferences

/**
 * How a weight moves for one exercise on one user's equipment: the step it moves in, and the rounding that makes every
 * answer a weight the user can actually pick up.
 *
 * @property step what one increment adds, in milligrams.
 * @property bar the empty bar for a plate-loaded exercise, or null for anything else.
 */
class Rack(
    val step: Long,
    private val bar: Long?,
    private val plates: PlateInventory,
) {

    /**
     * [weight] plus the step, as the equipment can make it — or null when the rack cannot make anything heavier than
     * [weight].
     */
    fun increase(weight: Long): Long? = loadable(weight + step).takeIf { it > weight + PlateSolution.WEIGHT_TOLERANCE }

    /**
     * [numerator]/[denominator] of [weight], rounded to something the equipment can be: the calculator's own answer for
     * a bar, and the step below for anything else.
     *
     * Proof: `load/scaled-weight-is-lighter`.
     *
     * @param numerator at least 1, and at most [denominator]: this scales a weight down, and a caller wanting it to go
     *   up wants [increase].
     */
    fun scale(
        weight: Long,
        numerator: Long,
        denominator: Long,
    ): Long {
        require(numerator in 1..denominator) {
            "a scale factor is a fraction of the weight, was $numerator/$denominator"
        }
        val target = weight * numerator / denominator
        val floored =
            if (bar != null) {
                loadable(target)
            } else {
                ((target + PlateSolution.WEIGHT_TOLERANCE) / step * step).coerceAtLeast(step)
            }
        return floored.coerceAtMost(weight)
    }

    /** [target] as the bar can be loaded, or the empty bar for a target under it. */
    private fun loadable(target: Long): Long {
        bar ?: return target
        return when (val solution = PlateCalculator.solve(target = target, barWeight = bar, inventory = plates)) {
            is PlateSolution.BelowBar -> bar
            is PlateSolution.Loaded -> solution.achieved
        }
    }

    companion object {

        /** The rack [exercise] is loaded from, for a user with these [preferences]. */
        fun of(
            preferences: UserPreferences,
            exercise: Exercise,
        ): Rack {
            val plates = preferences.plates
            val rackStep = plates.loadStep ?: checkNotNull(
                PlateInventory.defaultFor(preferences.unitSystem).loadStep,
            )
            val custom = preferences.customIncrement?.takeIf { preferences.trainingGoal == TrainingGoal.CUSTOM }
            val plateLoaded = exercise.equipmentType?.isPlateLoaded == true
            return Rack(
                step = if (plateLoaded) (custom ?: rackStep).coerceAtLeast(rackStep) else custom ?: rackStep,
                bar = preferences.barWeight.takeIf { plateLoaded },
                plates = plates,
            )
        }
    }
}
