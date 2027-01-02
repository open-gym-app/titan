// proof:target core/data
package com.titan.core.data.healthconnect

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.random.Random

/** `healthconnect/versions-increase` on a real store, with a clock that jumps both ways and callers at once. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class VersionProof {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `each version is above the last and at least what was asked for`() =
        runBlocking {
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            val versions = DataStoreHealthConnectVersions(
                PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "versions.preferences_pb") },
            )
            val random = Random(1)
            var last = Long.MIN_VALUE
            repeat(150) {
                val asked = random.nextLong(1_000)
                val next = versions.next(asked)
                assertTrue(next > last && next >= asked)
                last = next
            }
            val together = List(30) { async(Dispatchers.Default) { versions.next(atLeast = 0) } }.awaitAll()
            assertEquals((last + 1..last + 30).toList(), together.sorted())
            scope.cancel()
        }
}
