package com.titan.core.domain.usecase

import com.titan.core.domain.backup.AutoBackupScheduler
import com.titan.core.domain.repository.AutoBackupRepository
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Turns the weekly automatic backup on or off: the stored flag and the scheduled work, together.
 *
 * @property autoBackupRepository holds the flag.
 * @property scheduler enqueues and cancels the periodic work.
 */
class SetAutoBackupEnabledUseCase(
    private val autoBackupRepository: AutoBackupRepository,
    private val scheduler: AutoBackupScheduler,
) {

    /**
     * Persists [enabled], then brings the schedule into line with it.
     *
     * @throws IOException if the flag cannot be stored.
     */
    suspend operator fun invoke(enabled: Boolean) {
        autoBackupRepository.setEnabled(enabled)

        runCatching { if (enabled) scheduler.schedule() else scheduler.cancel() }
            .onFailure { failure ->
                if (failure !is CancellationException) {
                    runCatching { autoBackupRepository.setEnabled(!enabled) }
                }
                throw failure
            }
    }
}
