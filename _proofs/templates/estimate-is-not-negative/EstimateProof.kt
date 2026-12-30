// proof:target core/domain
package com.titan.core.domain.template

import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.PlannedExercise
import com.titan.core.domain.model.PlannedSet
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** `templates/estimate-is-not-negative` over random plans, some with figures no set could have. */
class EstimateProof {

    private class Planned(
        override val exerciseId: Long,
        override val sets: List<PlannedSet>,
        override val supersetGroup: Int?,
    ) : PlannedExercise

    @Test
    fun `no exercise takes a negative time`() {
        val random = Random(1)
        repeat(50_000) {
            val catalogue = (1L..4L).associateWith { id ->
                Exercise(id = id, name = "x", type = ExerciseType.entries.random(random), defaultRest = listOf(null, -5L, 0L, 90L, Long.MAX_VALUE).random(random))
            }
            val plan = List(random.nextInt(6)) {
                Planned(
                    exerciseId = random.nextLong(1, 6),
                    sets = List(random.nextInt(4)) {
                        PlannedSet(reps = listOf(null, -3, 8, Int.MAX_VALUE).random(random), duration = listOf(null, -9L, 60L, Long.MAX_VALUE).random(random))
                    },
                    supersetGroup = listOf(null, 0, 1).random(random),
                )
            }
            val rest = random.nextInt(-60, 600).seconds
            val times = TemplateDuration.breakdown(plan, rest, catalogue)
            assertTrue("$times", times.all { it.work >= Duration.ZERO && it.rest >= Duration.ZERO })
            assertTrue(TemplateDuration.estimate(plan, rest, catalogue) >= Duration.ZERO)
        }
    }
}
