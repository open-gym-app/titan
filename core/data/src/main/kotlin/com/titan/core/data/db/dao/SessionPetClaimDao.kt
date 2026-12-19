package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import com.titan.core.data.db.entity.SessionPetClaimEntity

/** The per-session pet growth claims. */
@Dao
interface SessionPetClaimDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOrIgnore(claim: SessionPetClaimEntity): Long

    /** Claims [sessionId]'s growth and returns whether this call claimed it. Atomic. */
    suspend fun claim(sessionId: Long): Boolean = insertOrIgnore(SessionPetClaimEntity(sessionId)) != NOT_INSERTED
}
