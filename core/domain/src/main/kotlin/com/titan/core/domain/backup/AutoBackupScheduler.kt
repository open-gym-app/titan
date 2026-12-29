package com.titan.core.domain.backup

/** Whatever the platform uses to run the weekly backup, as the domain sees it: two verbs. */
interface AutoBackupScheduler {

    /**
     * Makes sure the weekly work is enqueued, and leaves an already-running schedule alone. Idempotent by contract:
     * calling it on every toggle-on, and on a device where the work is already pending, must not reset the period.
     */
    fun schedule()

    /** Cancels the weekly work. Idempotent: cancelling what is not scheduled is not an error. */
    fun cancel()
}
