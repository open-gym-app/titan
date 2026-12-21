package com.titan.feature.progression.records

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PrType
import com.titan.core.domain.repository.PersonalRecordRepository

/**
 * The records list, one window at a time.
 *
 * @param type which kind to list, or null for all.
 */
class PersonalRecordsPagingSource(
    private val repository: PersonalRecordRepository,
    private val type: PrType?,
) : PagingSource<Int, PersonalRecordEntry>() {

    @Suppress("TooGenericExceptionCaught")
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, PersonalRecordEntry> =
        try {
            val offset = params.key ?: 0
            val entries = repository.getRecordsPage(
                type = type,
                offset = offset,
                limit = params.loadSize,
            )

            LoadResult.Page(
                data = entries,
                prevKey = null,
                nextKey = if (entries.isEmpty()) null else offset + params.loadSize,
            )
        } catch (failure: Exception) {
            LoadResult.Error(failure)
        }

    /** Where to resume after an invalidation: the top of the list, always. */
    override fun getRefreshKey(state: PagingState<Int, PersonalRecordEntry>): Int? = null
}
