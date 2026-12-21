package com.titan.core.domain.gamification

import com.titan.core.domain.model.MILLIGRAMS_PER_KILOGRAM
import com.titan.core.domain.model.Quest
import com.titan.core.domain.model.QuestMetric
import com.titan.core.domain.model.QuestPeriod

/** The quests this build ships, and the only place their targets and prices are written down. */
object Quests {

    // Weekly

    /** Train three times this week: the rung a consistent week clears. */
    val WEEKLY_SESSIONS = Quest(
        id = "weekly_sessions",
        metric = QuestMetric.SESSIONS_FINISHED,
        target = 3,
        period = QuestPeriod.WEEKLY,
        xpReward = 60,
    )

    /** Train five times this week: the rung a strong one clears. */
    val WEEKLY_SESSIONS_PLUS = Quest(
        id = "weekly_sessions_plus",
        metric = QuestMetric.SESSIONS_FINISHED,
        target = 5,
        period = QuestPeriod.WEEKLY,
        xpReward = 100,
    )

    /** Break one record this week. */
    val WEEKLY_RECORD = Quest(
        id = "weekly_record",
        metric = QuestMetric.RECORDS_BROKEN,
        target = 1,
        period = QuestPeriod.WEEKLY,
        xpReward = 80,
    )

    /** Move twenty tonnes this week. */
    val WEEKLY_VOLUME = Quest(
        id = "weekly_volume",
        metric = QuestMetric.VOLUME_MILLIGRAMS,
        target = kilograms(20_000),
        period = QuestPeriod.WEEKLY,
        xpReward = 70,
    )

    // Monthly

    /** Twelve sessions in the month: three a week, held for four weeks. */
    val MONTHLY_SESSIONS = Quest(
        id = "monthly_sessions",
        metric = QuestMetric.SESSIONS_FINISHED,
        target = 12,
        period = QuestPeriod.MONTHLY,
        xpReward = 250,
    )

    /** Five records in the month, across any exercises and any kinds. */
    val MONTHLY_RECORDS = Quest(
        id = "monthly_records",
        metric = QuestMetric.RECORDS_BROKEN,
        target = 5,
        period = QuestPeriod.MONTHLY,
        xpReward = 300,
    )

    /** Eighty tonnes in the month. */
    val MONTHLY_VOLUME = Quest(
        id = "monthly_volume",
        metric = QuestMetric.VOLUME_MILLIGRAMS,
        target = kilograms(80_000),
        period = QuestPeriod.MONTHLY,
        xpReward = 280,
    )

    /** Every quest this build knows about, weekly before monthly and cheapest rung of a ladder first. */
    val ALL: List<Quest> = listOf(
        WEEKLY_SESSIONS,
        WEEKLY_SESSIONS_PLUS,
        WEEKLY_RECORD,
        WEEKLY_VOLUME,
        MONTHLY_SESSIONS,
        MONTHLY_RECORDS,
        MONTHLY_VOLUME,
    )
}

/** [count] kilograms, as the milligrams a [QuestMetric.VOLUME_MILLIGRAMS] target is stated in. */
private fun kilograms(count: Int): Long = count * MILLIGRAMS_PER_KILOGRAM.toLong()
