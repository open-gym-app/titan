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

// One function per statement, and a transaction can only call its own DAO's: the release has to
// empty `pet_loadout`, `pet_backdrop` and `pet_state` and resume the titan it hands the flag to
// from here, so the count grows with what one write touches.
@Suppress("TooManyFunctions")
@Dao
interface PetDao {

    /** Throws `SQLiteConstraintException` for a second pet from the same egg. */
    @Insert
    suspend fun insert(pet: PetEntity): Long

    /**
     * Kept pets, flagged rows first, then oldest row first. The caller decides which flagged row
     * counts. Every read here but [findByEgg] passes over a released pet.
     */
    @Query("SELECT * FROM pet WHERE released_at IS NULL ORDER BY is_active DESC, id")
    fun observeAll(): Flow<List<PetEntity>>

    /** The lowest flagged id: the degrade for a table holding two. */
    @Query("SELECT * FROM pet WHERE is_active = 1 AND released_at IS NULL ORDER BY id LIMIT 1")
    fun observeActive(): Flow<PetEntity?>

    /** Released or not: an egg hatches once, and the pet it hatched answers for it either way. */
    @Query("SELECT * FROM pet WHERE hatched_from_item_id = :collectedItemId")
    suspend fun findByEgg(collectedItemId: Long): PetEntity?

    /**
     * Inserts a newly hatched pet, active if no other pet is.
     *
     * "No other pet is active" rather than "this is the first pet": a restored backup can hold
     * pets with none of them flagged, and the first hatch after it is what gives the user an
     * active pet again.
     *
     * One transaction, so two hatches cannot both see no active pet and both come out active.
     */
    @Transaction
    suspend fun hatch(pet: PetEntity): Long {
        val id = insert(pet.copy(isActive = activeId() == null))
        insertState(TitanCheckpoint(fuel = TitanFuel.START, at = pet.hatchedAt).toEntity(id))
        return id
    }

    /** The checkpoint its life starts from, written in the hatch's own transaction. */
    @Insert
    suspend fun insertState(state: PetStateEntity)

    /**
     * The pet hatched from [collectedItemId], with [activeId] as it stood when that row was read.
     *
     * One transaction, so a [makeActive] landing between the two reads cannot leave the row
     * saying one thing and the active id another.
     */
    @Transaction
    suspend fun findByEggWithActiveId(collectedItemId: Long): Pair<PetEntity, Long?>? =
        findByEgg(collectedItemId)?.let { it to activeId() }

    /** Null for a released pet too, so its state is neither drawn nor written again. */
    @Query("SELECT * FROM pet WHERE id = :id AND released_at IS NULL")
    fun observeById(id: Long): Flow<PetEntity?>

    /** Null for a released pet too, so its state is neither drawn nor written again. */
    @Query("SELECT * FROM pet WHERE id = :id AND released_at IS NULL")
    suspend fun find(id: Long): PetEntity?

    /**
     * Stores a branch on pet [id] where it has none, and the steadfast mark with it when
     * [steadfast]; a pet with a branch is left as it is. Returns the rows written.
     */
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
     * Makes [id] the one active pet, or changes nothing if there is no such pet.
     *
     * One transaction, so no reader sees zero active pets between the clear and the set, and a
     * missing id does not deactivate the pet that was active. Moves the flag and nothing else:
     * `TitanLifeRepositoryImpl.activate` pauses and resumes the two lives around it.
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
     * Rewrites the active pet through [change], in one transaction, and answers with the row
     * before and after — or null, having written nothing, with no active pet.
     *
     * A read-modify-write rather than an `UPDATE ... SET xp = xp + ?`: the caller clamps, and
     * needs both rows to report what the write did without reading again.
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

    /** The oldest kept pet, or null with none. */
    @Query("SELECT MIN(id) FROM pet WHERE released_at IS NULL")
    suspend fun oldestKeptId(): Long?

    /**
     * Lets pet [id] go: marks it released, empties its loadout and backdrop and drops its vitals, and — if it
     * was the active pet — makes the oldest pet still kept active and [resume]s it, all in one
     * transaction.
     *
     * Its gear and habitat are not lost: what the user owns is the unlock table's, which no pet
     * holds, so a piece taken off here can be worn by the next one.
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
     * Starts pet [id]'s paused life again at [at], from the fuel it was paused on
     * ([TitanPause.resume]): the titan made active by a release lives from then on, with no backlog
     * of the time it sat out. A pet with no checkpoint row starts from its hatch-day tank.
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
