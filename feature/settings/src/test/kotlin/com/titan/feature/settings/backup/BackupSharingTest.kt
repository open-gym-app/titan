package com.titan.feature.settings.backup

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.titan.core.domain.backup.BackupDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File

/** The intent the export hands to the share sheet, and the URI inside it. */
@RunWith(RobolectricTestRunner::class)
class BackupSharingTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `sharing a backup offers the exported file to another app, readably`() {
        val file = writeBackup(requireNotNull(context.getExternalFilesDir(null)), DOCUMENT)

        context.shareBackup(file)

        val chooser = requireNotNull(shadowOf(context as Application).nextStartedActivity) {
            "sharing should have started an activity"
        }
        assertEquals("the user must be asked which app to send it to", Intent.ACTION_CHOOSER, chooser.action)
        assertTrue(
            "a chooser started from a non-activity context needs FLAG_ACTIVITY_NEW_TASK, and " +
                "this is a Context extension: it must work from any of them",
            chooser.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0,
        )

        val send = requireNotNull(chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("application/json", send.type)
        assertTrue(
            "the share must grant read access to whichever app the user picks",
            send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0,
        )

        val uri = requireNotNull(send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
        assertEquals("a backup travels as a content URI, never as a file one", "content", uri.scheme)
        assertEquals("${context.packageName}.fileprovider", uri.authority)

        assertEquals(DOCUMENT, read(uri))

        val internal = writeBackup(context.filesDir, INTERNAL_DOCUMENT)
        context.shareBackup(internal)
        val internalChooser = requireNotNull(shadowOf(context).nextStartedActivity)
        val internalSend = requireNotNull(internalChooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))
        assertEquals(
            INTERNAL_DOCUMENT,
            read(requireNotNull(internalSend.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))),
        )
    }

    private fun read(uri: Uri): String {
        val received = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        assertNotNull("the receiving app must be able to open $uri", received)
        return requireNotNull(received)
    }

    /**
     * Writes a backup under `backups/` in [root], one of the two roots `BackupDirectory` picks between, and returns it.
     */
    private fun writeBackup(
        root: File,
        contents: String,
    ): File {
        val directory = File(root, BackupDirectory.NAME)
        directory.mkdirs()
        return File(directory, FILE_NAME).apply { writeText(contents) }
    }

    private companion object {
        const val FILE_NAME = "titan-backup-2026-09-06-1432.json"
        const val DOCUMENT = """{"schema_version":1,"exported_at":1,"app_version":"1.0"}"""
        const val INTERNAL_DOCUMENT = """{"schema_version":1,"exported_at":2,"app_version":"1.0"}"""
    }
}
