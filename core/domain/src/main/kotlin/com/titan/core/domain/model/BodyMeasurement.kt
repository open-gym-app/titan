package com.titan.core.domain.model

import kotlinx.serialization.Serializable

/**
 * One dated entry of what the user measured about their body. Converting to kilograms, pounds, centimetres or inches is
 * the UI's job.
 */
@Serializable
data class BodyMeasurement(
    val id: Long = 0,

    /** Body weight in milligrams. */
    val weight: Long? = null,

    /** Neck circumference in millimetres. */
    val neck: Int? = null,

    /** Shoulder circumference in millimetres, taken around both shoulders at their widest. */
    val shoulders: Int? = null,

    /** Chest circumference in millimetres. */
    val chest: Int? = null,

    /** Waist circumference in millimetres. */
    val waist: Int? = null,

    /** Hip circumference in millimetres, at the widest point of the glutes. */
    val hips: Int? = null,

    /** Upper-arm circumference in millimetres. */
    val arm: Int? = null,

    /** Forearm circumference in millimetres. */
    val forearm: Int? = null,

    /** Thigh circumference in millimetres. */
    val thigh: Int? = null,

    /** Calf circumference in millimetres. */
    val calf: Int? = null,

    /** Body fat in tenths of a percent — `155` is 15.5%. */
    val bodyFat: Int? = null,

    /** Whatever the user wrote about the entry. */
    val notes: String? = null,

    val createdAt: Long,
    val updatedAt: Long,

    /** Whether this entry was imported from another app's Health Connect records. */
    val fromHealthConnect: Boolean = false,
) {

    /**
     * Lean mass in milligrams, truncated, or null when either [weight] or [bodyFat] is missing.
     *
     * Proof: `figures/lean-mass-is-exact`.
     */
    val leanMass: Long?
        get() {
            val weight = weight ?: return null
            val bodyFat = bodyFat?.takeIf { it in 0..BODY_FAT_WHOLE } ?: return null
            val lean = BODY_FAT_WHOLE - bodyFat
            return weight / BODY_FAT_WHOLE * lean + weight % BODY_FAT_WHOLE * lean / BODY_FAT_WHOLE
        }

    /** Whether this entry records no measurement at all. */
    val isEmpty: Boolean
        get() = weight == null && bodyFat == null && circumferences.values.all { it == null }

    /**
     * Every circumference by its field name, from the neck down, for the checks that treat them alike — [isEmpty] and
     * `BodyMeasurementValidator`'s bounds.
     */
    val circumferences: Map<String, Int?>
        get() = linkedMapOf(
            "neck" to neck,
            "shoulders" to shoulders,
            "chest" to chest,
            "waist" to waist,
            "hips" to hips,
            "arm" to arm,
            "forearm" to forearm,
            "thigh" to thigh,
            "calf" to calf,
        )

    companion object {

        /** 100%, in [bodyFat]'s tenths of a percent. */
        const val BODY_FAT_WHOLE = 1_000L
    }
}
