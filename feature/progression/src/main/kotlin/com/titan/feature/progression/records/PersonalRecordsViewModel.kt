package com.titan.feature.progression.records

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PrType
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.ui.state.savedScreenState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import javax.inject.Inject

/** Every personal record, newest first, filtered by kind. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PersonalRecordsViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val personalRecordRepository: PersonalRecordRepository,
) : ViewModel() {

    /** What the screen owns: which kind of record the list is narrowed to, or null for all of them. */
    private val screenState = savedStateHandle.savedScreenState(viewModelScope) { ScreenState() }

    /** The filter alone, deduplicated. */
    private val filter: Flow<PrType?> = screenState.map { it.filter }.distinctUntilChanged()

    /**
     * The live source, held. Invalidated on every change to the records.
     *
     * Proof: `records/latest-follows-every-change`.
     */
    private var currentSource: PersonalRecordsPagingSource? = null

    /** How many records exist. */
    private val recordCount: StateFlow<Int?> =
        personalRecordRepository.observeRecordCount()
            .distinctUntilChanged()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
                initialValue = null,
            )

    init {
        viewModelScope.launch {
            // The first emission is the current count, not a change.
            personalRecordRepository.observeRecordCount().drop(1).collect { currentSource?.invalidate() }
        }
    }

    val uiState: StateFlow<PersonalRecordsUiState> =
        combine(filter, recordCount) { type, count ->
            PersonalRecordsUiState(
                filter = type,
                totalRecords = count ?: 0,
                isLoading = count == null,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
            initialValue = PersonalRecordsUiState(filter = screenState.value.filter),
        )

    val records: Flow<PagingData<PersonalRecordEntry>> =
        filter
            .flatMapLatest { type ->
                Pager(
                    config = PagingConfig(
                        pageSize = PAGE_SIZE,
                        enablePlaceholders = false,
                        initialLoadSize = PAGE_SIZE * 2,
                    ),
                    pagingSourceFactory = {
                        PersonalRecordsPagingSource(personalRecordRepository, type)
                            .also { currentSource = it }
                    },
                ).flow
            }
            .cachedIn(viewModelScope)

    fun onEvent(event: PersonalRecordsEvent) {
        when (event) {
            is PersonalRecordsEvent.FilterSelected -> screenState.update { it.copy(filter = event.type) }
        }
    }

    /** What the screen shows and what the store does not know about. */
    @Serializable
    private data class ScreenState(val filter: PrType? = null)

    private companion object {

        /** How many records a page holds. */
        const val PAGE_SIZE = 30

        /** Matches the other progression view models: long enough to survive a rotation. */
        const val SUBSCRIPTION_TIMEOUT_MS = 5_000L
    }
}
