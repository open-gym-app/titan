package com.titan.core.data.healthconnect

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.titan.core.domain.healthconnect.HealthConnectBackfillPhase
import com.titan.core.domain.healthconnect.HealthConnectBackfillPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class HealthConnectBackfillJournalTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val run = UUID.randomUUID()
    private val entry = HealthConnectBackfillJournal.Entry(
        position = HealthConnectBackfillPosition(
            phase = HealthConnectBackfillPhase.MEASUREMENTS,
            beforeAt = 1_700_000_000_000L,
            beforeId = 42L,
            done = 120,
            total = 300,
            shared = 117,
        ),
        stalled = 2,
        waiting = true,
    )

    @Test
    fun `a stored position reads back for its own run, from a fresh instance`() {
        HealthConnectBackfillJournal(context).write(run, entry)

        assertEquals(entry, HealthConnectBackfillJournal(context).read(run))
    }

    @Test
    fun `another run's position, or none, reads as nothing to resume`() {
        val journal = HealthConnectBackfillJournal(context)
        assertNull(journal.read(run))

        journal.write(run, entry)

        assertNull(journal.read(UUID.randomUUID()))
    }

    @Test
    fun `a cleared journal, or one naming a phase this build does not know, has nothing to resume`() {
        val journal = HealthConnectBackfillJournal(context)
        journal.write(run, entry)
        journal.clear()
        assertNull(journal.read(run))

        journal.write(run, entry)
        context.getSharedPreferences("health_connect_backfill", Context.MODE_PRIVATE).edit()
            .putString("phase", "SEGMENTS").commit()
        assertNull(journal.read(run))
    }
}
