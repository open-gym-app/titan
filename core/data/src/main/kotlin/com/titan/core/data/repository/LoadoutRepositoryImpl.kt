package com.titan.core.data.repository

import com.titan.core.data.db.dao.LoadoutDao
import com.titan.core.data.db.entity.PetBackdropEntity
import com.titan.core.data.db.entity.PetLoadoutEntity
import com.titan.core.domain.repository.LoadoutRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class LoadoutRepositoryImpl @Inject constructor(private val dao: LoadoutDao) : LoadoutRepository {

    override fun observeLoadout(petId: Long): Flow<Map<String, String>> =
        dao.observe(petId).map { rows -> rows.associate { it.slot to it.gear } }

    override suspend fun wear(
        petId: Long,
        slotKey: String,
        key: String,
    ): String? = dao.swap(PetLoadoutEntity(petId = petId, slot = slotKey, gear = key))

    override suspend fun takeOff(
        petId: Long,
        slotKey: String,
    ) = dao.delete(petId, slotKey)

    override fun observeBackdrop(petId: Long): Flow<String?> = dao.observeBackdrop(petId)

    override suspend fun setBackdrop(
        petId: Long,
        habitatKey: String?,
    ) {
        if (habitatKey == null) {
            dao.deleteBackdrop(petId)
        } else {
            dao.upsertBackdrop(PetBackdropEntity(petId = petId, habitat = habitatKey))
        }
    }
}
