package com.titan.core.domain.fake

import com.titan.core.domain.backup.AutoBackupSchedule
import com.titan.core.domain.repository.AutoBackupRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.io.IOException

/** The auto-backup schedule, in memory. */
class FakeAutoBackupRepository(enabled: Boolean = AutoBackupSchedule().enabled) : AutoBackupRepository {

    private val schedule = MutableStateFlow(AutoBackupSchedule(enabled = enabled))

    /** When true, every write throws the way a store with no space does. */
    var writesFail = false

    /** When true, [read] throws the way a damaged store does. */
    var readsFail = false

    val current: AutoBackupSchedule get() = schedule.value

    override fun observe(): Flow<AutoBackupSchedule> = schedule

    override suspend fun read(): AutoBackupSchedule {
        if (readsFail) throw IOException("the auto-backup store is not readable")
        return schedule.value
    }

    override suspend fun setEnabled(enabled: Boolean) = write { it.copy(enabled = enabled) }

    override suspend fun recordSuccess(
        at: Long,
        isRestorable: Boolean,
    ) = write { it.copy(lastSuccessAt = at, lastFailureAt = null, isLastRestorable = isRestorable) }

    override suspend fun recordFailure(at: Long) = write { it.copy(lastFailureAt = at) }

    override suspend fun forgetRuns() =
        write { it.copy(lastSuccessAt = null, lastFailureAt = null, isLastRestorable = true) }

    private fun write(transform: (AutoBackupSchedule) -> AutoBackupSchedule) {
        if (writesFail) throw IOException("the auto-backup store is not writable")
        schedule.update(transform)
    }
}
