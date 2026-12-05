package com.titan.core.domain.model

/**
 * A workout's heart rate as a whole: the average and the highest over the session, in beats per
 * minute, as [WorkoutSession.heartRateAvg] and [WorkoutSession.heartRateMax] store them.
 *
 * Only ever measured — read from what a watch recorded in Health Connect — and never typed, so the
 * bounds are what makes a figure a heart rate at all rather than a judgement on it: from
 * [MIN_BPM], since zero beats is "not measured" and that is null, to [MAX_BPM], well past the
 * fastest rate a heart reaches in exercise. They are a set's bounds too
 * (`SetValidator.HEART_RATE_MIN_BPM` and `HEART_RATE_MAX_BPM`), so the two never disagree on what
 * a heart rate can be. And an average is never above the highest beat it averages.
 *
 * The bounds are checked when a figure is read ([of]) and again when a backup brings one back
 * (`BackupValidator`), where a value outside them is a file somebody else wrote.
 */
data class SessionHeartRate(
    val average: Int,
    val max: Int,
) {
    init {
        require(average in MIN_BPM..MAX_BPM && max in MIN_BPM..MAX_BPM) {
            "a heart rate must be within $MIN_BPM..$MAX_BPM bpm, was $average and $max"
        }
        require(average <= max) { "an average of $average bpm cannot exceed the highest, $max bpm" }
    }

    companion object {

        /** The lowest heart rate stored. Zero beats a minute was not measured; that is null. */
        const val MIN_BPM = 1

        /** The highest heart rate stored, 300 beats a minute — past any heart in exercise. */
        const val MAX_BPM = 300

        /**
         * The two figures a read handed over as one heart rate, or **null** when they cannot be one:
         * outside the bounds, or an average above the highest. Such a read is dropped whole rather
         * than kept in half: the two describe one span, and a maximum left beside an average that
         * was refused would pair figures that were never measured together.
         */
        fun of(
            averageBpm: Long,
            maxBpm: Long,
        ): SessionHeartRate? {
            val bounds = MIN_BPM.toLong()..MAX_BPM.toLong()
            if (averageBpm !in bounds || maxBpm !in bounds || averageBpm > maxBpm) return null
            return SessionHeartRate(average = averageBpm.toInt(), max = maxBpm.toInt())
        }
    }
}
