package com.titan.core.ui.format

import android.icu.util.Measure
import android.icu.util.MeasureUnit
import com.titan.core.domain.model.ExerciseType
import kotlin.math.absoluteValue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Durations, as a clock reads them. Minutes and seconds, and an hours field only if there is one to show. */

private const val SECONDS_PER_MINUTE = 60
private const val MINUTES_PER_HOUR = 60
private const val SECONDS_PER_HOUR = SECONDS_PER_MINUTE * MINUTES_PER_HOUR

/** `M:SS`, or `H:MM:SS` once there is an hour to show: `2:00`, `0:45`, `1:05:30`. */
fun Duration.formatAsClock(): String =
    with(ClockFields(this)) {
        if (hours > 0) {
            String.format(formattingLocale(), "%s%d:%02d:%02d", sign, hours, minutes, seconds)
        } else {
            String.format(formattingLocale(), "%s%d:%02d", sign, minutes, seconds)
        }
    }

/** `H:MM:SS`, always, however short: `0:00:07`, `0:52:14`, `2:03:00`. */
fun Duration.formatAsElapsed(): String =
    with(ClockFields(this)) {
        String.format(formattingLocale(), "%s%d:%02d:%02d", sign, hours, minutes, seconds)
    }

/** How long something is expected to take: `~55m`, `~1h 5m`, `~5m`. */
fun Duration.formatAsEstimate(): String = APPROXIMATELY + formatWholeMinutes(roundedEstimateMinutes())

/** How long something took: `52m`, `1h 5m`, `0m`. */
fun Duration.formatAsLength(): String = formatWholeMinutes(inWholeMinutes.coerceAtLeast(0))

/** How long something took in total, over a period: `32h`, `48m`, `0m`. */
fun Duration.formatAsTotal(): String {
    val minutes = inWholeMinutes.coerceAtLeast(0)

    return if (minutes >= MINUTES_PER_HOUR) {
        formatDurationMeasures(Measure(minutes / MINUTES_PER_HOUR, MeasureUnit.HOUR))
    } else {
        formatDurationMeasures(Measure(minutes, MeasureUnit.MINUTE))
    }
}

/**
 * This duration in whole minutes, snapped to [ESTIMATE_STEP_MINUTES] and floored at one step for anything that is not
 * zero.
 */
private fun Duration.roundedEstimateMinutes(): Long {
    val seconds = inWholeSeconds
    if (seconds <= 0) return 0

    val step = ESTIMATE_STEP_MINUTES * SECONDS_PER_MINUTE
    val rounded = (seconds + step / 2) / step * ESTIMATE_STEP_MINUTES
    return rounded.coerceAtLeast(ESTIMATE_STEP_MINUTES.toLong())
}

/** The step an estimate is rounded to, in minutes. */
private const val ESTIMATE_STEP_MINUTES = 5

/** [minutes] as hours and minutes, or as minutes alone when there is not an hour in it. */
private fun formatWholeMinutes(minutes: Long): String =
    if (minutes >= MINUTES_PER_HOUR) {
        formatDurationMeasures(
            Measure(minutes / MINUTES_PER_HOUR, MeasureUnit.HOUR),
            Measure(minutes % MINUTES_PER_HOUR, MeasureUnit.MINUTE),
        )
    } else {
        formatDurationMeasures(Measure(minutes, MeasureUnit.MINUTE))
    }

/** The one glyph on an estimate that is not CLDR's. */
private const val APPROXIMATELY = "~"

/** A duration split into the fields a clock shows, magnitude and sign kept apart. */
private class ClockFields(duration: Duration) {
    private val totalSeconds = duration.inWholeSeconds.absoluteValue

    /** Prefixed to the whole reading, never to one field. */
    val sign = if (duration.isNegative()) "-" else ""

    val seconds = totalSeconds % SECONDS_PER_MINUTE
    val minutes = (totalSeconds / SECONDS_PER_MINUTE) % MINUTES_PER_HOUR
    val hours = totalSeconds / SECONDS_PER_HOUR
}

/**
 * What a bare number typed into a time field counts — `45` in a plank's field is forty-five seconds, and `30` in a
 * run's is half an hour.
 */
enum class BareClockNumber(internal val seconds: Long) {
    SECONDS(seconds = 1),
    MINUTES(seconds = SECONDS_PER_MINUTE.toLong()),
}

/** A typed time back into whole seconds, or null when [text] is not a time. */
fun parseClockSeconds(
    text: String,
    bareNumber: BareClockNumber = BareClockNumber.SECONDS,
): Long? {
    val fields = text.trim().split(':', '.', ',')
    if (fields.any { !it.isClockDigits() }) return null

    if (fields.size > MAX_CLOCK_FIELDS) return null

    val numbers = fields.map { field -> field.fold(0L) { total, digit -> total * DECIMAL + digit.digitToInt() } }
    val trailing = fields.drop(1)
    if (trailing.any { it.length != 2 } || numbers.drop(1).any { it >= SECONDS_PER_MINUTE }) return null

    return if (numbers.size == 1) {
        numbers.single() * bareNumber.seconds
    } else {
        numbers.fold(0L) { total, field -> total * SECONDS_PER_MINUTE + field }
    }
}

/** [seconds] as the text a time field holds: `1:30`, `27:14`, `1:05:30`. */
fun formatClockValue(seconds: Long): String = seconds.seconds.formatAsClock()

/**
 * Whether this is one field of a typed time: at least one digit, nothing else, and few enough of them that the
 * arithmetic above cannot overflow. Nine digits is thirty years of seconds, which `SetValidator` refuses by name long
 * before.
 */
private fun String.isClockDigits(): Boolean = length in 1..MAX_CLOCK_FIELD_DIGITS && all(Char::isDigit)

private const val MAX_CLOCK_FIELD_DIGITS = 9

/** Hours, minutes and seconds: the most fields a typed time has. */
private const val MAX_CLOCK_FIELDS = 3
private const val DECIMAL = 10L

/**
 * What a bare number in the time field of an exercise logged this way counts. Minutes for an endurance effort, seconds
 * for anything else: a hold, and an exercise deleted from the library, whose time field is a stopwatch's at most.
 */
val ExerciseType?.bareClockNumber: BareClockNumber
    get() = if (this == ExerciseType.ENDURANCE) BareClockNumber.MINUTES else BareClockNumber.SECONDS
