package com.titan.core.data.db.projection

import androidx.room.ColumnInfo

/**
 * How many past sessions could be shared with Health Connect.
 *
 * @property logged the sessions logged in Titan.
 * @property fromFiles the sessions imported from another app's export file.
 */
data class SessionsToShareRow(
    @ColumnInfo(name = "logged")
    val logged: Int,
    @ColumnInfo(name = "from_files")
    val fromFiles: Int,
)
