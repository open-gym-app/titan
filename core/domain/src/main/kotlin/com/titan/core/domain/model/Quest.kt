package com.titan.core.domain.model

import com.titan.core.domain.stats.TrainingWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * A time-boxed goal that recurs: train four times this week, break a record this month.
 *
 * @property id the stable id, used as the string-resource key and as half of the completion record's identity.
 * @property metric what is counted, and in what unit — a plain count for two of them and milligrams for the third.
 * @property target how much of [metric], in [metric]'s own unit, completes the quest.
 * @property period how often it resets.
 * @property xpReward what completing it pays, once per period.
 */
data class Quest(
    val id: String,
    val metric: QuestMetric,
    val target: Long,
    val period: QuestPeriod,
    val xpReward: Int,
) {

    init {
        require(target >= 1) { "a quest target must be at least 1, was $target for $id" }
        require(xpReward >= 0) { "a quest reward cannot be negative, was $xpReward for $id" }
    }

    /** Whether [progress], in [metric]'s unit, has finished this quest. */
    fun isMetBy(progress: Long): Boolean = progress >= target
}

/** What a quest counts, and the unit [Quest.target] and `QuestProgress.progress` are in. */
enum class QuestMetric {

    /** Sessions finished in the period. */
    SESSIONS_FINISHED,

    /** Personal records broken in the period, across every exercise and kind. */
    RECORDS_BROKEN,

    /**
     * Volume lifted in the period, in the milligrams every weight in this app is stored in. Milligrams keep the choice
     * where [UnitSystem] says it belongs — `:core:ui`'s `formatVolume`, which every other volume on every other screen
     * already goes through.
     */
    VOLUME_MILLIGRAMS,
}

/** How often a quest resets, and where its boundary falls. */
enum class QuestPeriod {

    /** Monday to Sunday, the week `TrainingWeek` already defines for every other aggregate. */
    WEEKLY {
        override fun startOf(date: LocalDate): LocalDate = TrainingWeek.startOf(date)

        override fun endOf(date: LocalDate): LocalDate = startOf(date).plusDays(TrainingWeek.DAYS - 1)
    },

    /** The calendar month, first to last. */
    MONTHLY {
        override fun startOf(date: LocalDate): LocalDate = date.withDayOfMonth(1)

        override fun endOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.lastDayOfMonth())
    },
    ;

    /** The first day of the period [date] falls in. */
    abstract fun startOf(date: LocalDate): LocalDate

    /** The last day of it, inclusive. */
    abstract fun endOf(date: LocalDate): LocalDate

    /** The whole period [date] falls in, as the inclusive day range every aggregate read takes. */
    fun rangeOf(date: LocalDate): ClosedRange<LocalDate> = startOf(date)..endOf(date)
}
