package com.titan.core.domain.stats

import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** One kilogram in the canonical storage unit, matching [VolumeCalculatorTest]. */
private const val KG = 1_000_000L

/**
 * The real [MuscleGroup] data class, with ids standing in for `muscle_group` rows and names taken from the seeded
 * 17-value vocabulary.
 */
private val CHEST = MuscleGroup(id = 6, name = "CHEST")
private val TRICEPS = MuscleGroup(id = 17, name = "TRICEPS")
private val SHOULDERS = MuscleGroup(id = 15, name = "SHOULDERS")
private val QUADRICEPS = MuscleGroup(id = 14, name = "QUADRICEPS")
private val GLUTES = MuscleGroup(id = 8, name = "GLUTES")

private fun primary(group: MuscleGroup) = ExerciseMuscleGroupLink(group, isPrimary = true)

private fun secondary(group: MuscleGroup) = ExerciseMuscleGroupLink(group, isPrimary = false)

private fun set(
    sessionExerciseId: Long = 1,
    reps: Int? = 10,
    weight: Long? = 100 * KG,
    isCompleted: Boolean = true,
) = WorkoutSet(
    sessionExerciseId = sessionExerciseId,
    setNumber = 1,
    reps = reps,
    weight = weight,
    isCompleted = isCompleted,
    completedAt = if (isCompleted) 1L else 0L,
    createdAt = 0,
    updatedAt = 0,
)

private fun sessionExercise(
    id: Long,
    exerciseId: Long,
) = SessionExercise(id = id, sessionId = 1, exerciseId = exerciseId, position = 0, createdAt = 0, updatedAt = 0)

/** Volume is integer milligram-reps. */
class MuscleVolumeCalculatorTest {

    @Test
    fun `a primary link takes the whole set and a secondary link takes half`() {
        val links = mapOf(1L to listOf(primary(CHEST), secondary(TRICEPS)))

        val volume = MuscleVolumeCalculator.volumeByMuscle(listOf(set()), links)

        assertEquals(1_000 * KG, volume[CHEST])
        assertEquals(500 * KG, volume[TRICEPS])
    }

    @Test
    fun `an exercise with no secondary links attributes only to its primary`() {
        val links = mapOf(1L to listOf(primary(CHEST)))

        val volume = MuscleVolumeCalculator.volumeByMuscle(listOf(set()), links)

        assertEquals(mapOf(CHEST to 1_000 * KG), volume)
    }

    @Test
    fun `every secondary link takes half, so four of them attribute three times the set`() {
        val links = mapOf(
            1L to listOf(
                primary(QUADRICEPS),
                secondary(GLUTES),
                secondary(CHEST),
                secondary(SHOULDERS),
                secondary(TRICEPS),
            ),
        )

        val volume = MuscleVolumeCalculator.volumeByMuscle(listOf(set()), links)

        assertEquals(1_000 * KG, volume[QUADRICEPS])
        listOf(GLUTES, CHEST, SHOULDERS, TRICEPS).forEach {
            assertEquals("wrong share for ${it.name}", 500 * KG, volume[it])
        }
        assertEquals(3_000 * KG, volume.values.sum())
    }

    @Test
    fun `sets across several exercises accumulate per muscle group`() {
        val links = mapOf(
            1L to listOf(primary(CHEST), secondary(TRICEPS)),
            2L to listOf(primary(TRICEPS)),
        )
        val sets = listOf(
            set(sessionExerciseId = 1),
            set(sessionExerciseId = 1),
            set(sessionExerciseId = 2, weight = 30 * KG),
        )

        val volume = MuscleVolumeCalculator.volumeByMuscle(sets, links)

        assertEquals(2_000 * KG, volume[CHEST])
        assertEquals(1_300 * KG, volume[TRICEPS])
    }

    @Test
    fun `the same exercise performed twice in a session resolves through both rows`() {
        val links = mapOf(
            1L to listOf(primary(CHEST), secondary(TRICEPS)),
            2L to listOf(primary(CHEST), secondary(TRICEPS)),
        )
        val sets = listOf(set(sessionExerciseId = 1), set(sessionExerciseId = 2))

        val volume = MuscleVolumeCalculator.volumeByMuscle(sets, links)

        assertEquals(2_000 * KG, volume[CHEST])
        assertEquals(1_000 * KG, volume[TRICEPS])
    }

    @Test
    fun `incomplete sets do not contribute`() {
        val links = mapOf(1L to listOf(primary(CHEST)))
        val sets = listOf(set(), set(isCompleted = false))

        val volume = MuscleVolumeCalculator.volumeByMuscle(sets, links)

        assertEquals(1_000 * KG, volume[CHEST])
    }

    @Test
    fun `a set whose exercise has no muscle links is dropped rather than failing`() {
        val volume = MuscleVolumeCalculator.volumeByMuscle(listOf(set(sessionExerciseId = 9)), emptyMap())

        assertTrue(volume.isEmpty())
    }

    @Test
    fun `no sets means no muscle groups, even for a linked exercise`() {
        val links = mapOf(1L to listOf(primary(CHEST), secondary(TRICEPS)))

        assertTrue(MuscleVolumeCalculator.volumeByMuscle(emptyList(), links).isEmpty())
    }

    @Test
    fun `a set with no load still registers its muscle groups at zero`() {
        val links = mapOf(1L to listOf(primary(CHEST), secondary(TRICEPS)))

        val volume = MuscleVolumeCalculator.volumeByMuscle(listOf(set(weight = null)), links)

        assertEquals(mapOf(CHEST to 0L, TRICEPS to 0L), volume)
    }

    @Test
    fun `halving truncates towards zero, exactly as the SQL aggregate does`() {
        val links = mapOf(1L to listOf(primary(CHEST), secondary(TRICEPS)))

        val volume = MuscleVolumeCalculator.volumeByMuscle(listOf(set(reps = 3, weight = 1L)), links)

        assertEquals(3L, volume[CHEST])
        assertEquals(1L, volume[TRICEPS])
    }

    @Test
    fun `each set is halved before summing, not after`() {
        val links = mapOf(1L to listOf(secondary(TRICEPS)))
        val sets = listOf(set(reps = 3, weight = 1L), set(reps = 3, weight = 1L))

        assertEquals(2L, MuscleVolumeCalculator.volumeByMuscle(sets, links)[TRICEPS])
    }

    @Test
    fun `groups come out highest volume first, ties broken by name`() {
        val links = mapOf(
            1L to listOf(primary(QUADRICEPS), secondary(GLUTES), secondary(CHEST)),
        )

        val volume = MuscleVolumeCalculator.volumeByMuscle(listOf(set()), links)

        assertEquals(listOf(QUADRICEPS, CHEST, GLUTES), volume.keys.toList())
    }

    @Test
    fun `a muscle group is credited once even if a link list repeats it`() {
        val links = mapOf(1L to listOf(primary(CHEST), secondary(CHEST)))

        val volume = MuscleVolumeCalculator.volumeByMuscle(listOf(set()), links)

        assertEquals(mapOf(CHEST to 1_000 * KG), volume)
    }

    @Test
    fun `a repeated link that disagrees on the flag keeps the primary, whichever came first`() {
        val primaryFirst = mapOf(1L to listOf(primary(CHEST), secondary(CHEST)))
        val secondaryFirst = mapOf(1L to listOf(secondary(CHEST), primary(CHEST)))

        assertEquals(
            MuscleVolumeCalculator.volumeByMuscle(listOf(set()), primaryFirst),
            MuscleVolumeCalculator.volumeByMuscle(listOf(set()), secondaryFirst),
        )
        assertEquals(
            mapOf(CHEST to 1_000 * KG),
            MuscleVolumeCalculator.volumeByMuscle(listOf(set()), secondaryFirst),
        )
    }

    @Test
    fun `groups are keyed by id, so a stale icon does not split one muscle in two`() {
        val restyled = CHEST.copy(icon = "ic_chest_v2")
        val links = mapOf(
            1L to listOf(primary(CHEST)),
            2L to listOf(primary(restyled)),
        )
        val sets = listOf(set(sessionExerciseId = 1), set(sessionExerciseId = 2))

        val volume = MuscleVolumeCalculator.volumeByMuscle(sets, links)

        assertEquals(1, volume.size)
        assertEquals(2_000 * KG, volume.values.single())
    }

    @Test
    fun `the session exercise overload resolves links held by exercise id`() {
        val linksByExercise = mapOf(
            70L to listOf(primary(CHEST), secondary(TRICEPS)),
            71L to listOf(primary(QUADRICEPS)),
        )
        val sessionExercises = listOf(
            sessionExercise(id = 1, exerciseId = 70),
            sessionExercise(id = 2, exerciseId = 71),
        )
        val sets = listOf(set(sessionExerciseId = 1), set(sessionExerciseId = 2, weight = 140 * KG))

        val volume = MuscleVolumeCalculator.volumeByMuscle(sets, sessionExercises, linksByExercise)

        assertEquals(1_000 * KG, volume[CHEST])
        assertEquals(500 * KG, volume[TRICEPS])
        assertEquals(1_400 * KG, volume[QUADRICEPS])
    }

    @Test
    fun `the overload fans one exercise out to both of its session exercise rows`() {
        val linksByExercise = mapOf(70L to listOf(primary(CHEST), secondary(TRICEPS)))
        val sessionExercises = listOf(
            sessionExercise(id = 1, exerciseId = 70),
            sessionExercise(id = 2, exerciseId = 70),
        )
        val sets = listOf(set(sessionExerciseId = 1), set(sessionExerciseId = 2))

        val volume = MuscleVolumeCalculator.volumeByMuscle(sets, sessionExercises, linksByExercise)

        assertEquals(2_000 * KG, volume[CHEST])
        assertEquals(1_000 * KG, volume[TRICEPS])
    }

    @Test
    fun `performing the same exercises as a superset attributes the same volume`() {
        val linksByExercise = mapOf(
            70L to listOf(primary(CHEST), secondary(TRICEPS)),
            71L to listOf(primary(QUADRICEPS)),
        )
        val sets = listOf(set(sessionExerciseId = 1), set(sessionExerciseId = 2, weight = 140 * KG))
        val separate = listOf(
            sessionExercise(id = 1, exerciseId = 70),
            sessionExercise(id = 2, exerciseId = 71),
        )
        val superset = separate.map { it.copy(supersetGroup = 0) }

        assertEquals(
            MuscleVolumeCalculator.volumeByMuscle(sets, separate, linksByExercise),
            MuscleVolumeCalculator.volumeByMuscle(sets, superset, linksByExercise),
        )
    }

    @Test
    fun `the overload drops a session exercise whose exercise has no links`() {
        val sessionExercises = listOf(sessionExercise(id = 1, exerciseId = 70))

        val volume = MuscleVolumeCalculator.volumeByMuscle(listOf(set()), sessionExercises, emptyMap())

        assertTrue(volume.isEmpty())
    }

    @Test
    fun `primary attribution agrees with the total volume of the same sets`() {
        val links = mapOf(1L to listOf(primary(CHEST)))
        val sets = List(5) { set(reps = 8, weight = 60 * KG) }

        val volume = MuscleVolumeCalculator.volumeByMuscle(sets, links)

        assertEquals(VolumeCalculator.totalVolume(sets), volume.getValue(CHEST))
    }
}
