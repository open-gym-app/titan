package com.titan.core.domain.backup

/**
 * The weekly automatic backup, as the screen and the worker both see it. A failure must not erase when the last good
 * backup was taken.
 *
 * @property enabled whether the periodic work is meant to be scheduled.
 * @property lastSuccessAt when a run last wrote a backup, epoch millis UTC, or null while none ever has.
 * @property lastFailureAt when a run last gave up — after WorkManager's retries, not after the first stumble — or null
 *   if the most recent thing to happen was a success.
 * @property isLastRestorable whether the last backup written is small enough for a restore to read.
 */
data class AutoBackupSchedule(
    val enabled: Boolean = false,
    val lastSuccessAt: Long? = null,
    val lastFailureAt: Long? = null,
    val isLastRestorable: Boolean = true,
) {

    /** Whether the most recent run gave up for good. */
    val hasFailed: Boolean get() = lastFailureAt != null
}
