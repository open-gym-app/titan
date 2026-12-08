package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One Health Connect body record the import has already dealt with: brought into the history, or
 * passed over as a duplicate of an entry already there.
 *
 * ### Why the import needs to remember
 *
 * The duplicate check by timestamp can only see entries still in the history. An imported entry
 * the user deleted — a bogus reading from a scale — would otherwise come back on the next import
 * of the same month, and a weight cleared from one would be put back. A record id here is
 * skipped whatever has become of the entry it went into, and so is any other record of the same
 * [metric] at the same [measuredAt]: another app's copy of the reading, which the import would
 * otherwise take as new now that the entry no longer shows the figure.
 *
 * ### Why it is a table of its own and not a column on `body_measurement`
 *
 * One entry can hold two records, a weight and a body fat, so it would take a column per figure,
 * and deleting the entry would take the ids with it — the very case the ids are kept for.
 *
 * ### Bounded by [measuredAt]
 *
 * The import only reads the last thirty days, so a record measured before that can never be
 * offered again: each import drops the rows that have fallen out of its window. The table holds a
 * month of weigh-ins at most, which is why it needs no index beyond its key.
 *
 * Not exported and cleared by a restore. It describes what this phone's Health Connect has
 * handed over, which a backup carried to another phone does not meet; and on this phone, a
 * restored history that predates an import must be able to take that import's readings again.
 */
@Entity(tableName = "health_connect_body_import")
data class HealthConnectBodyImportEntity(
    @PrimaryKey
    @ColumnInfo(name = "record_id")
    val recordId: String,
    @ColumnInfo(name = "measured_at")
    val measuredAt: Long,
    /** A `HealthConnectBodyMetric` name, as every enum column holds one. */
    @ColumnInfo(name = "metric")
    val metric: String,
)
