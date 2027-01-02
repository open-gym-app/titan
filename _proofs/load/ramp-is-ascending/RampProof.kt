// proof:target core/domain
package com.titan.core.domain.warmup

import com.titan.core.domain.load.BENCH_PRESS
import com.titan.core.domain.load.DUMBBELL_PRESS
import com.titan.core.domain.load.IMPERIAL
import com.titan.core.domain.load.METRIC
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.MechanicType
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.SessionMovement
import org.junit.Assert.assertTrue
import org.junit.Test

/** `load/ramp-is-ascending` for every working weight up to 300 kg, by the half kilo. */
class RampProof {

    @Test
    fun `the ramp climbs and stays under the working weight`() {
        val link = ExerciseMuscleGroupLink(muscleGroup = MuscleGroup(id = 1, name = "CHEST"), isPrimary = true)
        var ramps = 0
        for (preferences in listOf(METRIC, IMPERIAL)) {
            for (exercise in listOf(BENCH_PRESS, DUMBBELL_PRESS).map { it.copy(mechanicType = MechanicType.COMPOUND) }) {
                for (working in 500_000L..300_000_000L step 500_000) {
                    val movement = SessionMovement(exercise = exercise, muscleGroups = listOf(link), workingWeight = working)
                    val ramp = WarmupPlanner.plan(1, listOf(movement), emptyList(), preferences).rampUp.map { it.weight ?: 0 }
                    assertTrue("$working: $ramp", (listOf(0L) + ramp + working).zipWithNext().all { (lighter, heavier) -> lighter + 1_000 < heavier })
                    if (ramp.isNotEmpty()) ramps++
                }
            }
        }
        assertTrue(ramps > 1_000)
    }
}
