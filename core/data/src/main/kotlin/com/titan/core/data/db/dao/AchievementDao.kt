package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.titan.core.data.db.entity.AchievementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AchievementDao {

    /** Returns the new rowid, or [NOT_INSERTED] if the achievement was already there. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOrIgnore(achievement: AchievementEntity): Long

    /** Records [achievement] as unlocked and returns whether this call wrote the row. Atomic. */
    suspend fun insertIfAbsent(achievement: AchievementEntity): Boolean = insertOrIgnore(achievement) != NOT_INSERTED

    /** Every unlock, earliest first. `id` breaks ties between unlocks of one session. */
    @Query("SELECT * FROM achievement ORDER BY unlocked_at ASC, achievement_id ASC")
    fun getAll(): Flow<List<AchievementEntity>>

    /** The ids of everything unlocked, read once. */
    @Query("SELECT achievement_id FROM achievement")
    suspend fun getAllIdsOnce(): List<String>
}
