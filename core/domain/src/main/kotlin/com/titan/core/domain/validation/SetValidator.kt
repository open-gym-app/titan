package com.titan.core.domain.validation

import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.model.WorkoutSet

/** Bounds and shape checks on a single logged set, run before it is persisted. A null field is not a bound violation. */
object SetValidator {

    /** A logged set records at least one rep; zero means the set was not performed. */
    const val REPS_MIN = 1

    /** Clears any conditioning or high-rep block; past this it is a typo, not a set. */
    const val REPS_MAX = 10_000

    /** Bodyweight movements are logged at 0. */
    const val WEIGHT_MIN_MG = 0L

    /** 10 tonnes, in milligrams. */
    const val WEIGHT_MAX_MG = 10_000_000_000L

    /** A set of zero seconds was not performed. */
    const val DURATION_MIN_SECONDS = 1L

    /** 10 days, in seconds. */
    const val DURATION_MAX_SECONDS = 864_000L

    /**
     * Zero is allowed: like a bodyweight [WEIGHT_MIN_MG], a present-but-zero magnitude is legal, while "no distance to
     * record" is expressed as null.
     */
    const val DISTANCE_MIN_CM = 0L

    /** 10,000 km, in centimeters. */
    const val DISTANCE_MAX_CM = 1_000_000_000L

    /** Rest is a duration. */
    const val REST_MIN_SECONDS = 0L

    /**
     * One day, in seconds: the longest rest the app's own rest setting allows ([UserPreferences.MAX_REST_DURATION]).
     * Past it is seconds read as minutes, or a timer left running overnight.
     */
    const val REST_MAX_SECONDS = 86_400L

    /** A heart rate of zero was not measured; "not measured" is null, as for [STEPS_MIN]. */
    const val HEART_RATE_MIN_BPM = 1

    /**
     * 300 beats per minute — well past the fastest rate a heart reaches in exercise, and under the stray digit (1450
     * for 145) this exists to catch.
     */
    const val HEART_RATE_MAX_BPM = 300

    /** The smallest elevation gain, in centimetres. */
    const val ELEVATION_GAIN_MIN_CM = 0L

    /** 50 km, in centimeters. */
    const val ELEVATION_GAIN_MAX_CM = 5_000_000L

    /** A count of zero steps was not walked; "not counted" is null. */
    const val STEPS_MIN = 1

    /** Ten million — a multi-day walk, an order of magnitude past a day's steps. */
    const val STEPS_MAX = 10_000_000

    private const val MG_PER_KG = 1_000_000L
    private const val CM_PER_KM = 100_000L
    private const val SECONDS_PER_DAY = 86_400L

    /**
     * Checks [set] against every rule, reporting all violations in one [ValidationResult.Invalid]. Pass null (the
     * default) when the caller has not loaded the exercise and only wants the bounds checked; the numeric rules are
     * identical either way.
     */
    fun validate(
        set: WorkoutSet,
        exerciseType: ExerciseType? = null,
    ): ValidationResult {
        val violations = set.boundViolations() + set.cardioViolations() + set.heartRateViolations() +
            set.shapeViolations(exerciseType)

        return if (violations.isEmpty()) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid(violations.joinToString("; "))
        }
    }

    /** Range checks on whichever dimensions this set actually carries. */
    private fun WorkoutSet.boundViolations(): List<String> =
        buildList {
            reps?.let { value ->
                if (value !in REPS_MIN..REPS_MAX) {
                    add("reps must be within $REPS_MIN..$REPS_MAX, was $value")
                }
            }
            weight?.let { value ->
                if (value !in WEIGHT_MIN_MG..WEIGHT_MAX_MG) {
                    add(
                        "weight must be within ${WEIGHT_MIN_MG / MG_PER_KG} kg.." +
                            "${WEIGHT_MAX_MG / MG_PER_KG} kg " +
                            "($WEIGHT_MIN_MG..$WEIGHT_MAX_MG mg), was $value mg",
                    )
                }
            }
            duration?.let { value ->
                if (value !in DURATION_MIN_SECONDS..DURATION_MAX_SECONDS) {
                    add(
                        "duration must be within $DURATION_MIN_SECONDS s.." +
                            "${DURATION_MAX_SECONDS / SECONDS_PER_DAY} days " +
                            "($DURATION_MIN_SECONDS..$DURATION_MAX_SECONDS s), was $value s",
                    )
                }
            }
            distance?.let { value ->
                if (value !in DISTANCE_MIN_CM..DISTANCE_MAX_CM) {
                    add(
                        "distance must be within ${DISTANCE_MIN_CM / CM_PER_KM} km.." +
                            "${DISTANCE_MAX_CM / CM_PER_KM} km " +
                            "($DISTANCE_MIN_CM..$DISTANCE_MAX_CM cm), was $value cm",
                    )
                }
            }
            restAfter?.let { value ->
                if (value !in REST_MIN_SECONDS..REST_MAX_SECONDS) {
                    add(
                        "restAfter must be within $REST_MIN_SECONDS s..${REST_MAX_SECONDS / SECONDS_PER_DAY} day " +
                            "($REST_MIN_SECONDS..$REST_MAX_SECONDS s), was $value s",
                    )
                }
            }
        }

    /** Range checks on the climb and the steps. */
    private fun WorkoutSet.cardioViolations(): List<String> =
        buildList {
            elevationGain?.let { value ->
                if (value !in ELEVATION_GAIN_MIN_CM..ELEVATION_GAIN_MAX_CM) {
                    add(
                        "elevationGain must be within ${ELEVATION_GAIN_MIN_CM / CM_PER_KM} km.." +
                            "${ELEVATION_GAIN_MAX_CM / CM_PER_KM} km " +
                            "($ELEVATION_GAIN_MIN_CM..$ELEVATION_GAIN_MAX_CM cm), was $value cm",
                    )
                }
            }
            steps?.let { value ->
                if (value !in STEPS_MIN..STEPS_MAX) {
                    add("steps must be within $STEPS_MIN..$STEPS_MAX, was $value")
                }
            }
        }

    /**
     * Range checks on the average and the highest heart rate, which a set from a watch or another app may carry
     * whatever it was.
     */
    private fun WorkoutSet.heartRateViolations(): List<String> =
        listOfNotNull(
            heartRateAvg.outsideHeartRates("heartRateAvg"),
            heartRateMax.outsideHeartRates("heartRateMax"),
        )

    private fun Int?.outsideHeartRates(field: String): String? =
        this?.takeIf { it !in HEART_RATE_MIN_BPM..HEART_RATE_MAX_BPM }?.let { value ->
            "$field must be within $HEART_RATE_MIN_BPM..$HEART_RATE_MAX_BPM bpm, was $value bpm"
        }

    /** Which dimension a completed set of [exerciseType] has to record. */
    fun requiredDimension(exerciseType: ExerciseType): SetDimension =
        when (exerciseType) {
            ExerciseType.STRENGTH -> SetDimension.REPS
            ExerciseType.ENDURANCE, ExerciseType.ISOMETRIC -> SetDimension.DURATION
        }

    /** The dimension the logging mode is built around must be present once the set is performed. */
    private fun WorkoutSet.shapeViolations(exerciseType: ExerciseType?): List<String> {
        if (exerciseType == null || !isCompleted) return emptyList()

        val missing = when (requiredDimension(exerciseType)) {
            SetDimension.REPS -> "reps".takeIf { reps == null }
            SetDimension.DURATION -> "a duration".takeIf { duration == null }
        }
        return listOfNotNull(missing?.let { "a completed ${exerciseType.name} set must record $it" })
    }
}
