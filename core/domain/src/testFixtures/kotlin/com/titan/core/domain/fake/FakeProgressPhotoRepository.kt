package com.titan.core.domain.fake

import com.titan.core.domain.model.ProgressPhoto
import com.titan.core.domain.repository.PhotoSource
import com.titan.core.domain.repository.ProgressPhotoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.IOException

/** The photo store, in memory: it records what it was handed, and when relative to the transaction. */
class FakeProgressPhotoRepository : ProgressPhotoRepository {

    private val photos = MutableStateFlow<List<ProgressPhoto>>(emptyList())

    /** What was stored, as (id, takenAt). */
    val stored = mutableListOf<Pair<Long, Long>>()

    /** Photos refused as though their bytes were not an image, by their `takenAt`. */
    var failOn: Set<Long> = emptySet()

    /** Photos whose store throws something other than an `IOException`, by their `takenAt`. */
    var crashOn: Set<Long> = emptySet()

    /** Whether each store let the image's own time overrule `takenAt`, in order. */
    val imageTimePreferred = mutableListOf<Boolean>()

    var storedInsideTransaction = 0
        private set

    /** Whether a transaction is open when a photo is stored. */
    var inTransaction: () -> Boolean = { false }

    override fun getAll(): Flow<List<ProgressPhoto>> = photos

    override suspend fun add(
        source: PhotoSource,
        takenAt: Long,
        preferImageTime: Boolean,
    ): Long {
        if (takenAt in failOn) throw IOException("not an image")
        if (takenAt in crashOn) throw IllegalStateException("store failure")
        if (inTransaction()) storedInsideTransaction++
        imageTimePreferred += preferImageTime
        val id = stored.size + 1L
        stored += id to takenAt
        photos.value += ProgressPhoto(id = id, takenAt = takenAt, path = "/photos/$id.jpg", createdAt = takenAt)
        return id
    }

    override suspend fun delete(id: Long) {
        photos.value = photos.value.filterNot { it.id == id }
    }
}
