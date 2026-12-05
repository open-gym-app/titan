package com.titan.core.domain.healthconnect

import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.usecase.FakeHealthConnect
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SetFiguresTest {

    private val all = HealthConnectSetMetric.entries.toSet()

    private fun set(
        id: Long = 1L,
        completedAt: Long = 40_000L,
        duration: Long? = 20L,
        distance: Long? = 500_000L,
        elevationGain: Long? = 1_200L,
        steps: Int? = 3_000,
        isCompleted: Boolean = true,
    ) = WorkoutSet(
        id = id,
        sessionExerciseId = 1L,
        setNumber = 1,
        duration = duration,
        distance = distance,
        elevationGain = elevationGain,
        steps = steps,
        completedAt = completedAt,
        isCompleted = isCompleted,
        createdAt = completedAt,
        updatedAt = completedAt,
    )

    private fun figuresOf(
        vararg sets: WorkoutSet,
        metrics: Set<HealthConnectSetMetric> = all,
    ) = SetFigures.of(sets.toList(), sessionStartedAt = 10_000L, sessionEndedAt = 100_000L, metrics = metrics)

    @Test
    fun `each figure of a set is one record over the duration that ended when it was ticked`() {
        assertEquals(
            listOf(
                HealthConnectSetFigure(1L, HealthConnectSetMetric.DISTANCE, 20_000L, 40_000L, 500_000L),
                HealthConnectSetFigure(1L, HealthConnectSetMetric.ELEVATION_GAINED, 20_000L, 40_000L, 1_200L),
                HealthConnectSetFigure(1L, HealthConnectSetMetric.STEPS, 20_000L, 40_000L, 3_000L),
            ),
            figuresOf(set()),
        )
    }

    @Test
    fun `a span that reaches outside the session is held inside it`() {
        val early = figuresOf(set(completedAt = 15_000L, duration = 60L)).first()
        val late = figuresOf(set(completedAt = 120_000L, duration = 30L)).first()

        assertEquals(10_000L to 15_000L, early.startedAt to early.endedAt)
        assertEquals(90_000L to 100_000L, late.startedAt to late.endedAt)
    }

    @Test
    fun `a span left empty once held inside the session writes nothing`() {
        assertTrue(figuresOf(set(completedAt = 5_000L)).isEmpty())
        assertTrue(figuresOf(set(completedAt = 150_000L, duration = 10L)).isEmpty())
    }

    @Test
    fun `sets ticked together are laid end to end from the last one back, never over the same minutes`() {
        val figures = figuresOf(
            set(id = 1L, completedAt = 80_000L, duration = 20L),
            set(id = 2L, completedAt = 81_000L, duration = 20L),
            set(id = 3L, completedAt = 82_000L, duration = 20L, steps = null),
            set(id = 4L, completedAt = 83_000L, duration = null),
            metrics = setOf(HealthConnectSetMetric.STEPS),
        )

        // Set 3 writes no steps and set 4 has no duration: the first still takes its room, the
        // second takes none.
        assertEquals(
            listOf(1L to (22_000L to 42_000L), 2L to (42_000L to 62_000L)),
            figures.map { it.setId to (it.startedAt to it.endedAt) },
        )
    }

    @Test
    fun `a set pushed back past the session's start keeps only what is inside it`() {
        val figures = figuresOf(
            set(id = 1L, completedAt = 30_000L, duration = 20L),
            set(id = 2L, completedAt = 31_000L, duration = 20L),
            set(id = 3L, completedAt = 32_000L, duration = 20L),
        )

        assertEquals(
            listOf(2L to (10_000L to 12_000L), 3L to (12_000L to 32_000L)),
            figures.filter { it.metric == HealthConnectSetMetric.DISTANCE }
                .map { it.setId to (it.startedAt to it.endedAt) },
        )
    }

    @Test
    fun `a set with no duration, or none above zero, has no span and writes nothing`() {
        assertTrue(figuresOf(set(duration = null), set(id = 2L, duration = 0L)).isEmpty())
    }

    @Test
    fun `a duration past every bound is held there rather than overflowing`() {
        val figure = figuresOf(set(duration = Long.MAX_VALUE)).first()

        assertEquals(10_000L to 40_000L, figure.startedAt to figure.endedAt)
    }

    @Test
    fun `a set not completed writes nothing`() {
        assertTrue(figuresOf(set(isCompleted = false)).isEmpty())
    }

    @Test
    fun `a missing figure, a zero one and one Health Connect refuses are left out`() {
        val figures = figuresOf(
            set(id = 1L, distance = null, elevationGain = 0L, steps = 1_000_001),
            set(id = 2L, distance = 100_000_001L, elevationGain = 5_000_000L, steps = 1_000_000),
        )

        assertEquals(
            listOf(2L to HealthConnectSetMetric.ELEVATION_GAINED, 2L to HealthConnectSetMetric.STEPS),
            figures.map { it.setId to it.metric },
        )
    }

    @Test
    fun `only the figures asked for are made, by set id`() {
        val figures = figuresOf(
            set(id = 9L),
            set(id = 3L),
            metrics = setOf(HealthConnectSetMetric.DISTANCE),
        )

        assertEquals(listOf(3L, 9L), figures.map { it.setId })
        assertTrue(figures.all { it.metric == HealthConnectSetMetric.DISTANCE })
    }

    @Test
    fun `each figure has its own permission`() {
        assertEquals(
            listOf(
                HealthConnectAccess.WRITE_DISTANCE,
                HealthConnectAccess.WRITE_ELEVATION_GAINED,
                HealthConnectAccess.WRITE_STEPS,
            ),
            HealthConnectSetMetric.entries.map { it.writeAccess },
        )
    }

    @Test
    fun `a figure over an empty span, or outside what Health Connect accepts, is refused`() {
        assertThrows(IllegalArgumentException::class.java) {
            HealthConnectSetFigure(1L, HealthConnectSetMetric.DISTANCE, 1_000L, 1_000L, 500L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            HealthConnectSetFigure(1L, HealthConnectSetMetric.STEPS, 1_000L, 2_000L, 0L)
        }
    }

    @Test
    fun `only the records not kept are removed, and nothing is asked to go when none are stale`() =
        runTest {
            val healthConnect = FakeHealthConnect()
            listOf(1L, 2L).forEach { setId ->
                healthConnect.setFigures += FakeHealthConnect.StoredSetFigure(
                    sessionId = 7L,
                    sessionStartedAt = 10_000L,
                    figure = HealthConnectSetFigure(setId, HealthConnectSetMetric.DISTANCE, 20_000L, 40_000L, 500L),
                )
            }

            healthConnect.removeSetFiguresExcept(
                HealthConnectSetMetric.DISTANCE,
                7L,
                10_000L,
                100_000L,
                keep = setOf(1L, 2L),
            )
            healthConnect.removeSetFiguresExcept(
                HealthConnectSetMetric.DISTANCE,
                7L,
                10_000L,
                100_000L,
                keep = setOf(1L),
            )

            assertEquals(listOf(HealthConnectSetMetric.DISTANCE to setOf(2L)), healthConnect.setFigureDeletes)
            assertEquals(listOf(1L), healthConnect.setFigures.map { it.figure.setId })
        }
}
