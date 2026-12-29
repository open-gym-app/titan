package com.titan.core.data.db

import com.titan.core.data.db.entity.TagEntity
import com.titan.core.data.repository.BackupRepositoryImpl
import com.titan.core.domain.backup.BackupLock
import com.titan.core.domain.backup.ExportFormat
import com.titan.core.domain.backup.ExportSink
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.usecase.ExportUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** An export is one state of the database, however long it takes to write. */
class ExportSnapshotTest : RoomTestBase() {

    @Test
    fun `a write made while an export is reading waits for the export to finish`() =
        runBlocking {
            db.seedEveryTable()
            val export = ExportUseCase(
                backupRepository = BackupRepositoryImpl(db, Dispatchers.IO),
                userPreferencesRepository = FakeUserPreferencesRepository(),
                clock = { EXPORTED_AT },
                pageSize = 1,
                lock = BackupLock(),
            )
            val text = StringBuilder()
            var chunks = 0
            var writer: Job? = null
            var landedDuringExport: Boolean? = null
            val sink = ExportSink { chunk ->
                text.append(chunk)
                if (++chunks == 2) {
                    val landed = CountDownLatch(1)
                    writer = launch(Dispatchers.IO) {
                        db.tagDao().insert(TagEntity(name = ADDED_MID_EXPORT))
                        landed.countDown()
                    }
                    landedDuringExport = landed.await(WRITE_GRACE_MS, TimeUnit.MILLISECONDS)
                }
            }

            export(sink, APP_VERSION).collect()
            writer!!.join()

            assertEquals("the write should have waited for the export", false, landedDuringExport)
            val exported = (ExportFormat.decode { text.toString().byteInputStream() } as ExportFormat.Decoded.Success)
            assertFalse(exported.document.tag.any { it.name == ADDED_MID_EXPORT })
            assertTrue(
                "the write should have landed once the export ended",
                db.tagDao().getAll().first().any { it.name == ADDED_MID_EXPORT },
            )
        }

    private companion object {
        const val EXPORTED_AT = 1_788_686_970_491L
        const val APP_VERSION = "1.0-debug"
        const val ADDED_MID_EXPORT = "added mid-export"

        /** Many times what one insert into an in-memory database takes when nothing holds it back. */
        const val WRITE_GRACE_MS = 500L
    }
}
