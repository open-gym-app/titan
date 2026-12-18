package com.titan.core.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.titan.core.data.db.dao.PetDao
import com.titan.core.data.db.entity.PetEntity
import com.titan.core.data.mapper.repaired
import com.titan.core.data.mapper.toDomain
import com.titan.core.domain.gamification.PetEvolution
import com.titan.core.domain.gamification.PetNickname
import com.titan.core.domain.gamification.PetNicknameResult
import com.titan.core.domain.gamification.PetStages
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
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

class PetRepositoryImpl @Inject constructor(private val petDao: PetDao) : PetRepository {

    override fun observeAll(): Flow<List<Pet>> =
        petDao.observeAll().map { rows ->
            // Two flagged rows is a state a restore can produce. The lowest id is the active one,
            // and the query has already put it first.
            val activeId = rows.filter { it.isActive }.minOfOrNull { it.id }
            rows.map { it.toDomain(isActive = it.id == activeId) }
                .sortedWith(compareByDescending<Pet> { it.isActive }.thenBy { it.id })
        }

    override fun observeActive(): Flow<Pet?> = petDao.observeActive().map { it?.toDomain(isActive = true) }

    override suspend fun count(): Int = petDao.count()

    override suspend fun setActive(id: Long): Boolean = petDao.makeActive(id)

    override suspend fun release(
        id: Long,
        at: Instant,
    ): Boolean = petDao.release(id, at.toEpochMilli())

    override suspend fun rename(
        id: Long,
        nickname: String?,
    ): Boolean {
        require(nickname == null || PetNickname.validate(nickname) == PetNicknameResult.Valid(nickname)) {
            "a nickname reaches the store already validated and trimmed"
        }
        return petDao.rename(id, nickname) > 0
    }

    /**
     * Active only if the row is the flagged one with the lowest id: the same degrade the observed
     * reads apply, from the row and the active id read together.
     */
    override suspend fun findByEgg(collectedItemId: Long): Pet? =
        petDao.findByEggWithActiveId(collectedItemId)?.let { (row, activeId) ->
            row.toDomain(isActive = row.isActive && row.id == activeId)
        }

    override suspend fun hatch(
        collectedItemId: Long,
        speciesId: String,
        hatchedAt: Instant,
    ): HatchedPet {
        val isNew = try {
            petDao.hatch(
                PetEntity(
                    speciesId = speciesId,
                    hatchedFromItemId = collectedItemId,
                    hatchedAt = hatchedAt.toEpochMilli(),
                ),
            )
            true
        } catch (_: SQLiteConstraintException) {
            // The unique index on the egg, lost to a racing call — or the foreign key, for a row
            // that is not there. The read below tells the two apart.
            false
        }
        val pet = checkNotNull(findByEgg(collectedItemId)) { "drop row $collectedItemId hatched nothing" }
        return HatchedPet(pet = pet, isNew = isNew)
    }

    override suspend fun grow(
        gain: PetGain,
        evolution: PetEvolutionChoice?,
    ): PetGrowth? {
        val (before, after) = petDao.changeActive { stored ->
            // Repaired first, so the increment lands on a row inside its ranges and the figures
            // reported below are differences of two valid rows.
            val row = stored.repaired()
            row.copy(
                xp = (row.xp + gain.xp).coerceAtMost(XpCalculator.MAX_TOTAL_XP),
                strength = (row.strength + gain.stats.strength).coerceAtMost(PetStats.MAX),
                endurance = (row.endurance + gain.stats.endurance).coerceAtMost(PetStats.MAX),
                mobility = (row.mobility + gain.stats.mobility).coerceAtMost(PetStats.MAX),
            ).evolved(from = row, evolution)
        }?.let { (stored, written) -> stored.toDomain(isActive = true) to written.toDomain(isActive = true) }
            ?: return null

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
    ): Boolean = petDao.settleEvolution(petId, evolution.branch.key, evolution.steadfast) > 0

    override suspend fun markFormSeen(
        petId: Long,
        formKey: String,
    ) = petDao.markFormSeen(petId, formKey)

    /**
     * This grown row with what [evolution] decides for the stages it entered since [from]: the
     * branch on entering the adult stage without one, the steadfast mark on entering the titan's —
     * or with the branch, for a titan that had none: nothing settles it once it has a branch.
     */
    private fun PetEntity.evolved(
        from: PetEntity,
        evolution: PetEvolutionChoice?,
    ): PetEntity {
        evolution ?: return this
        val stageAfter = PetStages.stageForLevel(XpCalculator.levelForTotalXp(xp))
        val stageBefore = PetStages.stageForLevel(XpCalculator.levelForTotalXp(from.xp))
        val marks = stageAfter == PetStage.TITAN && (stageBefore < PetStage.TITAN || from.branch == null)
        return copy(
            branch = branch ?: evolution.branch.key.takeIf { stageAfter >= PetEvolution.BRANCH_STAGE },
            steadfast = if (marks) evolution.steadfast else steadfast,
        )
    }
}
