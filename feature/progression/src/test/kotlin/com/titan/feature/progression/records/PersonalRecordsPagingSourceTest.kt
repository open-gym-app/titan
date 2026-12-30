package com.titan.feature.progression.records

import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.titan.core.domain.fake.aRecord
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.RecordTally
import com.titan.core.domain.repository.PersonalRecordRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The records list's own paging source. */
class PersonalRecordsPagingSourceTest {

    @Test
    fun `the first page is a window, not the history`() =
        runTest {
            val store = FakeRecordPageStore(total = 500)
            val source = PersonalRecordsPagingSource(store, type = null)

            val page = source.load(refresh(loadSize = 30)) as PagingSource.LoadResult.Page

            assertEquals(30, page.data.size)
            assertEquals(listOf(0 to 30), store.requested)
        }

    @Test
    fun `the next key advances by the window asked for, not by the rows returned`() =
        runTest {
            val store = FakeRecordPageStore(total = 500, dropPerPage = 1)
            val source = PersonalRecordsPagingSource(store, type = null)

            val page = source.load(refresh(loadSize = 30)) as PagingSource.LoadResult.Page

            assertEquals(29, page.data.size)
            assertEquals(30, page.nextKey)
        }

    @Test
    fun `an empty page ends the list`() =
        runTest {
            val store = FakeRecordPageStore(total = 10)
            val source = PersonalRecordsPagingSource(store, type = null)

            val page = source.load(append(key = 30, loadSize = 30)) as PagingSource.LoadResult.Page

            assertTrue(page.data.isEmpty())
            assertNull(page.nextKey)
        }

    @Test
    fun `a refresh after an invalidation starts at the top of the list`() =
        runTest {
            val store = FakeRecordPageStore(total = 500)
            val source = PersonalRecordsPagingSource(store, type = null)
            val first = source.load(refresh(loadSize = 60)) as PagingSource.LoadResult.Page

            val key = source.getRefreshKey(
                PagingState(
                    pages = listOf(first),
                    anchorPosition = 0,
                    config = PagingConfig(pageSize = 30, initialLoadSize = 60, enablePlaceholders = false),
                    leadingPlaceholderCount = 0,
                ),
            )

            assertNull(key)
        }

    @Test
    fun `the filter is passed to the store rather than applied to the page`() =
        runTest {
            val store = FakeRecordPageStore(total = 100)
            val source = PersonalRecordsPagingSource(store, type = PrType.MAX_REPS)

            source.load(refresh(loadSize = 30))

            assertEquals(listOf(PrType.MAX_REPS), store.requestedTypes)
        }

    @Test
    fun `a failing read is reported rather than thrown`() =
        runTest {
            val source = PersonalRecordsPagingSource(FailingRecordStore, type = null)

            val result = source.load(refresh(loadSize = 30))

            assertTrue(result is PagingSource.LoadResult.Error)
        }

    private fun refresh(loadSize: Int) =
        PagingSource.LoadParams.Refresh<Int>(
            key = null,
            loadSize = loadSize,
            placeholdersEnabled = false,
        )

    private fun append(
        key: Int,
        loadSize: Int,
    ) = PagingSource.LoadParams.Append(
        key = key,
        loadSize = loadSize,
        placeholdersEnabled = false,
    )
}

/** A store holding [total] records, which records what it was asked for. */
private class FakeRecordPageStore(
    private val total: Int,
    private val dropPerPage: Int = 0,
) : PersonalRecordRepository by UnusedRecordStore {

    val requested = mutableListOf<Pair<Int, Int>>()
    val requestedTypes = mutableListOf<PrType?>()

    override suspend fun getRecordsPage(
        type: PrType?,
        offset: Int,
        limit: Int,
    ): List<PersonalRecordEntry> {
        requested += offset to limit
        requestedTypes += type

        val available = (total - offset).coerceAtLeast(0)
        val size = (minOf(available, limit) - dropPerPage).coerceAtLeast(0)
        return List(size) { index -> entry(id = (offset + index).toLong()) }
    }
}

private object FailingRecordStore : PersonalRecordRepository by UnusedRecordStore {
    override suspend fun getRecordsPage(
        type: PrType?,
        offset: Int,
        limit: Int,
    ): List<PersonalRecordEntry> = error("the store is unavailable")
}

private fun entry(id: Long) =
    PersonalRecordEntry(
        record = aRecord(id = id, workoutSetId = id, type = PrType.MAX_WEIGHT, weight = 90_000_000, achievedAt = id),
        exerciseName = "Bench press",
        previousValue = null,
        isRecent = false,
    )

/** The reads this test never makes. */
private object UnusedRecordStore : PersonalRecordRepository {
    override fun getHeadlineRecords(): Flow<Map<Long, PersonalRecord>> = flowOf(emptyMap())
    override fun getRecordsForExercise(exerciseId: Long): Flow<List<PersonalRecord>> = flowOf(emptyList())
    override fun getRecordsForSession(sessionId: Long): Flow<List<PersonalRecord>> = flowOf(emptyList())
    override fun observeSessionsWithRecords(sessionIds: Collection<Long>): Flow<Set<Long>> = flowOf(emptySet())
    override suspend fun count(atMost: Int): Int = 0
    override fun observeRecordCount(): Flow<Int> = flowOf(0)
    override fun getRecordTally(days: ClosedRange<LocalDate>): Flow<RecordTally> =
        flowOf(RecordTally(records = 0, exercises = 0))

    override suspend fun getRecordsPage(
        type: PrType?,
        offset: Int,
        limit: Int,
    ): List<PersonalRecordEntry> = emptyList()

    override suspend fun insertIfBetter(
        exerciseId: Long,
        type: PrType,
        record: PersonalRecord,
        isBetter: (current: PersonalRecord?) -> Boolean,
    ): PersonalRecord? = null

    override suspend fun insertEachIfBetter(
        candidates: List<PersonalRecord>,
        isBetter: (candidate: PersonalRecord, current: PersonalRecord?) -> Boolean,
    ) = Unit
}
