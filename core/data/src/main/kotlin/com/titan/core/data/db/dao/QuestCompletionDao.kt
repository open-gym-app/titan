package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.titan.core.data.db.entity.QuestCompletionEntity
import kotlinx.coroutines.flow.Flow

/** What the user has completed, per quest and per period. */
@Dao
interface QuestCompletionDao {

    /** Returns the new rowid, or [NOT_INSERTED] if the quest was already completed in that period. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOrIgnore(completion: QuestCompletionEntity): Long

    /** Records [completion] and returns whether this call wrote the row. Atomic. */
    suspend fun insertIfAbsent(completion: QuestCompletionEntity): Boolean = insertOrIgnore(completion) != NOT_INSERTED

    /** The quest ids completed in the period opening on [periodStart]. */
    @Query("SELECT quest_id FROM quest_completion WHERE period_start = :periodStart")
    fun observeCompletedIds(periodStart: Long): Flow<List<String>>
}
