package com.titan.core.domain.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

private const val NOW: Long = 1_700_000_000_000L

/** What may be handed to a [BackgroundRestTimer], and what may not. */
class BackgroundRestTest {

    @Test
    fun `a rest carries the snapshot the draft is written from, not a second copy of it`() {
        val rest = RestTimerSnapshot.of(RestTimerState.Running(45.seconds, 90.seconds), NOW)

        val background = BackgroundRest(
            sessionId = 7,
            exerciseName = "Bench press",
            setNumber = 2,
            rest = rest,
        )

        assertEquals(rest, background.rest)
        assertEquals(7L, background.sessionId)
        assertEquals("Bench press", background.exerciseName)
        assertEquals(2, background.setNumber)
    }

    @Test
    fun `an exercise deleted since the session started leaves the name out`() {
        val background = BackgroundRest(
            sessionId = 7,
            exerciseName = null,
            setNumber = 3,
            rest = RestTimerSnapshot.Idle,
        )

        assertNull(background.exerciseName)
    }

    @Test
    fun `a rest with no session behind it is refused`() {
        listOf(0L, -1L).forEach { sessionId ->
            assertThrows(IllegalArgumentException::class.java) {
                BackgroundRest(sessionId, "Bench press", setNumber = 1, rest = RestTimerSnapshot.Idle)
            }
        }
    }

    @Test
    fun `an exercise is never named without the set that comes next`() {
        assertThrows(IllegalArgumentException::class.java) {
            BackgroundRest(7, "Bench press", setNumber = null, rest = RestTimerSnapshot.Idle)
        }
    }

    @Test
    fun `sets are numbered from one, as the lifter reads them`() {
        listOf(0, -1).forEach { setNumber ->
            assertThrows(IllegalArgumentException::class.java) {
                BackgroundRest(
                    sessionId = 7,
                    exerciseName = "Bench press",
                    setNumber = setNumber,
                    rest = RestTimerSnapshot.Idle,
                )
            }
        }
    }
}
