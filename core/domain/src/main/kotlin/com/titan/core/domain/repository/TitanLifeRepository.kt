package com.titan.core.domain.repository

import com.titan.core.domain.model.TitanLife
import kotlinx.coroutines.flow.Flow

/**
 * A pet's life, simulated from what is stored: its checkpoint and the meals it ate since.
 *
 * ### Read, simulate, never write
 *
 * Nothing here stores what the titan does. Every read runs
 * `TitanSimulation.live` from the stored checkpoint to now, so two reads at the same moment give
 * the same titan, and a read after a week away gives what a screen left open all week would have
 * shown. A pet with no checkpoint — a row lost to a hand-edited backup — starts from the
 * hatch-day tank ([com.titan.core.domain.model.TitanFuel.START]) at the moment it hatched.
 *
 * ### Only the active titan lives
 *
 * A titan that is not the active one is paused: it reads as
 * [com.titan.core.domain.gamification.TitanPause.paused], its checkpoint as it stands, whatever
 * time has passed. [activate] is the one way to change which titan lives, because it moves both
 * checkpoints with the flag.
 */
interface TitanLifeRepository {

    /**
     * [petId]'s life as of the moment of each emission, or null for a pet that is not there.
     *
     * Emits when the pet, its checkpoint, its meals or which titan is active change. Time passing on its own is not an
     * emission: a screen that wants the titan to move while it is open re-reads on its own tick.
     */
    fun observe(petId: Long): Flow<TitanLife?>

    /**
     * Reads [petId]'s life now and hands it to [block], in one transaction, then moves the stored
     * checkpoint up to [TitanLife.checkpoint] — which changes nothing [observe] reads, and keeps
     * the meals a read replays to the last half day's.
     *
     * @return [block]'s result, or null without calling it for a pet that is not there or is not
     *   the active one: a paused titan's life does not move, so a meal written to it would be lost.
     */
    suspend fun <R> update(
        petId: Long,
        block: suspend (life: TitanLife, now: Long) -> R,
    ): R?

    /**
     * Makes [petId] the active titan, in one transaction: the titan active before it is paused at
     * its fuel now ([com.titan.core.domain.gamification.TitanPause.pause]), the flag moves, and
     * [petId] resumes from the fuel it was paused on, now
     * ([com.titan.core.domain.gamification.TitanPause.resume]). Already active, nothing changes.
     *
     * @return false, having changed nothing, if no kept pet has that id.
     */
    suspend fun activate(petId: Long): Boolean
}
