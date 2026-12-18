package com.titan.core.domain.gamification

import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TitanPauseTest {

    @Test
    fun `a titan let go stops with the fuel it has, at the moment it stopped`() {
        val life = TitanSimulation.live(SEED, TitanCheckpoint(TitanFuel.START, START), emptyList(), START + DAY)

        assertEquals(TitanCheckpoint(life.fuel, START + DAY), TitanPause.pause(life, START + DAY))
    }

    @Test
    fun `a paused titan resumes from its fuel, now, with no backlog`() {
        val paused = TitanCheckpoint(fuel = 63, at = START)

        assertEquals(TitanCheckpoint(63, START + 30 * DAY), TitanPause.resume(paused, START + 30 * DAY))
    }

    @Test
    fun `a paused titan reads as resting on its fuel, however long it waits`() {
        val paused = TitanCheckpoint(fuel = 63, at = START)

        val read = TitanPause.paused(paused)

        assertEquals(63, read.fuel)
        assertEquals(TitanActivity.REST, read.activity)
        assertEquals(START, read.since)
        assertTrue(read.recent.isEmpty())
        assertEquals(paused, read.checkpoint)
    }

    @Test
    fun `a fuel out of range is held in it, paused or resumed`() {
        assertEquals(TitanFuel.MAX, TitanPause.paused(TitanCheckpoint(TitanFuel.MAX + 9, START)).fuel)
        assertEquals(0, TitanPause.resume(TitanCheckpoint(-3, START), START).fuel)
    }

    @Test
    fun `pausing and resuming at once changes nothing the simulation reads`() {
        val life = TitanSimulation.live(SEED, TitanCheckpoint(TitanFuel.START, START), emptyList(), START + DAY)
        val resumed = TitanPause.resume(TitanPause.pause(life, START + DAY), START + DAY)

        assertEquals(life.fuel, TitanSimulation.live(SEED, resumed, emptyList(), START + DAY).fuel)
    }

    private companion object {
        const val SEED = 7L
        const val DAY = 24 * 60 * 60 * 1000L
        const val START = 1_788_603_600_000L
    }
}
