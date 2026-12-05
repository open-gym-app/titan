package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.titan.core.data.db.entity.DeletedHealthConnectSessionEntity

/**
 * The session import's memory of the imported sessions the user deleted — see
 * [DeletedHealthConnectSessionEntity] for why it keeps one.
 *
 * Written by `SessionDeletionRepositoryImpl`, in the transaction that deletes the session, and
 * read by `HealthConnectSessionRepositoryImpl` for the import.
 */
@Dao
interface DeletedHealthConnectSessionDao {

    /**
     * Keeps a deleted import's record id. Ignored for an id already kept: a restored file can hold
     * the same record as a session and as a deletion, and deleting that session again says nothing
     * new.
     */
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
