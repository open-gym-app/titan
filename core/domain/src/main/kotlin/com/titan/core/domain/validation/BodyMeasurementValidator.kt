package com.titan.core.domain.validation

import com.titan.core.domain.model.BodyMeasurement

/**
 * Bounds and shape checks on a body measurement entry, run before it is persisted. Every bound is expressed in the
 * canonical storage units: weight in milligrams, circumferences in millimetres, body fat in tenths of a percent.
 */
object BodyMeasurementValidator {

    /** A weight of zero was not measured; "not measured" is null. */
    const val WEIGHT_MIN_MG = 1L

    /** 1 tonne, in milligrams. */
    const val WEIGHT_MAX_MG = 1_000_000_000L

    /** A circumference of zero was not measured. */
    const val CIRCUMFERENCE_MIN_MM = 1

    /** 5 metres, in millimetres. */
    const val CIRCUMFERENCE_MAX_MM = 5_000

    /** Body fat of zero was not measured, in tenths of a percent. */
    const val BODY_FAT_MIN = 1

    /** 100%, in tenths of a percent. */
    const val BODY_FAT_MAX = 1_000

    private const val MG_PER_KG = 1_000_000L
    private const val MM_PER_M = 1_000
    private const val TENTHS_PER_PERCENT = 10

    /**
     * Checks [measurement] against every rule, reporting all violations in one [ValidationResult.Invalid]. A null field
     * is never a violation: every measurement is independently optional, and logging weight alone is the common case.
     */
    fun validate(measurement: BodyMeasurement): ValidationResult {
        val violations = measurement.boundViolations() + measurement.shapeViolations()

        return if (violations.isEmpty()) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid(violations.joinToString("; "))
        }
    }

    /** Range checks on whichever figures this entry actually carries. */
    private fun BodyMeasurement.boundViolations(): List<String> =
        buildList {
            weight?.let { value ->
                if (value !in WEIGHT_MIN_MG..WEIGHT_MAX_MG) {
                    add(
                        "weight must be within $WEIGHT_MIN_MG mg..${WEIGHT_MAX_MG / MG_PER_KG} kg " +
                            "($WEIGHT_MIN_MG..$WEIGHT_MAX_MG mg), was $value mg",
                    )
                }
            }
            circumferences.forEach { (field, value) -> circumferenceViolation(field, value)?.let(::add) }
            bodyFat?.let { value ->
                if (value !in BODY_FAT_MIN..BODY_FAT_MAX) {
                    add(
                        "bodyFat must be within ${asPercent(BODY_FAT_MIN)}%.." +
                            "${asPercent(BODY_FAT_MAX)}% " +
                            "($BODY_FAT_MIN..$BODY_FAT_MAX tenths of a percent), was $value",
                    )
                }
            }
        }

    /** Tenths of a percent as the percentage a user typed — `1` is `0.1`, not `0`. */
    private fun asPercent(tenths: Int): String = "${tenths / TENTHS_PER_PERCENT}.${tenths % TENTHS_PER_PERCENT}"

    private fun circumferenceViolation(
        field: String,
        value: Int?,
    ): String? =
        value?.takeIf { it !in CIRCUMFERENCE_MIN_MM..CIRCUMFERENCE_MAX_MM }?.let {
            "$field must be within $CIRCUMFERENCE_MIN_MM mm..${CIRCUMFERENCE_MAX_MM / MM_PER_M} m " +
                "($CIRCUMFERENCE_MIN_MM..$CIRCUMFERENCE_MAX_MM mm), was $it mm"
        }

    /** Refuses an entry that records nothing. */
    private fun BodyMeasurement.shapeViolations(): List<String> =
        if (isEmpty) listOf("an entry must record at least one measurement") else emptyList()
}
