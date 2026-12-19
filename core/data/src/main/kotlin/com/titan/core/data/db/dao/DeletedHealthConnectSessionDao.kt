package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.titan.core.data.db.entity.DeletedHealthConnectSessionEntity

/** Remembers the imported sessions the user deleted. */
@Dao
interface DeletedHealthConnectSessionDao {

    /** Keeps a deleted import's record id; ignored for an id already kept. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun remember(row: DeletedHealthConnectSessionEntity)

    /** The record id of every deleted import that started in `[startedFrom, startedUntil)`. */
    @Query(
        """
        SELECT health_connect_id FROM deleted_health_connect_session
        WHERE started_at >= :startedFrom AND started_at < :startedUntil
        """,
    )
    suspend fun getIdsStartedBetween(
        startedFrom: Long,
        startedUntil: Long,
    ): List<String>
}
