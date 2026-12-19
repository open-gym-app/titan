package com.titan.feature.settings.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.titan.feature.settings.R
import java.io.File

/**
 * Hands [file], a backup in the directory `BackupViewModel.exportedFile` resolves, to the system share sheet through
 * the app's `FileProvider`. `file_paths.xml` serves both roots that directory can be under; a file anywhere else makes
 * `getUriForFile` throw.
 */
internal fun Context.shareBackup(file: File) {
    val uri: Uri = FileProvider.getUriForFile(this, "$packageName$FILE_PROVIDER_SUFFIX", file)

    val send = Intent(Intent.ACTION_SEND).apply {
        type = BACKUP_MIME_TYPE
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(send, getString(R.string.backup_share_title))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(chooser)
}

/** What the exporter writes, and what the share sheet offers it as. */
internal const val BACKUP_MIME_TYPE = "application/json"

/** What the restore picker will let the user choose. */
internal val RESTORE_MIME_TYPES = arrayOf(
    BACKUP_MIME_TYPE,
    "text/json",
    "text/plain",
    "application/octet-stream",
)

/** Matches the `<provider>` authority this module's manifest declares. */
private const val FILE_PROVIDER_SUFFIX = ".fileprovider"
