package com.titan.core.domain.repository

import com.titan.core.domain.model.TitanLife
import kotlinx.coroutines.flow.Flow

/** A pet's life, simulated from what is stored: its checkpoint and the meals it ate since. */
interface TitanLifeRepository {

    /** [petId]'s life as of the moment of each emission, or null for a pet that is not there. */
    fun observe(petId: Long): Flow<TitanLife?>

    /**
     * Reads [petId]'s life now and hands it to [block], in one transaction, then moves the stored checkpoint up to
     * [TitanLife.checkpoint].
     *
     * @return [block]'s result, or null without calling it for a pet that is not there or is not the active one: a
     *   paused titan's life does not move.
     */
    suspend fun <R> update(
        petId: Long,
        block: suspend (life: TitanLife, now: Long) -> R,
    ): R?

    /**
     * Makes [petId] the active titan, in one transaction: the titan active before it is paused at its fuel now
     * ([com.titan.core.domain.gamification.TitanPause.pause]), the flag moves, and [petId] resumes from the fuel it was
     * paused on, now ([com.titan.core.domain.gamification.TitanPause.resume]).
     *
     * @return false, having changed nothing, if no kept pet has that id.
     */
    suspend fun activate(petId: Long): Boolean
}
