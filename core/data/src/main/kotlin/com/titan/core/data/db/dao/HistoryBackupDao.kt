package com.titan.core.data.db.dao

import androidx.room.Insert
import androidx.room.Query
import com.titan.core.data.db.entity.SessionExerciseEntity
import com.titan.core.data.db.entity.SessionLootClaimEntity
import com.titan.core.data.db.entity.SessionPetClaimEntity
import com.titan.core.data.db.entity.SessionXpClaimEntity
import com.titan.core.data.db.entity.WorkoutSessionEntity
import com.titan.core.data.db.entity.WorkoutSetEntity

/** Whole-table reads, inserts and deletes over the workout history and its claim tables, for backup only. */
interface HistoryBackupDao {

    @Query("SELECT * FROM workout_session WHERE id >= :from ORDER BY id LIMIT :limit")
    suspend fun readSessions(
        limit: Int,
        from: Long,
    ): List<WorkoutSessionEntity>

    @Insert
    suspend fun insertSessions(rows: List<WorkoutSessionEntity>)

    @Query("DELETE FROM workout_session")
    suspend fun deleteSessions()

    @Query("SELECT * FROM session_exercise WHERE id >= :from ORDER BY id LIMIT :limit")
    suspend fun readSessionExercises(
        limit: Int,
        from: Long,
    ): List<SessionExerciseEntity>

    @Insert
    suspend fun insertSessionExercises(rows: List<SessionExerciseEntity>)

    @Query("DELETE FROM session_exercise")
    suspend fun deleteSessionExercises()

    @Query("SELECT * FROM workout_set WHERE id >= :from ORDER BY id LIMIT :limit")
    suspend fun readSets(
        limit: Int,
        from: Long,
    ): List<WorkoutSetEntity>

    @Insert
    suspend fun insertSets(rows: List<WorkoutSetEntity>)

    @Query("DELETE FROM workout_set")
    suspend fun deleteSets()

    @Query("SELECT * FROM session_xp_claim WHERE session_id >= :from ORDER BY session_id LIMIT :limit")
    suspend fun readXpClaims(
        limit: Int,
        from: Long,
    ): List<SessionXpClaimEntity>

    @Insert
    suspend fun insertXpClaims(rows: List<SessionXpClaimEntity>)

    @Query("DELETE FROM session_xp_claim")
    suspend fun deleteXpClaims()

    @Query("SELECT * FROM session_loot_claim WHERE session_id >= :from ORDER BY session_id LIMIT :limit")
    suspend fun readLootClaims(
        limit: Int,
        from: Long,
    ): List<SessionLootClaimEntity>

    @Insert
    suspend fun insertLootClaims(rows: List<SessionLootClaimEntity>)

    @Query("DELETE FROM session_loot_claim")
    suspend fun deleteLootClaims()

    @Query("SELECT * FROM session_pet_claim WHERE session_id >= :from ORDER BY session_id LIMIT :limit")
    suspend fun readPetClaims(
        limit: Int,
        from: Long,
    ): List<SessionPetClaimEntity>

    @Insert
    suspend fun insertPetClaims(rows: List<SessionPetClaimEntity>)

    @Query("DELETE FROM session_pet_claim")
    suspend fun deletePetClaims()
}
