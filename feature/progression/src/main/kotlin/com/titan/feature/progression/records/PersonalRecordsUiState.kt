package com.titan.feature.progression.records

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.PrType

/**
 * What the records list draws, apart from the rows themselves.
 *
 * @property filter the kind being listed, or null for all of them.
 * @property totalRecords how many records the user holds, across every kind.
 * @property isLoading the count has not come back yet.
 */
@Immutable
data class PersonalRecordsUiState(
    val filter: PrType? = null,
    val totalRecords: Int = 0,
    val isLoading: Boolean = true,
) {

    /** Whether the user has never set a record. */
    val hasNoRecords: Boolean get() = !isLoading && totalRecords == 0
}
