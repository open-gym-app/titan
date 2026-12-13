package com.titan.core.data.repository

import androidx.room.withTransaction
import com.titan.core.data.db.TitanDatabase
import com.titan.core.data.db.dao.EatenFood
import com.titan.core.data.db.entity.PetEntity
import com.titan.core.data.mapper.toDomain
import com.titan.core.data.mapper.toEntity
import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.gamification.TitanSimulation
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.model.TitanLife
import com.titan.core.domain.model.TitanMeal
import com.titan.core.domain.repository.TitanLifeRepository
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * The titan's life over `pet_state` (the checkpoint) and `pet_feed` (the meals).
 *
 * The seed for the titan's own picks is its pet id: stable for the life of the pet, and different
 * from one pet to the next. A meal is the fuel its food holds today; one this build cannot name
 * counts for nothing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TitanLifeRepositoryImpl @Inject constructor(
    private val database: TitanDatabase,
    private val clock: Clock,
) : TitanLifeRepository {

    private val petDao get() = database.petDao()
    private val stateDao get() = database.petStateDao()

    override fun observe(petId: Long): Flow<TitanLife?> =
        combine(petDao.observeById(petId), stateDao.observe(petId)) { pet, row ->
            pet?.let { it to (row?.toDomain() ?: hatchDay(it)) }
        }.flatMapLatest { found ->
            val (pet, checkpoint) = found ?: return@flatMapLatest flowOf(null)
            stateDao.observeMeals(petId, checkpoint.at).map { meals -> live(pet, checkpoint, meals, clock.nowMillis()) }
        }

    override suspend fun <R> update(
        petId: Long,
        block: suspend (life: TitanLife, now: Long) -> R,
    ): R? =
        database.withTransaction {
            val pet = petDao.find(petId) ?: return@withTransaction null
            val checkpoint = stateDao.get(petId)?.toDomain() ?: hatchDay(pet)
            val now = clock.nowMillis()
            val life = live(pet, checkpoint, stateDao.meals(petId, checkpoint.at), now)
            val result = block(life, now)
            if (life.checkpoint != checkpoint) stateDao.upsert(life.checkpoint.toEntity(petId))
            result
        }

    private fun live(
        pet: PetEntity,
        checkpoint: TitanCheckpoint,
        meals: List<EatenFood>,
        now: Long,
    ): TitanLife =
        TitanSimulation.live(
            seed = pet.id,
            from = checkpoint,
            meals = meals.mapNotNull { meal ->
                Collectibles.byId(meal.collectibleId)?.fuel?.let { TitanMeal(at = meal.fedAt, fuel = it) }
            },
            now = now,
        )

    /** Where a pet with no checkpoint row starts: the hatch-day tank, from its hatch. */
    private fun hatchDay(pet: PetEntity) = TitanCheckpoint(fuel = TitanFuel.START, at = pet.hatchedAt)
}
