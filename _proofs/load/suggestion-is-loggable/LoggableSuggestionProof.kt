// proof:target core/domain
package com.titan.core.domain.load

import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.validation.SetValidator
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** `load/suggestion-is-loggable` for histories at and around the bounds, on every goal, level and kind of exercise. */
class LoggableSuggestionProof {

    @Test
    fun `every suggestion is a set the validator accepts`() {
        val random = Random(1)
        var suggested = 0
        for (exercise in listOf(BENCH_PRESS, DUMBBELL_PRESS, SEATED_ROW, PRESS_UP)) {
            for (base in listOf(METRIC, IMPERIAL)) {
                for (goal in TrainingGoal.entries) {
                    for (level in FitnessLevel.entries) {
                        val preferences = base.copy(trainingGoal = goal, fitnessLevel = level)
                        repeat(120) {
                            val history = List(2) { performance(*Array(random.nextInt(1, 4)) { random.weight() to random.reps() }) }
                            val suggestion = NextLoadEngine.suggest(history, preferences, exercise) ?: return@repeat
                            suggested++
                            val set = workingSet(setNumber = 1, weight = suggestion.weight, reps = suggestion.reps)
                            assertTrue("$suggestion", SetValidator.validate(set, exercise.type).isValid)
                        }
                    }
                }
            }
        }
        assertTrue("$suggested", suggested > 1_000)
    }

    private fun Random.weight(): Long? =
        when (nextInt(5)) {
            0 -> null
            1 -> SetValidator.WEIGHT_MIN_MG
            2 -> SetValidator.WEIGHT_MAX_MG - nextLong(3) * 1_250_000
            3 -> nextLong(1, 5_000_000)
            else -> nextLong(1, 300) * 1_250_000
        }

    private fun Random.reps(): Int = if (nextInt(3) == 0) SetValidator.REPS_MAX - nextInt(2) else nextInt(1, 30)
}
