package com.titan.core.domain.model

/** What came of asking to make one titan the active one. */
sealed interface SwitchTitanResult {

    /** [pet] is the active titan now; the one before it is paused. */
    data class Switched(val pet: Pet) : SwitchTitanResult

    /** The titan was already active. */
    data object AlreadyActive : SwitchTitanResult

    /** No kept titan has that id. */
    data object NotFound : SwitchTitanResult
}
