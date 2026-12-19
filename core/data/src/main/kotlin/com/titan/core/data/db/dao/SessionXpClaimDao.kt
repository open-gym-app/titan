package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import com.titan.core.data.db.entity.SessionXpClaimEntity

/** The per-session XP claims. */
@Dao
interface SessionXpClaimDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOrIgnore(claim: SessionXpClaimEntity): Long

    /** Claims [sessionId]'s XP and returns whether this call claimed it. Atomic. */
    suspend fun claim(sessionId: Long): Boolean = insertOrIgnore(SessionXpClaimEntity(sessionId)) != NOT_INSERTED
}
