package com.titan.core.domain.gamification

import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.model.TitanLife

/**
 * Only the active titan lives. The others are **paused**: their clock stops when they stop being
 * active and starts again, from the same fuel, when they are made active again.
 *
 * A titan's life is simulated from its checkpoint to now ([TitanSimulation]), so a titan left
 * inactive for a week and then simulated would come back having lived the whole week: 336
 * half-hour slots, run empty, in one read. Pausing is what stops that. The checkpoint is moved to
 * the switch on both sides, so the titan let go keeps the fuel it had, and the one made active
 * starts living from the moment it was picked:
 *
 * | Moment | Titan let go | Titan made active |
 * | --- | --- | --- |
 * | the switch | [pause]: its fuel now, at now | [resume]: the fuel it was paused on, at now |
 * | while inactive | [paused]: that fuel, resting, nothing since | lives from its checkpoint |
 *
 * Nothing new is stored: a paused titan is one whose checkpoint the simulation is not run
 * forward from, and that is read off which titan is active.
 */
object TitanPause {

    /** Where a titan let go at [now] stops: with the fuel it has, at the moment it stopped. */
    fun pause(
        life: TitanLife,
        now: Long,
    ): TitanCheckpoint = TitanCheckpoint(fuel = life.fuel, at = now)

    /**
     * Where a paused titan made active at [now] starts again: from the fuel it was paused on, at
     * [now] — no backlog of the slots it missed.
     */
    fun resume(
        paused: TitanCheckpoint,
        now: Long,
    ): TitanCheckpoint = TitanCheckpoint(fuel = paused.fuel.coerceIn(0, TitanFuel.MAX), at = now)

    /**
     * A paused titan as it reads: the fuel it was paused on, resting since then, with nothing
     * recent — whatever time has passed, since its clock is not running.
     */
    fun paused(checkpoint: TitanCheckpoint): TitanLife {
        val held = checkpoint.copy(fuel = checkpoint.fuel.coerceIn(0, TitanFuel.MAX))
        return TitanLife(
            fuel = held.fuel,
            activity = TitanActivity.REST,
            since = held.at,
            recent = emptyList(),
            checkpoint = held,
        )
    }
}
