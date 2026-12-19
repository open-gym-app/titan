package com.titan.core.data.photo

import android.content.Context
import java.io.File

/** Where progress photos live: `files/photos/`, internal. Excluded from Android's backup and from exports. */
object ProgressPhotoFiles {

    /** As the backup rules spell it. */
    const val DIRECTORY = "photos"

    /** The photo directory, which may not exist yet. */
    fun directory(context: Context): File = File(context.filesDir, DIRECTORY)
}
