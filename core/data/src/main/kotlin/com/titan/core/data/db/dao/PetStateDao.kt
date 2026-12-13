package com.titan.core.data.db.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.titan.core.data.db.entity.PetStateEntity
import kotlinx.coroutines.flow.Flow

/** One meal a pet ate: which food, and when. */
data class EatenFood(
    @ColumnInfo(name = "collectible_id") val collectibleId: String,
    @ColumnInfo(name = "fed_at") val fedAt: Long,
)

@Dao
interface PetStateDao {

    @Query("SELECT * FROM pet_state WHERE pet_id = :petId")
    fun observe(petId: Long): Flow<PetStateEntity?>

    @Query("SELECT * FROM pet_state WHERE pet_id = :petId")
    suspend fun get(petId: Long): PetStateEntity?

    @Upsert
    suspend fun upsert(state: PetStateEntity)

    /**
     * What [petId] ate from [since] on, oldest first. Observed, so a feed moves the titan at once.
     * Read through `pet_feed`'s `pet_id` index; a checkpoint leaves only the last half day's to replay.
     */
    @Query(
        """
        SELECT ci.collectible_id, pf.fed_at FROM pet_feed pf
        JOIN collected_item ci ON ci.id = pf.collected_item_id
        WHERE pf.pet_id = :petId AND pf.fed_at >= :since
        ORDER BY pf.fed_at
        """,
    )
    fun observeMeals(
        petId: Long,
        since: Long,
    ): Flow<List<EatenFood>>

    /** [observeMeals], once, for a write's own transaction. */
    @Query(
        """
        SELECT ci.collectible_id, pf.fed_at FROM pet_feed pf
        JOIN collected_item ci ON ci.id = pf.collected_item_id
        WHERE pf.pet_id = :petId AND pf.fed_at >= :since
        ORDER BY pf.fed_at
        """,
    )
    suspend fun meals(
        petId: Long,
        since: Long,
    ): List<EatenFood>
}
