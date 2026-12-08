package com.titan.core.data.healthconnect

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * [DataStoreHealthConnectVersions] against a real Preferences DataStore over a real file, with
 * `AutoBackupRepositoryImplTest`'s process-death rig: what matters is that the sequence outlives
 * the process, which is a property of the file.
 */
class DataStoreHealthConnectVersionsTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val storeFile: File get() = File(temporaryFolder.root, "health-connect-versions.preferences_pb")

    @Test
    fun `the first version is what was asked for`() =
        withVersions { versions -> assertEquals(NOW, versions.next(atLeast = NOW)) }

    @Test
    fun `a later time is taken as it is`() =
        withVersions { versions ->
            versions.next(atLeast = NOW)

            assertEquals(NOW + 60_000L, versions.next(atLeast = NOW + 60_000L))
        }

    @Test
    fun `a clock set back still gets a version above the last`() =
        withVersions { versions ->
            versions.next(atLeast = NOW)

            assertEquals(NOW + 1, versions.next(atLeast = NOW - 3_600_000L))
            assertEquals(NOW + 2, versions.next(atLeast = NOW - 3_600_000L))
        }

    @Test
    fun `the sequence survives process death`() {
        withVersions { versions -> versions.next(atLeast = NOW) }

        withVersions { versions -> assertEquals(NOW + 1, versions.next(atLeast = NOW - 3_600_000L)) }
    }

    @Test
    fun `syncs asking at once each get a version of their own`() =
        withVersions { versions ->
            val issued = (1..20).map { async { versions.next(atLeast = NOW) } }.awaitAll()

            assertEquals((NOW until NOW + 20).toList(), issued.sorted())
        }

    /**
     * Runs [block] against versions over [storeFile], then shuts the store down, which makes the
     * next call a cold read off disk.
     */
    private fun withVersions(block: suspend CoroutineScope.(DataStoreHealthConnectVersions) -> Unit) =
        runBlocking {
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            val store = PreferenceDataStoreFactory.create(scope = scope) { storeFile }
            try {
                withTimeout(TEST_TIMEOUT_MILLIS) { block(DataStoreHealthConnectVersions(store)) }
            } finally {
                scope.cancel()
                scope.coroutineContext.job.join()
            }
        }

    private companion object {
        const val NOW = 1_777_161_600_000L
        const val TEST_TIMEOUT_MILLIS = 10_000L
    }
}
