package com.titan.core.data.healthconnect

import android.content.Context
import com.titan.core.domain.healthconnect.HealthConnectBackfillPhase
import com.titan.core.domain.healthconnect.HealthConnectBackfillPosition
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * How far the run sharing past data with Health Connect has got, on disk, under the work's id. The keys are persisted.
 */
@Singleton
class HealthConnectBackfillJournal @Inject constructor(@param:ApplicationContext private val context: Context) {

    private val preferences by lazy { context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE) }

    /** The state the run [runId] last stored, or null. */
    fun read(runId: UUID): Entry? {
        val stored = preferences
        if (stored.getString(KEY_RUN, null) != runId.toString()) return null
        val phase = stored.getString(KEY_PHASE, null)
            ?.let { name -> HealthConnectBackfillPhase.entries.firstOrNull { it.name == name } }
            ?: return null
        return Entry(
            position = HealthConnectBackfillPosition(
                phase = phase,
                beforeAt = stored.getLong(KEY_BEFORE_AT, Long.MAX_VALUE),
                beforeId = stored.getLong(KEY_BEFORE_ID, Long.MAX_VALUE),
                done = stored.getInt(KEY_DONE, 0),
                total = stored.getInt(KEY_TOTAL, 0),
                shared = stored.getInt(KEY_SHARED, 0),
            ),
            stalled = stored.getInt(KEY_STALLED, 0),
            waiting = stored.getBoolean(KEY_WAITING, false),
        )
    }

    /** Stores [entry] as where run [runId] is, in place of whatever any run stored before. */
    fun write(
        runId: UUID,
        entry: Entry,
    ) {
        preferences.edit()
            .putString(KEY_RUN, runId.toString())
            .putString(KEY_PHASE, entry.position.phase.name)
            .putLong(KEY_BEFORE_AT, entry.position.beforeAt)
            .putLong(KEY_BEFORE_ID, entry.position.beforeId)
            .putInt(KEY_DONE, entry.position.done)
            .putInt(KEY_TOTAL, entry.position.total)
            .putInt(KEY_SHARED, entry.position.shared)
            .putInt(KEY_STALLED, entry.stalled)
            .putBoolean(KEY_WAITING, entry.waiting)
            .commit()
    }

    fun clear() {
        preferences.edit().clear().commit()
    }

    /**
     * One run's stored state.
     *
     * @property stalled how many attempts in a row have ended without writing a row.
     * @property waiting whether the last attempt ended on a failure from Health Connect.
     */
    data class Entry(
        val position: HealthConnectBackfillPosition,
        val stalled: Int,
        val waiting: Boolean = false,
    )

    private companion object {
        const val FILE_NAME = "health_connect_backfill"
        const val KEY_RUN = "run_id"
        const val KEY_PHASE = "phase"
        const val KEY_BEFORE_AT = "before_at"
        const val KEY_BEFORE_ID = "before_id"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KEY_SHARED = "shared"
        const val KEY_STALLED = "stalled"
        const val KEY_WAITING = "waiting"
    }
}
