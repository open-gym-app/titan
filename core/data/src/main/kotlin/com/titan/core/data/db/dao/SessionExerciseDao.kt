package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.titan.core.data.db.entity.SessionExerciseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionExerciseDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(sessionExercise: SessionExerciseEntity): Long

    /** Writes a session's whole layout in one transaction, returning the new ids in the order given. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(sessionExercises: List<SessionExerciseEntity>): List<Long>

    /** One past the highest position in use on [sessionId], or 0 for none. */
    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM session_exercise WHERE session_id = :sessionId")
    suspend fun nextPosition(sessionId: Long): Int

    /**
     * Adds [rows] to the end of [sessionId]'s layout in one transaction and returns their ids in order. The positions
     * on [rows] are ignored and replaced.
     */
    @Transaction
    suspend fun appendAll(
        sessionId: Long,
        rows: List<SessionExerciseEntity>,
    ): List<Long> {
        val start = nextPosition(sessionId)
        return insertAll(rows.mapIndexed { index, row -> row.copy(position = start + index) })
    }

    @Update
    suspend fun update(sessionExercise: SessionExerciseEntity)

    @Update
    suspend fun updateAll(sessionExercises: List<SessionExerciseEntity>)

    /** Moves one row to a temporary position; the first half of [rewriteLayout]. */
    @Query("UPDATE session_exercise SET position = :position WHERE id = :id")
    suspend fun park(
        id: Long,
        position: Int,
    )

    /**
     * Rewrites the positions of [rows] in one transaction. Each row is parked at `-(position + 1)` first.
     *
     * Proof: `sessions/layout-never-collides`.
     */
    @Transaction
    suspend fun rewriteLayout(rows: List<SessionExerciseEntity>) {
        rows.forEach { row -> park(id = row.id, position = -(row.position + 1)) }
        updateAll(rows)
    }

    @Query("DELETE FROM session_exercise WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM session_exercise WHERE session_id = :sessionId ORDER BY position ASC")
    fun getBySession(sessionId: Long): Flow<List<SessionExerciseEntity>>
}
