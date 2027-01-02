package com.titan.core.domain.usecase

import app.cash.turbine.test
import com.titan.core.domain.fake.FakePersonalRecordRepository
import com.titan.core.domain.fake.aRecord
import com.titan.core.domain.model.PrType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the newest record reads as, and what an empty table answers. */
class LatestPersonalRecordUseCaseTest {

    private val records = FakePersonalRecordRepository()
    private val latest = LatestPersonalRecordUseCase(records)

    @Test
    fun `no records at all is null rather than an empty row`() =
        runTest {
            assertNull(latest().first())
        }

    @Test
    fun `the newest record is the one answered with`() =
        runTest {
            records.seed(record(weight = 135_000_000, achievedAt = EARLIER))
            records.seed(record(weight = 142_000_000, achievedAt = LATER))

            val entry = requireNotNull(latest().first())

            assertEquals(142_000_000L, entry.record.weight)
        }

    @Test
    fun `the record it beat travels with it`() =
        runTest {
            records.seed(record(weight = 135_000_000, achievedAt = EARLIER))
            records.seed(record(weight = 142_000_000, achievedAt = LATER))

            val entry = requireNotNull(latest().first())

            assertEquals(135_000_000L, entry.previousValue)
            assertEquals(7_000_000L, entry.improvement)
        }

    @Test
    fun `a record is measured against the best before it, and improves on nothing when it is no better`() =
        runTest {
            records.seed(record(weight = 142_000_000, achievedAt = EARLIER))
            records.seed(record(weight = 135_000_000, achievedAt = EARLIER + 1))
            listOf(140_000_000L, 142_000_000L).forEachIndexed { index, weight ->
                records.seed(record(weight = weight, achievedAt = LATER + index))

                val entry = requireNotNull(latest().first())

                assertEquals(142_000_000L, entry.previousValue)
                assertNull(entry.improvement)
            }
        }

    @Test
    fun `a first record of its kind beat nothing`() =
        runTest {
            records.seed(record(weight = 135_000_000, achievedAt = EARLIER))

            val entry = requireNotNull(latest().first())

            assertNull(entry.previousValue)
            assertNull(entry.improvement)
        }

    @Test
    fun `the newest record is the newest across every kind, not within one`() =
        runTest {
            records.seed(record(weight = 142_000_000, achievedAt = EARLIER))
            records.seed(
                aRecord(workoutSetId = 2L, type = PrType.MAX_REPS, reps = 14, achievedAt = LATER),
            )

            val entry = requireNotNull(latest().first())

            assertEquals(PrType.MAX_REPS, entry.record.type)
        }

    @Test
    fun `of two records set at the same moment, the last one written is the newest and beat the other`() =
        runTest {
            records.seed(record(weight = 135_000_000, achievedAt = LATER))
            records.seed(record(weight = 142_000_000, achievedAt = LATER))

            val entry = requireNotNull(latest().first())

            assertEquals(142_000_000L, entry.record.weight)
            assertEquals(135_000_000L, entry.previousValue)
        }

    @Test
    fun `a record replaced by another in one write is seen, though the count is the same`() =
        runTest {
            records.seed(record(weight = 135_000_000, achievedAt = EARLIER))

            latest().test {
                assertEquals(135_000_000L, awaitItem()?.record?.weight)

                records.replaceAll(listOf(record(weight = 142_000_000, achievedAt = LATER)))

                assertEquals(142_000_000L, awaitItem()?.record?.weight)
            }
        }

    private fun record(
        weight: Long,
        achievedAt: Long,
    ) = aRecord(workoutSetId = achievedAt, type = PrType.MAX_WEIGHT, weight = weight, achievedAt = achievedAt)

    private companion object {
        /** Two moments, a day apart. */
        const val EARLIER = 1_777_291_200_000L
        const val LATER = 1_777_377_600_000L
    }
}
