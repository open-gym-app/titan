package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Query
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
}
