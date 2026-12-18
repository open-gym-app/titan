package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.gamification.level
import com.titan.core.domain.gamification.stage
import com.titan.core.domain.model.HatchedPet
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetEvolutionChoice
import com.titan.core.domain.model.PetGain
import com.titan.core.domain.model.PetGrowth
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.model.PetStats
import com.titan.core.domain.repository.PetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.Instant

/**
 * The pet store, in memory, holding the two rules the real one holds: an egg hatches once, and
 * a new pet is active when no other is.
 *
 * [hatchedEggs] is what the real store's unhatched-eggs anti-join reads, so a
 * [FakeCollectedItemRepository] built over it drops an egg from that list as it hatches.
 */
class FakePetRepository : PetRepository {

    private val pets = MutableStateFlow<List<Pet>>(emptyList())
    private val eggs = MutableStateFlow<Map<Long, Long>>(emptyMap())
    private val released = mutableMapOf<Long, Pet>()

    /** The drop rows a pet has hatched from. */
    val hatchedEggs: Flow<Set<Long>> = eggs.map { it.keys }

    /** Every pet held, oldest first. */
    val held: List<Pet> get() = pets.value

    /**
     * Runs just before the next [hatch] writes, once — the window a racing second call lands in.
     */
    var beforeNextHatch: (suspend () -> Unit)? = null

    override fun observeAll(): Flow<List<Pet>> =
        pets.map { all -> all.sortedWith(compareByDescending<Pet> { it.isActive }.thenBy { it.id }) }

    override fun observeActive(): Flow<Pet?> = pets.map { all -> all.firstOrNull { it.isActive } }

    override suspend fun count(): Int = pets.value.size

    /** Moves the flag and nothing else, as `PetDao.makeActive` does; see [FakeTitanLives.activate]. */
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
        released[id] = pet.copy(isActive = false)
        val kept = pets.value - pet
        val nextActive = if (pet.isActive) kept.minOfOrNull { it.id } else null
        pets.value = kept.map { if (it.id == nextActive) it.copy(isActive = true) else it }
        return true
    }

    override suspend fun rename(
        id: Long,
        nickname: String?,
    ): Boolean {
        if (pets.value.none { it.id == id }) return false
        pets.value = pets.value.map { if (it.id == id) it.copy(nickname = nickname) else it }
        return true
    }

    override suspend fun findByEgg(collectedItemId: Long): Pet? =
        eggs.value[collectedItemId]?.let { id -> pets.value.firstOrNull { it.id == id } ?: released.getValue(id) }

    override suspend fun hatch(
        collectedItemId: Long,
        speciesId: String,
        hatchedAt: Instant,
    ): HatchedPet {
        beforeNextHatch?.let {
            beforeNextHatch = null
            it()
        }
        findByEgg(collectedItemId)?.let { return HatchedPet(pet = it, isNew = false) }
        val pet = Pet(
            // Every pet ever hatched, released ones included, named an egg.
            id = eggs.value.size + 1L,
            speciesId = speciesId,
            hatchedAt = hatchedAt,
            xp = 0,
            stats = PetStats.ZERO,
            nickname = null,
            isActive = pets.value.none { it.isActive },
        )
        eggs.value += collectedItemId to pet.id
        pets.value += pet
        return HatchedPet(pet = pet, isNew = true)
    }

    /** Held at the same bounds the real store holds, and reporting only what was added. */
    override suspend fun grow(
        gain: PetGain,
        evolution: PetEvolutionChoice?,
    ): PetGrowth? {
        val before = pets.value.firstOrNull { it.isActive } ?: return null
        val grown = before.copy(
            xp = (before.xp + gain.xp).coerceAtMost(XpCalculator.MAX_TOTAL_XP),
            stats = PetStats(
                strength = (before.stats.strength + gain.stats.strength).coerceAtMost(PetStats.MAX),
                endurance = (before.stats.endurance + gain.stats.endurance).coerceAtMost(PetStats.MAX),
                mobility = (before.stats.mobility + gain.stats.mobility).coerceAtMost(PetStats.MAX),
            ),
        )
        val marks = grown.stage == PetStage.TITAN && (before.stage < PetStage.TITAN || before.branch == null)
        val after = grown.copy(
            branch = grown.branch ?: evolution?.branch?.takeIf { grown.stage >= PetStage.ADULT },
            steadfast = if (evolution != null && marks) evolution.steadfast else grown.steadfast,
        )
        pets.value = pets.value.map { if (it.id == after.id) after else it }
        return PetGrowth(
            pet = after,
            xpGained = after.xp - before.xp,
            statsGained = PetStats(
                strength = after.stats.strength - before.stats.strength,
                endurance = after.stats.endurance - before.stats.endurance,
                mobility = after.stats.mobility - before.stats.mobility,
            ),
            levelBefore = before.level,
            levelAfter = after.level,
            stageBefore = before.stage,
            stageAfter = after.stage,
        )
    }

    override suspend fun settleEvolution(
        petId: Long,
        evolution: PetEvolutionChoice,
    ): Boolean {
        val pet = pets.value.firstOrNull { it.id == petId && it.branch == null } ?: return false
        put(pet.copy(branch = evolution.branch, steadfast = pet.steadfast || evolution.steadfast))
        return true
    }

    override suspend fun markFormSeen(
        petId: Long,
        formKey: String,
    ) {
        pets.value.firstOrNull { it.id == petId }?.let { put(it.copy(formSeen = formKey)) }
    }

    /** Puts [pet] in the store as it is, for a test that needs one already grown. */
    fun put(pet: Pet) {
        pets.value = pets.value.filterNot { it.id == pet.id } + pet
    }
}
