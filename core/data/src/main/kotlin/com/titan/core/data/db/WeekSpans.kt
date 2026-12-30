package com.titan.core.data.db

/**
 * The spans of weeks `exercise_span` holds: single weeks, then blocks of 16 and of 256, each aligned to its own length.
 * Weeks open on Monday, UTC, and are numbered from the one that holds 1970-01-01.
 */
object WeekSpans {

    /** The weeks the rollup holds are `FIRST_WEEK until END_WEEK`: week 0 opens before 1970, the last closes in 2284. */
    const val FIRST_WEEK = 1L
    const val END_WEEK = 16_384L

    const val WEEK_MILLIS = 604_800_000L

    /** From the start of week 0, a Monday, to 1970-01-01, a Thursday. */
    const val EPOCH_OFFSET_MILLIS = 259_200_000L

    const val FIRST_MILLIS = FIRST_WEEK * WEEK_MILLIS - EPOCH_OFFSET_MILLIS
    const val END_MILLIS = END_WEEK * WEEK_MILLIS - EPOCH_OFFSET_MILLIS

    /** How many spans of one level make one of the next. */
    const val RADIX = 16L

    /** What a level's first span is numbered above the first of the level below. */
    const val LEVEL_STRIDE = 65_536L

    private const val TOP_LEVEL = 2
    const val TOP_FIRST = TOP_LEVEL * LEVEL_STRIDE
    const val TOP_END = TOP_FIRST + END_WEEK / (RADIX * RADIX)

    /**
     * The fewest spans that hold every week of `[from, until)` once and no other week.
     *
     * Proof: `stats/spans-tile-the-weeks`.
     */
    fun cover(
        from: Long,
        until: Long,
    ): List<Long> =
        buildList {
            var start = from
            var end = until
            for (level in 0 until TOP_LEVEL) {
                while (start < end && start % RADIX != 0L) add(level * LEVEL_STRIDE + start++)
                while (start < end && end % RADIX != 0L) add(level * LEVEL_STRIDE + --end)
                start /= RADIX
                end /= RADIX
            }
            for (block in start until end) add(TOP_FIRST + block)
        }
}

/**
 * A range of days cut where the rollup can answer: the whole weeks it holds, and the milliseconds left before and after
 * them, which only the sessions themselves can.
 *
 * Proof: `stats/spans-tile-the-weeks`.
 */
data class RollupRange(
    val headFrom: Long,
    val headUntil: Long,
    val weekFrom: Long,
    val weekUntil: Long,
    val tailFrom: Long,
    val tailUntil: Long,
) {

    /** [weekFrom] until [weekUntil], as spans. */
    val spans: List<Long> get() = WeekSpans.cover(weekFrom, weekUntil)

    companion object {

        private const val DAY_MILLIS = 86_400_000L
        private const val DAYS = 7L
        private const val EPOCH_OFFSET_DAYS = 3L

        /** The days `[startEpochDay, endEpochDayExclusive)`. */
        fun of(
            startEpochDay: Long,
            endEpochDayExclusive: Long,
        ): RollupRange {
            val from = startEpochDay.toMillis()
            val until = endEpochDayExclusive.toMillis()
            val firstWeek = Math.floorDiv(startEpochDay.coerceIn(CUT) + EPOCH_OFFSET_DAYS + DAYS - 1, DAYS)
                .coerceIn(WeekSpans.FIRST_WEEK, WeekSpans.END_WEEK)
            val endWeek = Math.floorDiv(endEpochDayExclusive.coerceIn(CUT) + EPOCH_OFFSET_DAYS, DAYS)
                .coerceIn(WeekSpans.FIRST_WEEK, WeekSpans.END_WEEK)
            if (firstWeek >= endWeek) {
                return RollupRange(from, until, firstWeek, firstWeek, until, until)
            }
            return RollupRange(
                headFrom = from,
                headUntil = firstWeek * WeekSpans.WEEK_MILLIS - WeekSpans.EPOCH_OFFSET_MILLIS,
                weekFrom = firstWeek,
                weekUntil = endWeek,
                tailFrom = endWeek * WeekSpans.WEEK_MILLIS - WeekSpans.EPOCH_OFFSET_MILLIS,
                tailUntil = until,
            )
        }

        /** Every day, in milliseconds that do not overflow. */
        private val CUT = Long.MIN_VALUE / DAY_MILLIS..Long.MAX_VALUE / DAY_MILLIS

        private fun Long.toMillis(): Long = coerceIn(CUT) * DAY_MILLIS
    }
}
