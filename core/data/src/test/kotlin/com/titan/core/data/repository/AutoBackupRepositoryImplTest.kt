package com.titan.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import com.titan.core.domain.backup.AutoBackupSchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

/** [AutoBackupRepositoryImpl] against a real Preferences DataStore over a real file. */
class AutoBackupRepositoryImplTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val storeFile: File get() = File(temporaryFolder.root, "auto-backup.preferences_pb")

    @Test
    fun `a device that has never been asked reads it off, with no runs`() =
        withStore { repository ->
            assertEquals(AutoBackupSchedule(), repository.observe().first())
        }

    @Test
    fun `the toggle survives process death`() {
        withStore { repository -> repository.setEnabled(true) }

        withStore { repository -> assertTrue(repository.observe().first().enabled) }
    }

    @Test
    fun `turning it back off is stored too`() =
        withStore { repository ->
            repository.setEnabled(true)
            repository.setEnabled(false)

            assertFalse(repository.observe().first().enabled)
        }

    @Test
    fun `a run recorded in one process is read back in the next`() {
        withStore { repository -> repository.recordSuccess(LAST_SUCCESS_AT, isRestorable = true) }

        withStore { repository ->
            assertEquals(LAST_SUCCESS_AT, repository.observe().first().lastSuccessAt)
        }
    }

    @Test
    fun `a failure keeps the last success beside it`() =
        withStore { repository ->
            repository.recordSuccess(LAST_SUCCESS_AT, isRestorable = true)
            repository.recordFailure(LAST_FAILURE_AT)

            val schedule = repository.observe().first()
            assertEquals(LAST_SUCCESS_AT, schedule.lastSuccessAt)
            assertEquals(LAST_FAILURE_AT, schedule.lastFailureAt)
            assertTrue(schedule.hasFailed)
        }

    @Test
    fun `a success clears the failure before it`() =
        withStore { repository ->
            repository.recordFailure(LAST_FAILURE_AT)
            repository.recordSuccess(LAST_SUCCESS_AT, isRestorable = true)

            val schedule = repository.observe().first()
            assertNull(schedule.lastFailureAt)
            assertFalse(schedule.hasFailed)
            assertEquals(LAST_SUCCESS_AT, schedule.lastSuccessAt)
        }

    @Test
    fun `a backup too large to restore is remembered until the next one`() =
        withStore { repository ->
            assertTrue(repository.observe().first().isLastRestorable)

            repository.recordSuccess(LAST_SUCCESS_AT, isRestorable = false)
            assertFalse(repository.observe().first().isLastRestorable)

            repository.recordSuccess(LAST_SUCCESS_AT, isRestorable = true)
            assertTrue(repository.observe().first().isLastRestorable)
        }

    @Test
    fun `the flag and the timestamps are independent`() =
        withStore { repository ->
            repository.recordSuccess(LAST_SUCCESS_AT, isRestorable = true)
            assertFalse(repository.observe().first().enabled)

            repository.setEnabled(true)
            repository.setEnabled(false)
            assertEquals(LAST_SUCCESS_AT, repository.observe().first().lastSuccessAt)
        }

    @Test
    fun `the strict read returns what the flow shows`() =
        withStore { repository ->
            repository.setEnabled(true)
            repository.recordSuccess(LAST_SUCCESS_AT, isRestorable = true)

            assertEquals(repository.observe().first(), repository.read())
        }

    @Test
    fun `an unreadable store falls back for the flow and fails for the strict read`() {
        withStore { repository -> repository.setEnabled(true) }
        storeFile.writeText("not a preferences file")

        withStore { repository ->
            assertEquals(AutoBackupSchedule(), repository.observe().first())

            val failure = runCatching { repository.read() }.exceptionOrNull()
            assertTrue("the strict read fell back instead of failing: $failure", failure is IOException)
        }
    }

    @Test
    fun `a stored timestamp that is not a plausible instant reads as no run`() =
        withRawStore { repository, store ->
            store.edit {
                it[longPreferencesKey("auto_backup_last_success_at")] = 0
                it[longPreferencesKey("auto_backup_last_failure_at")] = -1
            }

            val schedule = repository.observe().first()
            assertNull(schedule.lastSuccessAt)
            assertNull(schedule.lastFailureAt)
        }

    @Test
    fun `the store is keyed by the names the format documents`() =
        withRawStore { repository, store ->
            repository.setEnabled(true)
            repository.recordSuccess(LAST_SUCCESS_AT, isRestorable = false)
            repository.recordFailure(LAST_FAILURE_AT)

            val stored = store.data.first()
            assertEquals(true, stored[booleanPreferencesKey("auto_backup_enabled")])
            assertEquals(LAST_SUCCESS_AT, stored[longPreferencesKey("auto_backup_last_success_at")])
            assertEquals(LAST_FAILURE_AT, stored[longPreferencesKey("auto_backup_last_failure_at")])
            assertEquals(false, stored[booleanPreferencesKey("auto_backup_last_restorable")])
        }

    private fun withStore(block: suspend CoroutineScope.(AutoBackupRepositoryImpl) -> Unit) =
        withRawStore { repository, _ -> block(repository) }

    /** Runs [block] against a repository over [storeFile] and the store behind it, then shuts the store down. */
    private fun withRawStore(
        block: suspend CoroutineScope.(AutoBackupRepositoryImpl, DataStore<Preferences>) -> Unit,
    ) = runBlocking {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val store = PreferenceDataStoreFactory.create(scope = scope) { storeFile }
        try {
            withTimeout(TEST_TIMEOUT_MILLIS) {
                block(AutoBackupRepositoryImpl(store), store)
            }
        } finally {
            scope.cancel()
            scope.coroutineContext.job.join()
        }
    }

    private companion object {

        /** 2026-04-26. */
        const val LAST_SUCCESS_AT = 1_777_161_600_000L

        /** A week later. */
        const val LAST_FAILURE_AT = 1_777_766_400_000L

        const val TEST_TIMEOUT_MILLIS = 10_000L
    }
}
