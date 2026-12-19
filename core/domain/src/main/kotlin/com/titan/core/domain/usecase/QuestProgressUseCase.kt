package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.Quests
import com.titan.core.domain.model.Quest
import com.titan.core.domain.model.QuestMetric
import com.titan.core.domain.model.QuestPeriod
import com.titan.core.domain.model.QuestProgress
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.ProgressionRepository
import com.titan.core.domain.repository.QuestRepository
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Every quest with how far along it is, for the periods they are currently in. */
class QuestProgressUseCase(
    private val progressionRepository: ProgressionRepository,
    private val personalRecordRepository: PersonalRecordRepository,
    private val questRepository: QuestRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val catalogue: List<Quest> = Quests.ALL,
) {

    /** The board, in [catalogue] order, recomputed whenever any figure behind it moves. */
    operator fun invoke(): Flow<List<QuestProgress>> = at(today())

    /** The same board, for the periods [date] falls in. */
    fun at(date: LocalDate): Flow<List<QuestProgress>> {
        val perPeriod = catalogue.groupBy(Quest::period).map { (period, quests) ->
            progressFor(period = period, quests = quests, today = date)
        }

        if (perPeriod.isEmpty()) return flowOf(emptyList())

        return combine(perPeriod) { rows -> rows.flatMap { it } }
            .map { rows -> rows.sortedBy { row -> catalogue.indexOf(row.quest) } }
    }

    /** Every quest of one [period], sharing that period's three reads. */
    private fun progressFor(
        period: QuestPeriod,
        quests: List<Quest>,
        today: LocalDate,
    ): Flow<List<QuestProgress>> {
        val start = period.startOf(today)
        val days = start..period.endOf(today)

        return combine(
            sessionsIn(days),
            recordsIn(days),
            volumeIn(days),
            questRepository.observeCompletedIds(start),
        ) { sessions, records, volume, completed ->
            quests.map { quest ->
                QuestProgress(
                    quest = quest,
                    progress = when (quest.metric) {
                        QuestMetric.SESSIONS_FINISHED -> sessions.toLong()
                        QuestMetric.RECORDS_BROKEN -> records.toLong()
                        QuestMetric.VOLUME_MILLIGRAMS -> volume
                    },
                    isComplete = quest.id in completed,
                    periodStart = start,
                )
            }
        }
    }

    private fun sessionsIn(days: ClosedRange<LocalDate>): Flow<Int> = progressionRepository.countSessionsFinished(days)

    private fun recordsIn(days: ClosedRange<LocalDate>): Flow<Int> =
        personalRecordRepository
            .getRecordTally(days)
            .map { tally -> tally.records }

    /** The period's volume, in the milligram-reps the store sums and nothing else. */
    private fun volumeIn(days: ClosedRange<LocalDate>): Flow<Long> = progressionRepository.getVolume(days)

    /** Today, in UTC — the zone every period boundary in this app is cut in. */
    private fun today(): LocalDate = Instant.ofEpochMilli(clock.nowMillis()).atZone(ZoneOffset.UTC).toLocalDate()
}
