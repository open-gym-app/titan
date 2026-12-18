package com.titan.feature.titan.tab

import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.gamification.TitanPause
import com.titan.core.domain.gamification.TitanSimulation
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.DropEvent
import com.titan.core.domain.model.HatchedPet
import com.titan.core.domain.model.OwnedItem
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetEvolutionChoice
import com.titan.core.domain.model.PetGain
import com.titan.core.domain.model.PetGrowth
import com.titan.core.domain.model.PetStats
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.model.TitanLife
import com.titan.core.domain.model.TitanMeal
import com.titan.core.domain.model.TrainedSession
import com.titan.core.domain.model.UnseenDrop
import com.titan.core.domain.repository.CollectedItemRepository
import com.titan.core.domain.repository.LoadoutRepository
import com.titan.core.domain.repository.PantryRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.TitanLifeRepository
import com.titan.core.domain.repository.UnlockRepository
import com.titan.core.domain.usecase.TrainingHistory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Instant

/*
 * In-memory stores for the Titan tab's ViewModel: just enough of each contract for the tab's
 * reads and the use cases it calls.
 */

class FakePets : PetRepository {

    val pets = MutableStateFlow<List<Pet>>(emptyList())
    val released = mutableListOf<Long>()

    override fun observeAll(): Flow<List<Pet>> = pets

    override fun observeActive(): Flow<Pet?> = pets.map { all -> all.firstOrNull { it.isActive } }

    override suspend fun count(): Int = pets.value.size

    /** Moves the flag, as the store's switch does; [FakeTitans.activate] calls it. */
    fun setActive(id: Long): Boolean {
        if (pets.value.none { it.id == id }) return false
        pets.value = pets.value.map { it.copy(isActive = it.id == id) }
        return true
    }

    override suspend fun release(
        id: Long,
        at: Instant,
    ): Boolean {
        val pet = pets.value.firstOrNull { it.id == id } ?: return false
        released += id
        val kept = pets.value - pet
        val nextActive = if (pet.isActive) kept.minOfOrNull { it.id } else null
        pets.value = kept.map { if (it.id == nextActive) it.copy(isActive = true) else it }
        return true
    }

    override suspend fun rename(
        id: Long,
        nickname: String?,
    ): Boolean {
        pets.value = pets.value.map { if (it.id == id) it.copy(nickname = nickname) else it }
        return true
    }

    override suspend fun findByEgg(collectedItemId: Long): Pet? = pets.value.firstOrNull { it.id == collectedItemId }

    override suspend fun hatch(
        collectedItemId: Long,
        speciesId: String,
        hatchedAt: Instant,
    ): HatchedPet {
        val pet = Pet(
            collectedItemId,
            speciesId,
            hatchedAt,
            0,
            PetStats.ZERO,
            null,
            isActive = pets.value.none { it.isActive },
        )
        pets.value += pet
        return HatchedPet(pet, isNew = true)
    }

    override suspend fun grow(
        gain: PetGain,
        evolution: PetEvolutionChoice?,
    ): PetGrowth? = null

    override suspend fun settleEvolution(
        petId: Long,
        evolution: PetEvolutionChoice,
    ): Boolean = false

    override suspend fun markFormSeen(
        petId: Long,
        formKey: String,
    ) {
        pets.value = pets.value.map { if (it.id == petId) it.copy(formSeen = formKey) else it }
    }
}

/**
 * Titans living the real simulation at [now], from a checkpoint per pet (the hatch-day tank
 * at [now] when none is set) and the meals [FakePantry] records. Given [pets], a titan that is not
 * the active one reads paused, and [activate] moves the flag there.
 */
class FakeTitans(
    var now: Long,
    private val pets: FakePets? = null,
) : TitanLifeRepository {

    /** The titans [activate] was asked for, in order. */
    val activated = mutableListOf<Long>()

    val checkpoints = MutableStateFlow<Map<Long, TitanCheckpoint>>(emptyMap())
    val meals = MutableStateFlow<Map<Long, List<TitanMeal>>>(emptyMap())

    /** Sets [petId]'s fuel as of [now], so the titan is read with exactly that much. */
    fun fuel(
        petId: Long,
        fuel: Int,
    ) {
        checkpoints.value += petId to TitanCheckpoint(fuel, now)
    }

    override fun observe(petId: Long): Flow<TitanLife?> =
        if (pets == null) {
            combine(checkpoints, meals) { _, _ -> life(petId) }
        } else {
            combine(checkpoints, meals, pets.pets) { _, _, all ->
                when (all.firstOrNull { it.id == petId }?.isActive) {
                    null -> null
                    true -> life(petId)
                    false -> TitanPause.paused(checkpoints.value[petId] ?: TitanCheckpoint(TitanFuel.START, now))
                }
            }
        }

    override suspend fun activate(petId: Long): Boolean {
        activated += petId
        return pets?.setActive(petId) ?: true
    }

    override suspend fun <R> update(
        petId: Long,
        block: suspend (life: TitanLife, now: Long) -> R,
    ): R? {
        if (pets != null && pets.pets.value.none { it.id == petId && it.isActive }) return null
        val life = life(petId)
        val result = block(life, now)
        checkpoints.value += petId to life.checkpoint
        return result
    }

    /** Records a meal of [fuel] at [now]: what a feed's consume writes. */
    fun eat(
        petId: Long,
        fuel: Int,
    ) {
        meals.value += petId to (meals.value[petId].orEmpty() + TitanMeal(now, fuel))
    }

    private fun life(petId: Long): TitanLife =
        TitanSimulation.live(
            seed = petId,
            from = checkpoints.value[petId] ?: TitanCheckpoint(TitanFuel.START, now),
            meals = meals.value[petId].orEmpty(),
            now = now,
        )
}

/** A pantry whose feeds reach [titans], when given, the way a feed's row reaches the simulation. */
class FakePantry(private val titans: FakeTitans? = null) : PantryRepository {

    val stock = MutableStateFlow(mapOf("steak" to 1))
    val eaten = mutableListOf<String>()

    override fun observePantry(): Flow<List<PantryEntry>> =
        stock.map { counts ->
            Collectibles.FOOD.map {
                PantryEntry(
                    it,
                    counts[it.id] ?: 0,
                    isNew = false,
                    newestFrom = null,
                )
            }
        }

    override suspend fun oldestInStock(foodId: String): Long? = if ((stock.value[foodId] ?: 0) > 0) 1L else null

    override suspend fun consume(
        collectedItemId: Long,
        petId: Long,
        fedAt: Long,
    ) {
        val id = stock.value.entries.first { it.value > 0 }.key
        eaten += id
        stock.value += id to (stock.value.getValue(id) - 1)
        titans?.eat(petId, Collectibles.FOOD.first { it.id == id }.fuel ?: 0)
    }

    override suspend fun markSeen(foodId: String) = Unit

    override suspend fun <T> atomically(block: suspend () -> T): T = block()
}

class FakeUnlocks : UnlockRepository {

    val keys = MutableStateFlow<Set<String>>(emptySet())

    /** The drops not yet revealed, oldest first. */
    val unseen = MutableStateFlow<List<UnseenDrop>>(emptyList())

    /** The stored pieces with their origin and seen date; [keys] alone are owned, new, from no event. */
    val owned = MutableStateFlow<List<OwnedItem>>(emptyList())

    /** The keys marked seen, in order. */
    val markedSeen = mutableListOf<String>()

    override fun observeUnlocked(): Flow<Set<String>> =
        combine(keys, owned) { held, rows -> held + rows.map { it.key } }

    override fun observeOwned(): Flow<List<OwnedItem>> =
        combine(keys, owned) { held, rows ->
            rows + (held - rows.map { it.key }.toSet()).map { OwnedItem(it, 0, null, null) }
        }

    override suspend fun markItemSeen(
        key: String,
        at: Long,
    ) {
        markedSeen += key
    }

    override suspend fun claimDrop(
        event: DropEvent,
        at: Long,
        roll: (owned: Set<String>) -> String?,
    ): UnlockRepository.ClaimResult = UnlockRepository.ClaimResult.AlreadyClaimed

    override suspend fun claimedEvents(): Set<String> = emptySet()

    override fun observeUnseenDrops(): Flow<List<UnseenDrop>> = unseen

    override suspend fun markSeen(eventKeys: List<String>) {
        unseen.value = unseen.value.filterNot { it.eventKey in eventKeys }
    }
}

class FakeLoadout : LoadoutRepository {

    val rows = MutableStateFlow<Map<String, String>>(emptyMap())
    val backdrop = MutableStateFlow<String?>(null)

    override fun observeBackdrop(petId: Long): Flow<String?> = backdrop

    override suspend fun setBackdrop(
        petId: Long,
        habitatKey: String?,
    ) {
        backdrop.value = habitatKey
    }

    override fun observeLoadout(petId: Long): Flow<Map<String, String>> = rows

    override suspend fun wear(
        petId: Long,
        slotKey: String,
        key: String,
    ): String? {
        val before = rows.value[slotKey]
        rows.value += slotKey to key
        return before
    }

    override suspend fun takeOff(
        petId: Long,
        slotKey: String,
    ) {
        rows.value -= slotKey
    }
}

class FakeEggs : CollectedItemRepository {

    val eggs = MutableStateFlow<List<CollectedItem>>(emptyList())

    override fun observeRecent(limit: Int): Flow<List<CollectedItem>> = eggs

    override suspend fun recordDrop(
        collectibleId: String,
        source: String,
        acquiredAt: Instant,
        sessionId: Long?,
    ) = Unit

    override suspend fun find(id: Long): CollectedItem? = eggs.value.firstOrNull { it.id == id }

    override fun observeUnhatchedEggs(): Flow<List<CollectedItem>> = eggs
}

/** A training log of [sessions], read the way the store reads it. */
class FakeHistory(var sessions: List<TrainedSession> = emptyList()) : TrainingHistory {
    override suspend fun invoke(
        from: Long,
        until: Long,
    ): List<TrainedSession> = sessions.filter { it.completedAt in from..until }.sortedBy { it.completedAt }

    override suspend fun finishedAt(
        from: Long,
        until: Long,
    ): List<Long> = invoke(from, until).map { it.completedAt }
}
