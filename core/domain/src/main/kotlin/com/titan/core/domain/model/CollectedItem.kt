package com.titan.core.domain.model

import java.time.Instant

/**
 * One collectible the user actually holds, and the drop that handed it to them.
 *
 * @property id the drop's own local row id, and the only thing that identifies it.
 * @property collectibleId the catalogue's stable key for the thing that dropped.
 * @property source the stable key of what caused this drop — the trigger, not a description of it.
 * @property acquiredAt when the drop was earned.
 */
data class CollectedItem(
    val id: Long,
    val collectibleId: String,
    val source: String,
    val acquiredAt: Instant,
)
