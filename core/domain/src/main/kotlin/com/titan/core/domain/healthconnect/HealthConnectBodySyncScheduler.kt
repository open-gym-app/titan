package com.titan.core.domain.healthconnect

/** Asks for body measurements' Health Connect records to be brought up to date, later and somewhere else. */
fun interface HealthConnectBodySyncScheduler {

    /** Brings the records for [measurementId] in line with the row as it stands when the work runs. */
    fun requestSync(
        measurementId: Long,
        measuredAt: Long,
    )

    /** Brings the records for every one of [requests] in line, as [requestSync] does for one. */
    fun requestSyncAll(requests: List<HealthConnectBodySyncRequest>) {
        requests.forEach { requestSync(it.measurementId, it.measuredAt) }
    }
}

/**
 * One entry for [HealthConnectBodySyncScheduler.requestSyncAll] to bring up to date: its id and its `created_at`, the
 * pair its records are keyed by.
 */
data class HealthConnectBodySyncRequest(
    val measurementId: Long,
    val measuredAt: Long,
)
