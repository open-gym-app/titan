package com.titan.core.data.db.projection

import androidx.room.ColumnInfo

/** One closed session, as the history lists it. */
data class SessionHeadingRow(
    @ColumnInfo(name = "id") val id: Long,
    @ColumnInfo(name = "name") val name: String?,
    @ColumnInfo(name = "notes") val notes: String?,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long,
    @ColumnInfo(name = "is_imported") val isImported: Boolean,
)
