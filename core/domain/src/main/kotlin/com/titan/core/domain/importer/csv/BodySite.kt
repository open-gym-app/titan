package com.titan.core.domain.importer.csv

import com.titan.core.domain.model.BodyMeasurement
import kotlin.math.roundToInt

/** A body site Titan records the circumference of. */
internal enum class BodySite { NECK, SHOULDERS, CHEST, WAIST, HIPS, ARM, FOREARM, THIGH, CALF }

/** A measurement taken at [takenAt] with nothing recorded. */
internal fun emptyMeasurement(takenAt: Long) = BodyMeasurement(createdAt = takenAt, updatedAt = takenAt)

/** A measurement of [weight] milligrams, [bodyFat] percent and the circumferences in [millimetres]. */
internal fun bodyMeasurement(
    takenAt: Long,
    weight: Long?,
    bodyFat: Double?,
    millimetres: Map<BodySite, Long?>,
): BodyMeasurement {
    fun mm(site: BodySite): Int? = millimetres[site]?.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong())?.toInt()
    return emptyMeasurement(takenAt).copy(
        weight = weight,
        neck = mm(BodySite.NECK),
        shoulders = mm(BodySite.SHOULDERS),
        chest = mm(BodySite.CHEST),
        waist = mm(BodySite.WAIST),
        hips = mm(BodySite.HIPS),
        arm = mm(BodySite.ARM),
        forearm = mm(BodySite.FOREARM),
        thigh = mm(BodySite.THIGH),
        calf = mm(BodySite.CALF),
        bodyFat = bodyFat?.let { (it * BODY_FAT_SCALE).roundToInt() },
    )
}

/** Exports write body fat in percent (`15.5`); Titan stores tenths of one. */
private const val BODY_FAT_SCALE = 10
