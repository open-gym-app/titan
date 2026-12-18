package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.TitanPause
import com.titan.core.domain.gamification.TitanSimulation
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.model.TitanLife
import com.titan.core.domain.repository.TitanLifeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Every titan's life, in memory, over [pets]' active flag: the active one simulated to [now] from
 * its checkpoint, the others paused, and [activate] moving both checkpoints with the flag — the
 * rule `TitanLifeRepositoryImpl` holds. No meals: feeding has its own test.
 */
class FakeTitanLives(
    private val pets: FakePetRepository,
    var now: Long = 0,
) : TitanLifeRepository {

    /** Each titan's checkpoint; one not here starts from the hatch-day tank at its hatch. */
    val checkpoints = mutableMapOf<Long, TitanCheckpoint>()

    override fun observe(petId: Long): Flow<TitanLife?> =
        pets.observeAll().map { all -> lifeOf(petId, active = all.firstOrNull { it.id == petId }?.isActive) }

    override suspend fun <R> update(
        petId: Long,
        block: suspend (life: TitanLife, now: Long) -> R,
    ): R? {
        if (pets.observeActive().first()?.id != petId) return null
        val life = observe(petId).first() ?: return null
        return block(life, now).also { checkpoints[petId] = life.checkpoint }
    }

    override suspend fun activate(petId: Long): Boolean {
        val all = pets.observeAll().first()
        if (all.none { it.id == petId }) return false
        val before = all.firstOrNull { it.isActive }?.id
        if (before == petId) return true
        before?.let { checkpoints[it] = TitanPause.pause(lifeOf(it, active = true)!!, now) }
        pets.setActive(petId)
        checkpoints[petId] = TitanPause.resume(checkpointOf(petId), now)
        return true
    }

    private fun lifeOf(
        petId: Long,
        active: Boolean?,
    ): TitanLife? =
        when (active) {
            null -> null
            true -> TitanSimulation.live(petId, checkpointOf(petId), emptyList(), now)
            false -> TitanPause.paused(checkpointOf(petId))
        }

    private fun checkpointOf(petId: Long): TitanCheckpoint {
        val hatchedAt = pets.held.first { it.id == petId }.hatchedAt.toEpochMilli()
        return checkpoints[petId] ?: TitanCheckpoint(TitanFuel.START, hatchedAt)
    }
}
