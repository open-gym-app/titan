package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.titan.core.data.db.entity.PetEntity
import com.titan.core.data.db.entity.PetStateEntity
import com.titan.core.data.mapper.toDomain
import com.titan.core.data.mapper.toEntity
import com.titan.core.domain.gamification.TitanPause
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel
import kotlinx.coroutines.flow.Flow

@Suppress("TooManyFunctions")
@Dao
interface PetDao {

    /** Throws `SQLiteConstraintException` for a second pet from the same egg. */
    @Insert
    suspend fun insert(pet: PetEntity): Long

    /** Kept pets, flagged rows first, then oldest first. */
    @Query("SELECT * FROM pet WHERE released_at IS NULL ORDER BY is_active DESC, id")
    fun observeAll(): Flow<List<PetEntity>>

    /** The lowest flagged id, should a table hold two. */
    @Query("SELECT * FROM pet WHERE is_active = 1 AND released_at IS NULL ORDER BY id LIMIT 1")
    fun observeActive(): Flow<PetEntity?>

    /** The pet hatched from this egg, released or not. */
    @Query("SELECT * FROM pet WHERE hatched_from_item_id = :collectedItemId")
    suspend fun findByEgg(collectedItemId: Long): PetEntity?

    /** Inserts a newly hatched pet in one transaction, active if no other pet is. */
    @Transaction
    suspend fun hatch(pet: PetEntity): Long {
        val id = insert(pet.copy(isActive = activeId() == null))
        insertState(TitanCheckpoint(fuel = TitanFuel.START, at = pet.hatchedAt).toEntity(id))
        return id
    }

    @Insert
    suspend fun insertState(state: PetStateEntity)

    /** The pet hatched from [collectedItemId] and the active id, read in one transaction. */
    @Transaction
    suspend fun findByEggWithActiveId(collectedItemId: Long): Pair<PetEntity, Long?>? =
        findByEgg(collectedItemId)?.let { it to activeId() }

    /** Null for a released pet. */
    @Query("SELECT * FROM pet WHERE id = :id AND released_at IS NULL")
    fun observeById(id: Long): Flow<PetEntity?>

    /** Null for a released pet. */
    @Query("SELECT * FROM pet WHERE id = :id AND released_at IS NULL")
    suspend fun find(id: Long): PetEntity?

    /** Stores a branch, and [steadfast] with it, on pet [id] if it has none. Returns the rows written. */
    @Query(
        "UPDATE pet SET branch = :branch, steadfast = (steadfast OR :steadfast) " +
            "WHERE id = :id AND branch IS NULL AND released_at IS NULL",
    )
    suspend fun settleEvolution(
        id: Long,
        branch: String,
        steadfast: Boolean,
    ): Int

    @Query("UPDATE pet SET form_seen = :formKey WHERE id = :id")
    suspend fun markFormSeen(
        id: Long,
        formKey: String,
    )

    /** The lowest flagged id, or null with no active pet. */
    @Query("SELECT MIN(id) FROM pet WHERE is_active = 1 AND released_at IS NULL")
    suspend fun activeId(): Long?

    @Query("SELECT COUNT(*) FROM pet WHERE released_at IS NULL")
    suspend fun count(): Int

    @Query("SELECT EXISTS(SELECT 1 FROM pet WHERE id = :id AND released_at IS NULL)")
    suspend fun exists(id: Long): Boolean

    @Query("UPDATE pet SET is_active = (id = :id)")
    suspend fun flagOnly(id: Long)

    /**
     * Makes [id] the one active pet in one transaction, or changes nothing if there is no such pet. Moves only the
     * flag.
     */
    @Transaction
    suspend fun makeActive(id: Long): Boolean {
        if (!exists(id)) return false
        flagOnly(id)
        return true
    }

    /** @return how many rows changed: 1, or 0 for an id that is not there or released. */
    @Query("UPDATE pet SET nickname = :nickname WHERE id = :id AND released_at IS NULL")
    suspend fun rename(
        id: Long,
        nickname: String?,
    ): Int

    @Query("SELECT * FROM pet WHERE is_active = 1 AND released_at IS NULL ORDER BY id LIMIT 1")
    suspend fun active(): PetEntity?

    @Update
    suspend fun update(pet: PetEntity)

    /**
     * Rewrites the active pet through [change] in one transaction and returns the row before and after, or null with no
     * active pet.
     */
    @Transaction
    suspend fun changeActive(change: (PetEntity) -> PetEntity): Pair<PetEntity, PetEntity>? {
        val before = active() ?: return null
        val after = change(before)
        update(after)
        return before to after
    }

    /** @return how many rows changed: 1, or 0 for an id that is not there or already released. */
    @Query("UPDATE pet SET released_at = :at, is_active = 0 WHERE id = :id AND released_at IS NULL")
    suspend fun markReleased(
        id: Long,
        at: Long,
    ): Int

    @Query("DELETE FROM pet_loadout WHERE pet_id = :id")
    suspend fun deleteLoadout(id: Long)

    @Query("DELETE FROM pet_backdrop WHERE pet_id = :id")
    suspend fun deleteBackdrop(id: Long)

    @Query("DELETE FROM pet_state WHERE pet_id = :id")
    suspend fun deleteState(id: Long)

    @Query("SELECT MIN(id) FROM pet WHERE released_at IS NULL")
    suspend fun oldestKeptId(): Long?

    /**
     * Marks pet [id] released, empties its loadout, backdrop and vitals, and, if it was active, makes the oldest kept
     * pet active and [resume]s it, in one transaction.
     *
     * @return false, having changed nothing, for an id that is not there or already released.
     */
    @Transaction
    suspend fun release(
        id: Long,
        at: Long,
    ): Boolean {
        val wasActive = activeId() == id
        if (markReleased(id, at) == 0) return false
        deleteLoadout(id)
        deleteBackdrop(id)
        deleteState(id)
        if (wasActive) {
            oldestKeptId()?.let {
                flagOnly(it)
                resume(it, at)
            }
        }
        return true
    }

    @Query("SELECT * FROM pet_state WHERE pet_id = :id")
    suspend fun stateOf(id: Long): PetStateEntity?

    @Upsert
    suspend fun upsertState(state: PetStateEntity)

    /**
     * Restarts pet [id]'s paused life at [at] from its saved fuel, or from a full hatch-day tank if it has no
     * checkpoint.
     */
    suspend fun resume(
        id: Long,
        at: Long,
    ) {
        val pet = find(id) ?: return
        val paused = stateOf(id)?.toDomain() ?: TitanCheckpoint(fuel = TitanFuel.START, at = pet.hatchedAt)
        upsertState(TitanPause.resume(paused, at).toEntity(id))
    }
}
