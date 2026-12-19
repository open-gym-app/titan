package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import com.titan.core.data.db.entity.SessionLootClaimEntity

/** The per-session loot claims. */
@Dao
interface SessionLootClaimDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOrIgnore(claim: SessionLootClaimEntity): Long

    /** Claims [sessionId]'s roll and returns whether this call claimed it. Atomic. */
    suspend fun claim(sessionId: Long): Boolean = insertOrIgnore(SessionLootClaimEntity(sessionId)) != NOT_INSERTED
}
