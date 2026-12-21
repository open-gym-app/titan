package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.titan.core.data.db.entity.PetBackdropEntity
import com.titan.core.data.db.entity.PetLoadoutEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LoadoutDao {

    @Query("SELECT * FROM pet_loadout WHERE pet_id = :petId")
    fun observe(petId: Long): Flow<List<PetLoadoutEntity>>

    @Query("SELECT gear FROM pet_loadout WHERE pet_id = :petId AND slot = :slot")
    suspend fun gearIn(
        petId: Long,
        slot: String,
    ): String?

    @Upsert
    suspend fun upsert(row: PetLoadoutEntity)

    /**
     * Writes [row] and returns the gear its slot held before, in one transaction, so a concurrent
     * wear cannot slip between the read and the write and be reported as replaced twice.
     */
    @Transaction
    suspend fun swap(row: PetLoadoutEntity): String? {
        val before = gearIn(row.petId, row.slot)
        upsert(row)
        return before
    }

    @Query("DELETE FROM pet_loadout WHERE pet_id = :petId AND slot = :slot")
    suspend fun delete(
        petId: Long,
        slot: String,
    )

    @Query("SELECT habitat FROM pet_backdrop WHERE pet_id = :petId")
    fun observeBackdrop(petId: Long): Flow<String?>

    @Upsert
    suspend fun upsertBackdrop(row: PetBackdropEntity)

    @Query("DELETE FROM pet_backdrop WHERE pet_id = :petId")
    suspend fun deleteBackdrop(petId: Long)
}
