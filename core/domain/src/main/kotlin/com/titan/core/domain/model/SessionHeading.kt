package com.titan.core.domain.model

/**
 * What a closed session is listed and searched by.
 *
 * @property endedAt when it finished, or when it was last active if that was never recorded.
 * @property isImported whether it came from Health Connect.
 */
data class SessionHeading(
    val id: Long,
    val name: String?,
    val notes: String?,
    val startedAt: Long,
    val endedAt: Long,
    val isImported: Boolean,
)
