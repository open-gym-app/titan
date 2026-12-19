package com.titan.core.domain.gamification

import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.model.TitanLife

/** Only the active titan lives. */
object TitanPause {

    /** Where a titan let go at [now] stops: with the fuel it has, at the moment it stopped. */
    fun pause(
        life: TitanLife,
        now: Long,
    ): TitanCheckpoint = TitanCheckpoint(fuel = life.fuel, at = now)

    /** Where a paused titan made active at [now] starts again: from the fuel it was paused on, at [now]. */
    fun resume(
        paused: TitanCheckpoint,
        now: Long,
    ): TitanCheckpoint = TitanCheckpoint(fuel = paused.fuel.coerceIn(0, TitanFuel.MAX), at = now)

    /** A paused titan as it reads: the fuel it was paused on, resting since then, with nothing recent. */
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
