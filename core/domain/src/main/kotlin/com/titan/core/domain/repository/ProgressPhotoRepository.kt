package com.titan.core.domain.repository

import com.titan.core.domain.model.ProgressPhoto
import kotlinx.coroutines.flow.Flow
import java.io.InputStream

/** The user's progress photos. */
interface ProgressPhotoRepository {

    /** Every photo, most recently taken first, re-emitted as the collection changes. */
    fun getAll(): Flow<List<ProgressPhoto>>

    /**
     * Stores the image [source] holds and returns the new photo's id.
     *
     * @param takenAt the photo's [ProgressPhoto.takenAt], unless [preferImageTime] lets the image overrule it.
     * @param preferImageTime whether the time the image records it was taken, when it records one, wins over [takenAt].
     * @throws java.io.IOException if the bytes cannot be read or are not an image, with nothing stored.
     */
    suspend fun add(
        source: PhotoSource,
        takenAt: Long,
        preferImageTime: Boolean,
    ): Long

    /** Removes the photo and its image, or does nothing when no photo has that id. */
    suspend fun delete(id: Long)
}

/** Where a photo's bytes come from — a camera capture or a picked image — one stream at a time. */
fun interface PhotoSource {

    /** Opens a fresh stream over the image's bytes. */
    fun open(): InputStream
}
