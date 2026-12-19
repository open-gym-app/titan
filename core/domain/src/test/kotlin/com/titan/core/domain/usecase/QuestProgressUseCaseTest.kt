package com.titan.core.domain.usecase

import com.titan.core.domain.fake.FakePersonalRecordRepository
import com.titan.core.domain.fake.FakeProgressionRepository
import com.titan.core.domain.fake.FakeQuestRepository
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.Quest
import com.titan.core.domain.model.QuestMetric
import com.titan.core.domain.model.QuestPeriod
import com.titan.core.domain.model.QuestProgress
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.Month
import java.util.TimeZone

/** The board: which figures each metric reads, over which range, and where completion comes from. */
class QuestProgressUseCaseTest {

    @Test
    fun `sessions count the workouts finished in the period`() =
        runTest {
            val rig = Rig(catalogue = listOf(THREE_SESSIONS))
            rig.progression.setSessionsOn(WEDNESDAY, 2)

            assertEquals(2L, rig.board().single().progress)
        }

    @Test
    fun `two sessions on one day count twice`() =
        runTest {
            val rig = Rig(catalogue = listOf(THREE_SESSIONS))
            rig.progression.setSessionsOn(WEDNESDAY, 2)
            rig.progression.setSessionsOn(WEDNESDAY, 1)

            assertEquals(3L, rig.board().single().progress)
            assertTrue(rig.board().single().quest.isMetBy(rig.board().single().progress))
        }

    @Test
    fun `records count every record broken in the period`() =
        runTest {
            val rig = Rig(catalogue = listOf(ONE_RECORD))
            rig.records.seedRecord(WEDNESDAY)
            rig.records.seedRecord(WEDNESDAY)

            assertEquals(2L, rig.board().single().progress)
        }

    @Test
    fun `volume is reported in the milligrams it is stored in, undivided`() =
        runTest {
            val rig = Rig(catalogue = listOf(TWENTY_TONNES))
            rig.progression.setVolumeOn(WEDNESDAY, KILOGRAM * 20_000)

            val row = rig.board().single()
            assertEquals(KILOGRAM * 20_000, row.progress)
            assertTrue(row.quest.isMetBy(row.progress))
        }

    @Test
    fun `a part of a kilogram short does not finish a quest early`() =
        runTest {
            val rig = Rig(catalogue = listOf(TWENTY_TONNES))
            rig.progression.setVolumeOn(WEDNESDAY, KILOGRAM * 20_000 - 400_000L)

            val row = rig.board().single()
            assertFalse(row.quest.isMetBy(row.progress))
        }

    @Test
    fun `a quest reads its own metric and no other`() =
        runTest {
            val rig = Rig(catalogue = listOf(ONE_RECORD))
            rig.progression.setSessionsOn(WEDNESDAY, 40)
            rig.progression.setVolumeOn(WEDNESDAY, KILOGRAM * 900_000)

            assertEquals(0L, rig.board().single().progress)
        }

    @Test
    fun `a weekly quest ignores training from the week before`() =
        runTest {
            val rig = Rig(catalogue = listOf(THREE_SESSIONS))
            rig.progression.setSessionsOn(WEDNESDAY.minusWeeks(1), 5)
            rig.progression.setSessionsOn(WEDNESDAY, 1)

            assertEquals(1L, rig.board().single().progress)
        }

    @Test
    fun `a weekly quest counts its own Monday and its own Sunday`() =
        runTest {
            val rig = Rig(catalogue = listOf(THREE_SESSIONS))
            val week = QuestPeriod.WEEKLY.rangeOf(WEDNESDAY)
            rig.progression.setSessionsOn(week.start, 1)
            rig.progression.setSessionsOn(week.endInclusive, 1)
            rig.progression.setSessionsOn(week.start.minusDays(1), 9)
            rig.progression.setSessionsOn(week.endInclusive.plusDays(1), 9)

            assertEquals(2L, rig.board().single().progress)
        }

    @Test
    fun `a monthly quest counts the whole month even though it is not whole weeks`() =
        runTest {
            val rig = Rig(catalogue = listOf(TWELVE_SESSIONS), today = LocalDate.of(2025, Month.SEPTEMBER, 17))
            rig.progression.setSessionsOn(LocalDate.of(2025, Month.SEPTEMBER, 1), 1)
            rig.progression.setSessionsOn(LocalDate.of(2025, Month.SEPTEMBER, 30), 1)
            rig.progression.setSessionsOn(LocalDate.of(2025, Month.OCTOBER, 1), 9)
            rig.progression.setSessionsOn(LocalDate.of(2025, Month.AUGUST, 31), 9)

            assertEquals(2L, rig.board().single().progress)
        }

    @Test
    fun `the range asked for is the period, not a snapped set of weeks`() =
        runTest {
            val rig = Rig(catalogue = listOf(TWELVE_SESSIONS), today = LocalDate.of(2025, Month.SEPTEMBER, 17))
            rig.board()

            assertTrue(
                "the month was not read over its own bounds: ${rig.progression.requestedRanges}",
                rig.progression.requestedRanges.any {
                    it.start == LocalDate.of(2025, Month.SEPTEMBER, 1) &&
                        it.endInclusive == LocalDate.of(2025, Month.SEPTEMBER, 30)
                },
            )
        }

    @Test
    fun `quests of one period share their reads`() =
        runTest {
            val rig = Rig(catalogue = listOf(THREE_SESSIONS, FIVE_SESSIONS, TWENTY_TONNES))
            rig.board()

            assertEquals(2, rig.progression.requestedRanges.size)
        }

    @Test
    fun `the period is the same whatever time zone the device is in`() =
        runTest {
            val original = TimeZone.getDefault()
            try {
                val seen = listOf("Asia/Tokyo", "America/Los_Angeles", "UTC", "Pacific/Kiritimati").map { zone ->
                    TimeZone.setDefault(TimeZone.getTimeZone(zone))
                    val rig = Rig(catalogue = listOf(THREE_SESSIONS), nowMillis = SUNDAY_LATE_UTC)
                    rig.board().single().periodStart
                }

                assertEquals("the week moved with the device's zone", 1, seen.toSet().size)
                assertEquals(LocalDate.of(2025, Month.SEPTEMBER, 1), seen.first())
            } finally {
                TimeZone.setDefault(original)
            }
        }

    @Test
    fun `a quest already banked stays complete after the training behind it is deleted`() =
        runTest {
            val rig = Rig(catalogue = listOf(THREE_SESSIONS))
            rig.quests.seedCompleted(THREE_SESSIONS.id, QuestPeriod.WEEKLY.startOf(WEDNESDAY))
            rig.progression.setSessionsOn(WEDNESDAY, 1)

            val row = rig.board().single()
            assertEquals(1L, row.progress)
            assertTrue(row.isComplete)
            assertEquals(1f, row.fraction, 0f)
        }

    @Test
    fun `meeting the target does not by itself make a quest complete`() =
        runTest {
            val rig = Rig(catalogue = listOf(THREE_SESSIONS))
            rig.progression.setSessionsOn(WEDNESDAY, 5)

            assertFalse(rig.board().single().isComplete)
        }

    @Test
    fun `a completion in another period does not complete this one`() =
        runTest {
            val rig = Rig(catalogue = listOf(THREE_SESSIONS))
            rig.quests.seedCompleted(THREE_SESSIONS.id, QuestPeriod.WEEKLY.startOf(WEDNESDAY.minusWeeks(1)))

            assertFalse(rig.board().single().isComplete)
        }

    @Test
    fun `the board comes back in catalogue order across both cadences`() =
        runTest {
            val catalogue = listOf(THREE_SESSIONS, FIVE_SESSIONS, TWELVE_SESSIONS, ONE_RECORD)
            val rig = Rig(catalogue = catalogue)

            assertEquals(catalogue, rig.board().map(QuestProgress::quest))
        }

    @Test
    fun `an empty catalogue is an empty board rather than one that never loads`() =
        runTest {
            assertEquals(emptyList<QuestProgress>(), Rig(catalogue = emptyList()).board())
        }

    @Test
    fun `a quest overshot fills its bar rather than overflowing it`() =
        runTest {
            val rig = Rig(catalogue = listOf(THREE_SESSIONS))
            rig.progression.setSessionsOn(WEDNESDAY, 9)

            val row = rig.board().single()
            assertEquals(9L, row.progress)
            assertEquals(1f, row.fraction, 0f)
        }

    private class Rig(
        val catalogue: List<Quest>,
        today: LocalDate = WEDNESDAY,
        nowMillis: Long = today.toEpochDay() * MILLIS_PER_DAY,
    ) {

        val progression = FakeProgressionRepository()
        val records = FakePersonalRecordRepository()
        val quests = FakeQuestRepository()

        private val useCase = QuestProgressUseCase(
            progressionRepository = progression,
            personalRecordRepository = records,
            questRepository = quests,
            clock = Clock { nowMillis },
            catalogue = catalogue,
        )

        suspend fun board(): List<QuestProgress> = useCase().first()
    }

    private companion object {

        /** Wednesday 3 September 2025, in the week of Monday the 1st. */
        val WEDNESDAY: LocalDate = LocalDate.of(2025, Month.SEPTEMBER, 3)

        /** 23:30 UTC on Sunday 7 September 2025. */
        val SUNDAY_LATE_UTC: Long =
            LocalDate.of(2025, Month.SEPTEMBER, 7).toEpochDay() * MILLIS_PER_DAY + 23 * 3_600_000L + 1_800_000L

        const val MILLIS_PER_DAY = 86_400_000L

        /** One kilogram of the milligrams a volume figure is counted in. */
        const val KILOGRAM = 1_000_000L

        val THREE_SESSIONS = quest("three_sessions", QuestMetric.SESSIONS_FINISHED, 3, QuestPeriod.WEEKLY)
        val FIVE_SESSIONS = quest("five_sessions", QuestMetric.SESSIONS_FINISHED, 5, QuestPeriod.WEEKLY)
        val ONE_RECORD = quest("one_record", QuestMetric.RECORDS_BROKEN, 1, QuestPeriod.WEEKLY)
        val TWENTY_TONNES = quest("twenty_tonnes", QuestMetric.VOLUME_MILLIGRAMS, KILOGRAM * 20_000, QuestPeriod.WEEKLY)
        val TWELVE_SESSIONS = quest("twelve_sessions", QuestMetric.SESSIONS_FINISHED, 12, QuestPeriod.MONTHLY)

        /** Quests built here. */
        fun quest(
            id: String,
            metric: QuestMetric,
            target: Long,
            period: QuestPeriod,
        ) = Quest(id = id, metric = metric, target = target, period = period, xpReward = 10)
    }
}

/** Seeds one record achieved on [day], which is all these tests read of it. */
private fun FakePersonalRecordRepository.seedRecord(day: LocalDate) {
    seed(
        PersonalRecord(
            id = 0L,
            exerciseId = 1L,
            workoutSetId = 1L,
            type = PrType.MAX_WEIGHT,
            achievedAt = day.toEpochDay() * 86_400_000L,
            weight = 100_000_000L,
        ),
    )
}
