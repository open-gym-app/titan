package com.titan.feature.progression.stats

import androidx.annotation.StringRes
import com.titan.feature.progression.R
import java.time.LocalDate

/** The window every figure on the progression screens is read over. */
enum class StatsTimeframe(
    @param:StringRes val labelRes: Int,
    @param:StringRes val descriptionRes: Int,
    private val days: Long?,
) {
    WEEK(R.string.timeframe_week, R.string.timeframe_week_description, days = 7),
    MONTH(R.string.timeframe_month, R.string.timeframe_month_description, days = 30),
    QUARTER(R.string.timeframe_quarter, R.string.timeframe_quarter_description, days = 90),
    YEAR(R.string.timeframe_year, R.string.timeframe_year_description, days = 365),
    ALL(R.string.timeframe_all, R.string.timeframe_all_description, days = null),
    ;

    /**
     * The days this timeframe covers, ending [today] and both ends inclusive.
     *
     * @param firstTrainingDay when the user's history starts, for [ALL].
     */
    fun period(
        today: LocalDate,
        firstTrainingDay: LocalDate? = null,
    ): ClosedRange<LocalDate> {
        val start = when {
            days != null -> today.minusDays(days - 1)
            else -> firstTrainingDay?.coerceAtLeast(LocalDate.ofEpochDay(0))?.coerceAtMost(today) ?: today
        }
        return start..today
    }

    companion object {
        /** The window the screen opens on. */
        val DEFAULT = QUARTER
    }
}
