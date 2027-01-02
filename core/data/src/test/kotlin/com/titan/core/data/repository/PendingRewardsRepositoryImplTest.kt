package com.titan.core.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.titan.core.domain.model.SessionRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** [PendingRewardsRepositoryImpl] against a real file in a Robolectric app's private storage. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class PendingRewardsRepositoryImplTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val document = File(context.noBackupFilesDir, PendingRewardsRepositoryImpl.DOCUMENT_NAME)

    /** A repository as a new process builds it. */
    private fun repository() = PendingRewardsRepositoryImpl(context, Dispatchers.IO)

    @After
    fun tearDown() {
        document.delete()
    }

    @Test
    fun `a stored session outlives the process, until it is cleared`() =
        runBlocking {
            assertNull(repository().load())

            repository().save(SessionRef(sessionId = 7, createdAt = -1_000))
            assertEquals(SessionRef(sessionId = 7, createdAt = -1_000), repository().load())

            repository().clear()
            repository().clear()
            assertNull(repository().load())
        }

    @Test
    fun `a file that holds no session reads as none`() =
        runBlocking {
            listOf("", "7", "7 null", "seven 1000", "7 1000 3").forEach { text ->
                document.writeText(text)
                assertNull(text, repository().load())
            }
        }
}
