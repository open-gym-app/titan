package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Counts the user's own rows, per kind. */
@Dao
interface LocalDataDao {

    @Query("SELECT COUNT(*) FROM workout_session")
    fun countSessions(): Flow<Int>

    @Query("SELECT COUNT(*) FROM workout_set")
    fun countSets(): Flow<Int>

    @Query("SELECT COUNT(*) FROM workout_template")
    fun countTemplates(): Flow<Int>

    @Query("SELECT COUNT(*) FROM personal_record")
    fun countPersonalRecords(): Flow<Int>

    /** Exercises the user added themselves. */
    @Query("SELECT COUNT(*) FROM exercise WHERE is_custom = 1")
    fun countCustomExercises(): Flow<Int>

    @Query("SELECT COUNT(*) FROM body_measurement")
    fun countBodyMeasurements(): Flow<Int>

    @Query("SELECT COUNT(*) FROM progress_photo")
    fun countProgressPhotos(): Flow<Int>

    /** When the oldest session on the device was started, or null if there is none. */
    @Query("SELECT MIN(created_at) FROM workout_session")
    fun firstSessionAt(): Flow<Long?>

    @Query("DELETE FROM personal_record")
    suspend fun deletePersonalRecords()

    @Query("DELETE FROM workout_set")
    suspend fun deleteSets()

    @Query("DELETE FROM session_exercise")
    suspend fun deleteSessionExercises()

    @Query("DELETE FROM workout_session")
    suspend fun deleteSessions()

    /** Deletes every session with its exercises, sets and records, children first. */
    @Transaction
    suspend fun deleteHistory() {
        deletePersonalRecords()
        deleteSets()
        deleteSessionExercises()
        deleteSessions()
    }
}
