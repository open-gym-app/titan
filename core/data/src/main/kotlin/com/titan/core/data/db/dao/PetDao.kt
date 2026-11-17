package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.titan.core.data.db.entity.PetEntity
import com.titan.core.data.db.entity.PetPowerSnapshotEntity
import com.titan.core.data.db.entity.PetStateEntity
import com.titan.core.data.mapper.toEntity
import com.titan.core.domain.gamification.TitanRules
import kotlinx.coroutines.flow.Flow

@Dao
interface PetDao {

    /** Throws `SQLiteConstraintException` for a second pet from the same egg. */
    @Insert
    suspend fun insert(pet: PetEntity): Long

    /** Flagged rows first, then oldest row first. The caller decides which flagged row counts. */
    @Query("SELECT * FROM pet ORDER BY is_active DESC, id")
    fun observeAll(): Flow<List<PetEntity>>

    /** The lowest flagged id: the degrade for a table holding two. */
    @Query("SELECT * FROM pet WHERE is_active = 1 ORDER BY id LIMIT 1")
    fun observeActive(): Flow<PetEntity?>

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
        insertState(TitanRules.starting(pet.hatchedAt).toEntity(id))
        return id
    }

    /** The starting state, written in the hatch's own transaction. */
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

    @Query("SELECT * FROM pet WHERE id = :id")
    fun observeById(id: Long): Flow<PetEntity?>

    @Query("SELECT * FROM pet WHERE id = :id")
    suspend fun find(id: Long): PetEntity?

    /** The lowest flagged id, or null with no active pet. */
    @Query("SELECT MIN(id) FROM pet WHERE is_active = 1")
    suspend fun activeId(): Long?

    @Query("SELECT COUNT(*) FROM pet")
    suspend fun count(): Int

    @Query("SELECT EXISTS(SELECT 1 FROM pet WHERE id = :id)")
    suspend fun exists(id: Long): Boolean

    @Query("UPDATE pet SET is_active = (id = :id)")
    suspend fun flagOnly(id: Long)

    /**
     * Makes [id] the one active pet, or changes nothing if there is no such pet.
     *
     * One transaction, so no reader sees zero active pets between the clear and the set, and a
     * missing id does not deactivate the pet that was active.
     */
    @Transaction
    suspend fun makeActive(id: Long): Boolean {
        if (!exists(id)) return false
        flagOnly(id)
        return true
    }

    /** @return how many rows changed: 1, or 0 for an id that is not there. */
    @Query("UPDATE pet SET nickname = :nickname WHERE id = :id")
    suspend fun rename(
        id: Long,
        nickname: String?,
    ): Int

    @Query("SELECT * FROM pet WHERE is_active = 1 ORDER BY id LIMIT 1")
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
    suspend fun changeActive(
        change: (PetEntity) -> PetEntity,
        snapshotOf: (PetEntity) -> PetPowerSnapshotEntity,
    ): Pair<PetEntity, PetEntity>? {
        val before = active() ?: return null
        val after = change(before)
        update(after)
        upsertSnapshot(snapshotOf(after))
        return before to after
    }

    /** The week's snapshot, replacing an earlier one for the same week. */
    @Upsert
    suspend fun upsertSnapshot(snapshot: PetPowerSnapshotEntity)
}
