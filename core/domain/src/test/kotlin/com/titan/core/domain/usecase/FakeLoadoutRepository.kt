package com.titan.core.domain.usecase

import com.titan.core.domain.repository.LoadoutRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Loadouts and backdrops in memory, by pet: what the stored rows hold, unknown slots included. */
class FakeLoadoutRepository : LoadoutRepository {

    private val rows = MutableStateFlow<Map<Long, Map<String, String>>>(emptyMap())
    private val backdrops = MutableStateFlow<Map<Long, String>>(emptyMap())

    fun backdropOf(petId: Long): String? = backdrops.value[petId]

    override fun observeBackdrop(petId: Long): Flow<String?> = backdrops.map { it[petId] }

    override suspend fun setBackdrop(
        petId: Long,
        habitatKey: String?,
    ) {
        backdrops.value = if (habitatKey == null) backdrops.value - petId else backdrops.value + (petId to habitatKey)
    }

    fun of(petId: Long): Map<String, String> = rows.value[petId].orEmpty()

    override fun observeLoadout(petId: Long): Flow<Map<String, String>> = rows.map { it[petId].orEmpty() }

    override suspend fun wear(
        petId: Long,
        slotKey: String,
        key: String,
    ): String? {
        val before = of(petId)[slotKey]
        rows.value += petId to (of(petId) + (slotKey to key))
        return before
    }

    /** A row as a restore writes it, past the checks the use cases make. */
    fun restore(
        petId: Long,
        slotKey: String,
        key: String,
    ) {
        rows.value += petId to (of(petId) + (slotKey to key))
    }

    override suspend fun takeOff(
        petId: Long,
        slotKey: String,
    ) {
        rows.value += petId to (of(petId) - slotKey)
    }
}
