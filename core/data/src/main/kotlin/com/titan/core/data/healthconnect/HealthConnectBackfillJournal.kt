package com.titan.core.data.healthconnect

import android.content.Context
import com.titan.core.domain.healthconnect.HealthConnectBackfillPhase
import com.titan.core.domain.healthconnect.HealthConnectBackfillPosition
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where the run sharing past data with Health Connect has got to, kept on disk so an attempt that
 * ends part way — the process killed, WorkManager stopping the job at its time limit, a rate limit
 * waited out — resumes after the last batch it finished instead of from the newest workout again.
 *
 * ### Why not WorkManager's own progress
 *
 * A worker cannot read the progress it published, and WorkManager drops it when an attempt ends.
 * Nor the work's input, which is fixed when the work is enqueued. So the position is written here
 * after every batch, under the id of the work it belongs to: a new run — the user starting again
 * after a cancel — has a new id and starts from the top, which rewrites what the first run sent
 * in place rather than adding to it.
 *
 * ### Why SharedPreferences
 *
 * One small record, written by one worker and read back by it and by the screen, never observed:
 * the screen hears of changes through WorkManager's own record and reads this only to say how far
 * a waiting run had got. `commit` rather than `apply`, so a position is on disk before the next
 * batch is written; the job calls it off the main thread.
 *
 * The keys are persisted, so they are literals; a renamed key strands one run's position, which
 * then starts from the top — harmless, since every write is keyed by its row.
 */
@Singleton
class HealthConnectBackfillJournal @Inject constructor(@param:ApplicationContext private val context: Context) {

    private val preferences by lazy { context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE) }

    /**
     * The position the run [runId] last stored, with its count of stalled attempts and whether it
     * is waiting on Health Connect, or null.
     */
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

    /** Forgets every position: a run that ended has nothing to resume. */
    fun clear() {
        preferences.edit().clear().commit()
    }

    /**
     * One run's stored state.
     *
     * @property stalled how many attempts in a row have ended without writing a row — what lets the
     *   job give up on a provider that keeps failing, while a run that is getting somewhere between
     *   failures carries on.
     * @property waiting whether the last attempt ended on a failure from Health Connect — its rate
     *   limit, or a call that failed — which the next one waits out. False for an attempt that
     *   ended otherwise: WorkManager stopping it at its time limit, or the process dying, is not
     *   Health Connect holding the run back, and the screen does not say it is.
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
