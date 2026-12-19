package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.titan.core.data.db.entity.CollectedItemEntity
import kotlinx.coroutines.flow.Flow

/** The collectible inventory: one row per drop, duplicates included. */
@Dao
interface CollectedItemDao {

    /** Records one drop and returns its rowid. */
    @Insert
    suspend fun insert(item: CollectedItemEntity): Long

    /**
     * The newest [limit] drops, most recently acquired first, skipping [excluding]. `id` breaks ties between the drops
     * of one session.
     */
    @Query(
        """
        SELECT * FROM collected_item
        WHERE collectible_id NOT IN (:excluding)
        ORDER BY acquired_at DESC, id DESC
        LIMIT :limit
        """,
    )
    fun observeRecent(
        limit: Int,
        excluding: List<String>,
    ): Flow<List<CollectedItemEntity>>

    @Query("SELECT * FROM collected_item WHERE id = :id")
    suspend fun find(id: Long): CollectedItemEntity?

    /** Rows of [eggCollectibleId] that no pet names, oldest drop first. */
    @Query(
        """
        SELECT collected_item.* FROM collected_item
        LEFT JOIN pet ON pet.hatched_from_item_id = collected_item.id
        WHERE collected_item.collectible_id = :eggCollectibleId AND pet.id IS NULL
        ORDER BY collected_item.acquired_at, collected_item.id
        """,
    )
    fun observeUnhatched(eggCollectibleId: String): Flow<List<CollectedItemEntity>>
}
