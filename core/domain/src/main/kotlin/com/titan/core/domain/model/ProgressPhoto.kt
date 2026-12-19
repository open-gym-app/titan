package com.titan.core.domain.model

/**
 * One progress photo: a picture of the user's physique, and when it was taken.
 *
 * @property takenAt when the photo was taken, epoch milliseconds UTC.
 * @property path where the image is on this device, absolute.
 * @property createdAt when it was added to the app.
 */
data class ProgressPhoto(
    val id: Long = 0,
    val takenAt: Long,
    val path: String,
    val createdAt: Long,
)
