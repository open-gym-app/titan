package com.titan.core.ui.component

import org.junit.Assert.assertEquals
import org.junit.Test

/** Which levels are worth extra noise. */
class LevelCeremonyTest {

    @Test
    fun `a level ending in zero or five is a milestone`() {
        listOf(5, 10, 15, 20, 50, 100).forEach { level ->
            assertEquals("level $level should be a milestone", LevelCeremony.MILESTONE, LevelCeremony.of(level))
        }
    }

    @Test
    fun `every other level is ordinary, not unmarked`() {
        listOf(1, 2, 3, 4, 6, 9, 11, 99).forEach { level ->
            assertEquals(
                "level $level should be ordinary",
                LevelCeremony.ORDINARY,
                LevelCeremony.of(level),
            )
        }
    }

    @Test
    fun `level zero is not a milestone`() {
        assertEquals(LevelCeremony.ORDINARY, LevelCeremony.of(0))
    }

    @Test
    fun `a milestone crossing is louder than an ordinary one on every axis`() {
        assertEquals(
            true,
            LevelCeremony.MILESTONE.kick > LevelCeremony.ORDINARY.kick &&
                LevelCeremony.MILESTONE.confettiPieces > LevelCeremony.ORDINARY.confettiPieces,
        )
    }
}
