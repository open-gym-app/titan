package com.titan.core.data.photo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import com.titan.core.domain.repository.PhotoSource
import java.io.IOException
import java.io.OutputStream
import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import kotlin.math.max
import kotlin.math.roundToInt

/** Re-encodes an image as a JPEG at most [MAX_EDGE] pixels on its longer side, upright, without metadata. */
internal object PhotoEncoder {

    const val MAX_EDGE = 2048

    const val QUALITY = 85

    private val EXIF_DATE = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")

    /** By name. */
    private const val TAG_OFFSET_TIME_ORIGINAL = "OffsetTimeOriginal"

    /** When [source]'s image was taken and which way is up. One read. */
    fun metadata(
        source: PhotoSource,
        zone: ZoneId,
    ): PhotoMetadata {
        val exif = runCatching { source.open().use { ExifInterface(it) } }.getOrNull()
            ?: return PhotoMetadata(takenAt = null, orientation = ExifInterface.ORIENTATION_NORMAL)
        return PhotoMetadata(
            takenAt = exif.takenAt(zone),
            orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL),
        )
    }

    /**
     * When the image was taken, in epoch milliseconds, or null. Read in its recorded offset, or in [zone] if that is
     * missing or malformed.
     */
    private fun ExifInterface.takenAt(zone: ZoneId): Long? {
        val local = getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
            ?: getAttribute(ExifInterface.TAG_DATETIME)
            ?: return null
        val dateTime = try {
            LocalDateTime.parse(local.trim(), EXIF_DATE)
        } catch (_: DateTimeParseException) {
            return null
        }
        val offset = getAttribute(TAG_OFFSET_TIME_ORIGINAL)?.let {
            try {
                ZoneOffset.of(it.trim())
            } catch (_: DateTimeException) {
                null
            }
        }
        return dateTime.atZone(offset ?: zone).toInstant().toEpochMilli()
    }

    /**
     * Decodes [source], scales it, turns it upright and writes it to [out] as a JPEG.
     *
     * @throws IOException if the bytes cannot be read or are not an image.
     */
    fun encode(
        source: PhotoSource,
        out: OutputStream,
        orientation: Int,
    ) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        source.open().use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("not an image")

        val decoded = source.open().use { stream ->
            BitmapFactory.decodeStream(
                stream,
                null,
                BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight) },
            )
        } ?: throw IOException("not an image")

        val finished = decoded.fitted().oriented(orientation)
        try {
            if (!finished.compress(
                    Bitmap.CompressFormat.JPEG,
                    QUALITY,
                    out,
                )
            ) {
                throw IOException("could not encode the photo")
            }
        } finally {
            finished.recycle()
        }
    }

    /** The largest power of two that leaves the decoded image at least [MAX_EDGE] on its longer side, to limit memory. */
    internal fun sampleSize(
        width: Int,
        height: Int,
    ): Int {
        var sample = 1
        while (max(width, height) / (sample * 2) >= MAX_EDGE) sample *= 2
        return sample
    }

    private fun Bitmap.fitted(): Bitmap {
        val longest = max(width, height)
        if (longest <= MAX_EDGE) return this
        val scale = MAX_EDGE.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(this, (width * scale).roundToInt(), (height * scale).roundToInt(), true)
        if (scaled !== this) recycle()
        return scaled
    }

    private fun Bitmap.oriented(orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(QUARTER)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(HALF)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(THREE_QUARTERS)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> matrix.apply { postRotate(QUARTER) }.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_TRANSVERSE -> matrix.apply { postRotate(THREE_QUARTERS) }.postScale(-1f, 1f)
            else -> return this
        }
        val turned = Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
        if (turned !== this) recycle()
        return turned
    }

    private const val QUARTER = 90f
    private const val HALF = 180f
    private const val THREE_QUARTERS = 270f
}

internal data class PhotoMetadata(
    val takenAt: Long?,
    val orientation: Int,
)
