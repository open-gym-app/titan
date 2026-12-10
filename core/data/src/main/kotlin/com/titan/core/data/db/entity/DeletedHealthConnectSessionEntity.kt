package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A session imported from Health Connect that the user deleted: the record id it was imported
 * from, and when it started.
 *
 * ### Why the import needs to remember
 *
 * The import recognises a record it already holds by the `health_connect_id` on a
 * `workout_session` row, and a deleted session has no row left. Its record is still in Health
 * Connect — it is the other app's, and the delete leaves it alone — so without this every import
 * of the same month would bring the session back. `SessionDeletionRepositoryImpl` writes the row
 * in the same transaction as the delete.
 *
 * ### Kept, and exported
 *
 * Unlike `health_connect_body_import`, nothing drops these. A row is written only when the user
 * deletes an imported session, so the table grows by a handful of rows over the life of an
 * install, and an import that read further back than today's thirty days would otherwise bring
 * back every session deleted before it. For the same reason it travels in a backup: the deletion
 * is the user's decision about their history, and a restore that forgot it would hand the next
 * import every session they had deleted. On another phone an id its Health Connect never issued
 * names nothing.
 *
 * [startedAt] is the session's start, so the import reads the memory over the window it reads the
 * records in. No index beyond the key: the table is that small.
 */
@Entity(tableName = "deleted_health_connect_session")
data class DeletedHealthConnectSessionEntity(
    @PrimaryKey
    @ColumnInfo(name = "health_connect_id")
    val healthConnectId: String,
    @ColumnInfo(name = "started_at")
    val startedAt: Long,
)
