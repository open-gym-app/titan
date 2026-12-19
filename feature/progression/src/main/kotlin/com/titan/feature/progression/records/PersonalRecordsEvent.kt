package com.titan.feature.progression.records

import com.titan.core.domain.model.PrType

/** What the records list reports upward. */
sealed interface PersonalRecordsEvent {

    /** A filter chip was chosen. */
    data class FilterSelected(val type: PrType?) : PersonalRecordsEvent
}
