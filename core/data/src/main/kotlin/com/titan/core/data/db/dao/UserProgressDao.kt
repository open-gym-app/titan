package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.titan.core.data.db.entity.UserProgressEntity
import kotlinx.coroutines.flow.Flow

/** The one progress row, which the schema pins. */
@Dao
interface UserProgressDao {

    /**
     * Writes [progress]. Public for tests; the app goes through [mutate]. Throws `SQLiteConstraintException` for an id
     * other than [UserProgressEntity.SINGLE_ROW_ID].
     */
    @Upsert
    suspend fun upsert(progress: UserProgressEntity)

    /** How many rows were rewritten: 0 until there is one. */
    @Update
    suspend fun update(progress: UserProgressEntity): Int

    /** The progress row as it changes, or null until anything has been written. */
    @Query("SELECT * FROM user_progress WHERE id = ${UserProgressEntity.SINGLE_ROW_ID}")
    fun observe(): Flow<UserProgressEntity?>

    @Query("SELECT * FROM user_progress WHERE id = ${UserProgressEntity.SINGLE_ROW_ID}")
    suspend fun getOnce(): UserProgressEntity?

    /**
     * Applies [transform] to the stored row, or to the defaults when there is none, and returns what was written, in
     * one transaction. [transform] must be pure and not touch the database.
     */
    @Transaction
    suspend fun mutate(transform: (current: UserProgressEntity) -> UserProgressEntity): UserProgressEntity {
        val updated = transform(getOnce() ?: UserProgressEntity())
        if (update(updated) == 0) upsert(updated)
        return updated
    }
}
