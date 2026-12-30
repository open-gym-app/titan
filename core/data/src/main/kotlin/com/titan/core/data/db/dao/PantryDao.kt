package com.titan.core.data.db.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.titan.core.data.db.entity.PetFeedEntity
import kotlinx.coroutines.flow.Flow

/** What is in stock of one food, and the session its newest drop came from. */
data class FoodStock(
    @ColumnInfo(name = "collectible_id") val collectibleId: String,
    @ColumnInfo(name = "held") val held: Int,
    @ColumnInfo(name = "is_new") val isNew: Boolean,
    @ColumnInfo(name = "session_id") val sessionId: Long?,
    @ColumnInfo(name = "session_name") val sessionName: String?,
    @ColumnInfo(name = "session_finished_at") val sessionFinishedAt: Long?,
)

@Dao
interface PantryDao {

    /**
     * The stock of each of [foodIds] that has a drop no feed names. The newest drop is the last acquired, then the
     * greatest `id`; a food is new when any drop in stock is past the last one seen.
     */
    @Query(
        """
        SELECT stock.collectible_id AS collectible_id, stock.held AS held,
            stock.greatest_id > COALESCE(fs.seen_up_to, 0) AS is_new,
            newest.session_id AS session_id, ws.name AS session_name, ws.completed_at AS session_finished_at
        FROM (
            SELECT ci.collectible_id AS collectible_id, COUNT(*) AS held, MAX(ci.id) AS greatest_id,
                (
                    SELECT latest.id FROM collected_item latest
                    WHERE latest.collectible_id = ci.collectible_id
                        AND NOT EXISTS (SELECT 1 FROM pet_feed eaten WHERE eaten.collected_item_id = latest.id)
                    ORDER BY latest.acquired_at DESC, latest.id DESC
                    LIMIT 1
                ) AS newest_id
            FROM collected_item ci
            LEFT JOIN pet_feed pf ON pf.collected_item_id = ci.id
            WHERE pf.collected_item_id IS NULL AND ci.collectible_id IN (:foodIds)
            GROUP BY ci.collectible_id
        ) stock
        INNER JOIN collected_item newest ON newest.id = stock.newest_id
        LEFT JOIN workout_session ws ON ws.id = newest.session_id
        LEFT JOIN food_seen fs ON fs.collectible_id = stock.collectible_id
        """,
    )
    fun observeStock(foodIds: List<String>): Flow<List<FoodStock>>

    /** The oldest drop of [foodId] by `id` that is not yet eaten. */
    @Query(
        """
        SELECT ci.id FROM collected_item ci
        LEFT JOIN pet_feed pf ON pf.collected_item_id = ci.id
        WHERE pf.collected_item_id IS NULL AND ci.collectible_id = :foodId
        ORDER BY ci.id
        LIMIT 1
        """,
    )
    suspend fun oldestInStock(foodId: String): Long?

    /** Throws `SQLiteConstraintException` for an item already eaten. */
    @Insert
    suspend fun insertFeed(feed: PetFeedEntity)

    @Query(
        """
        INSERT OR REPLACE INTO food_seen (collectible_id, seen_up_to)
        SELECT :foodId, COALESCE(MAX(id), 0) FROM collected_item WHERE collectible_id = :foodId
        """,
    )
    suspend fun markSeen(foodId: String)
}
