package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.titan.core.data.db.entity.PetUnlockEntity
import com.titan.core.data.db.entity.UnlockDropEntity
import kotlinx.coroutines.flow.Flow

/** What the user owns for the titan (`pet_unlock`) and the drop claims that gave it (`unlock_drop`). */
@Dao
interface PetUnlockDao {

    @Query("SELECT `key` FROM pet_unlock")
    fun observeKeys(): Flow<List<String>>

    @Query("SELECT `key` FROM pet_unlock")
    suspend fun keys(): List<String>

    @Query("SELECT * FROM pet_unlock")
    fun observeAll(): Flow<List<PetUnlockEntity>>

    /** Stamps [key] seen at [at], the first time only. */
    @Query("UPDATE pet_unlock SET seen_at = :at WHERE `key` = :key AND seen_at IS NULL")
    suspend fun markItemSeen(
        key: String,
        at: Long,
    )

    /** One row id per row, or -1 for a key already held. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOrIgnore(rows: List<PetUnlockEntity>): List<Long>

    /** The row id, or -1 for an event already claimed. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertClaim(row: UnlockDropEntity): Long

    @Query("SELECT EXISTS(SELECT 1 FROM unlock_drop WHERE event = :event)")
    suspend fun isClaimed(event: String): Boolean

    @Query("SELECT event FROM unlock_drop")
    suspend fun claimedEvents(): List<String>

    /** Drops not yet shown, oldest first; ties in claim order. */
    @Query("SELECT * FROM unlock_drop WHERE item_key IS NOT NULL AND seen = 0 ORDER BY rolled_at, rowid")
    fun observeUnseen(): Flow<List<UnlockDropEntity>>

    @Query("UPDATE unlock_drop SET seen = 1 WHERE event IN (:events)")
    suspend fun markSeen(events: List<String>)

    /**
     * Claims [event] and stores what [roll] drops, given every key owned, in one transaction: two
     * callers racing on the same event cannot both roll it. Returns null for an event already
     * claimed, else the claim written.
     */
    @Transaction
    suspend fun claim(
        event: String,
        at: Long,
        roll: (owned: Set<String>) -> String?,
    ): UnlockDropEntity? {
        if (isClaimed(event)) return null
        val key = roll(keys().toSet())
        val row = UnlockDropEntity(event = event, itemKey = key, rolledAt = at, seen = key == null)
        insertClaim(row)
        if (key != null) insertOrIgnore(listOf(PetUnlockEntity(key = key, unlockedAt = at, origin = event)))
        return row
    }
}
