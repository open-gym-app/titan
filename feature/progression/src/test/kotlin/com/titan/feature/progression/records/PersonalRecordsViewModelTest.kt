package com.titan.feature.progression.records

import androidx.lifecycle.SavedStateHandle
import androidx.paging.testing.asSnapshot
import com.titan.core.domain.fake.aRecord
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.RecordTally
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.testing.MainDispatcherRule
import com.titan.feature.progression.afterProcessDeath
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/** The records list's ViewModel. */
@OptIn(ExperimentalCoroutinesApi::class)
class PersonalRecordsViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @Test
    fun `the list serves the records the store holds`() =
        runTest {
            val viewModel = PersonalRecordsViewModel(SavedStateHandle(), FakeRecordStore(entries(4)))
            collectStateInBackground(viewModel)

            val snapshot = viewModel.records.asSnapshot()

            assertEquals(4, snapshot.size)
        }

    @Test
    fun `the header counts what the store holds, whatever is listed`() =
        runTest {
            val store = FakeRecordStore(entries(4))
            val viewModel = PersonalRecordsViewModel(SavedStateHandle(), store)
            collectStateInBackground(viewModel)

            assertEquals(4, viewModel.uiState.value.totalRecords)
            assertEquals(false, viewModel.uiState.value.isLoading)
        }

    @Test
    fun `choosing a filter asks the store for that kind`() =
        runTest {
            val store = FakeRecordStore(entries(4))
            val viewModel = PersonalRecordsViewModel(SavedStateHandle(), store)
            collectStateInBackground(viewModel)

            viewModel.onEvent(PersonalRecordsEvent.FilterSelected(PrType.MAX_REPS))
            viewModel.records.asSnapshot()

            assertEquals(PrType.MAX_REPS, viewModel.uiState.value.filter)
            assertEquals(true, store.requestedTypes.contains(PrType.MAX_REPS))
        }

    @Test
    fun `a store with nothing in it reports no records rather than still loading`() =
        runTest {
            val viewModel = PersonalRecordsViewModel(SavedStateHandle(), FakeRecordStore(emptyList()))
            collectStateInBackground(viewModel)

            assertEquals(true, viewModel.uiState.value.hasNoRecords)
        }

    @Test
    fun `a record replaced by another is listed, though the count is the same`() =
        runTest {
            val store = FakeRecordStore(entries(1))
            val viewModel = PersonalRecordsViewModel(SavedStateHandle(), store)
            collectStateInBackground(viewModel)
            viewModel.records.asSnapshot()
            val replacement = entries(2).drop(1)

            store.replaceAll(replacement)

            assertEquals(replacement, viewModel.records.asSnapshot())
        }

    @Test
    fun `a record replaced before the first count arrives is listed`() =
        runTest {
            val store = FakeRecordStore(entries(1), count = MutableSharedFlow(replay = 1))
            val viewModel = PersonalRecordsViewModel(SavedStateHandle(), store)
            collectStateInBackground(viewModel)
            viewModel.records.asSnapshot()
            val replacement = entries(2).drop(1)

            store.replaceAll(replacement)

            assertEquals(replacement, viewModel.records.asSnapshot())
        }

    /** Collects `uiState` the way the screen does. */
    private fun TestScope.collectStateInBackground(viewModel: PersonalRecordsViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
    }

    @Test
    fun `the kind the list is filtered to comes back after process death`() =
        runTest {
            val handle = SavedStateHandle()
            val before = PersonalRecordsViewModel(handle, FakeRecordStore(entries(4)))
            collectStateInBackground(before)
            before.onEvent(PersonalRecordsEvent.FilterSelected(PrType.MAX_WEIGHT))

            val restored = PersonalRecordsViewModel(handle.afterProcessDeath(), FakeRecordStore(entries(4)))
            collectStateInBackground(restored)

            assertEquals(PrType.MAX_WEIGHT, restored.uiState.value.filter)
        }

    private fun entries(count: Int) =
        List(count) { index ->
            PersonalRecordEntry(
                record = aRecord(
                    id = index.toLong(),
                    workoutSetId = index.toLong(),
                    type = PrType.MAX_WEIGHT,
                    weight = 90_000_000,
                    achievedAt = index.toLong(),
                ),
                exerciseName = "Bench press",
                previousValue = null,
                isRecent = false,
            )
        }
}

/** A store holding a fixed list, which records the filters it was asked for. */
private class FakeRecordStore(
    private var all: List<PersonalRecordEntry>,
    private val count: MutableSharedFlow<Int> = MutableSharedFlow<Int>(replay = 1).apply { tryEmit(all.size) },
) : PersonalRecordRepository {

    val requestedTypes = mutableListOf<PrType?>()

    /** Swaps every record for [entries] in one write. */
    fun replaceAll(entries: List<PersonalRecordEntry>) {
        all = entries
        count.tryEmit(all.size)
    }

    override suspend fun getRecordsPage(
        type: PrType?,
        offset: Int,
        limit: Int,
    ): List<PersonalRecordEntry> {
        requestedTypes += type
        return all.drop(offset).take(limit)
    }

    override fun observeRecordCount(): Flow<Int> = count

    override fun getHeadlineRecords(): Flow<Map<Long, PersonalRecord>> = flowOf(emptyMap())

    override fun getRecordsForExercise(exerciseId: Long): Flow<List<PersonalRecord>> = flowOf(emptyList())

    override fun getRecordsForSession(sessionId: Long): Flow<List<PersonalRecord>> = flowOf(emptyList())

    override fun observeSessionsWithRecords(sessionIds: Collection<Long>): Flow<Set<Long>> = flowOf(emptySet())

    override suspend fun count(atMost: Int): Int = all.size.coerceAtMost(atMost)

    override fun getRecordTally(days: ClosedRange<LocalDate>): Flow<RecordTally> =
        flowOf(RecordTally(records = 0, exercises = 0))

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
