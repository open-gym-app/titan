package com.titan.core.domain.healthconnect

/**
 * Asks for one session to be written to Health Connect, or taken out of it, later and somewhere
 * else.
 *
 * The callers are the places a session's records go out of date — the finish that closes it
 * out, a rename, a note, a change to its calories (typed, or read from another app), the delete
 * that removes it — and none of them should wait on Health Connect. It is a call into another
 * app's provider: on Android 13 and below that can mean starting the provider's process from
 * cold, and on every version it begins with a call to read the grant, which most users, who never
 * connected Health Connect, answer with a refusal. A workout screen that held the recap back for
 * that would be paying for an integration the user does not use.
 *
 * Not a coroutine launched on some application scope, because of the idle nudge's "Finish now":
 * that finish runs in a process the broadcast may have started from cold, and once the receiver
 * returns nothing keeps the process alive for a write still in flight. The implementation in
 * `:core:data` hands the work to WorkManager, which survives that and retries a provider that
 * failed.
 *
 * Fire and forget: whether anything is written or deleted is decided when the work runs, by
 * [com.titan.core.domain.usecase.SyncToHealthConnectUseCase] and
 * [com.titan.core.domain.usecase.DeleteSessionFromHealthConnectUseCase] — whether it is
 * granted, whether the session is finished, whether it came from Health Connect in the first
 * place. Asking for a session that turns out to need nothing costs one empty run.
 */
interface HealthConnectSyncScheduler {

    /**
     * Writes [sessionId]'s records — the session, its calories and its cardio sets' figures — as
     * they stand when the work runs. A second request for the same session before the first has run replaces it, so a
     * burst of edits ends in one write of the last state.
     */
    fun requestSync(sessionId: Long)

    /**
     * Removes the records Titan wrote for a session the user has deleted: the session, its
     * calories and its cardio sets' figures.
     *
     * The session's row is gone by the time the work runs, so [startedAt] and [finishedAt] travel
     * with the request: the start is the other half of the records' key, the two together are the
     * span the sets' records are read back over, and nothing could read either back.
     *
     * Only for a session Titan wrote. One imported from Health Connect is another app's record,
     * and is never asked for here.
     *
     * Asked for by [com.titan.core.domain.usecase.DeleteSessionUseCase], and again by
     * [com.titan.core.domain.usecase.SyncToHealthConnectUseCase] for records it wrote while the
     * session was being deleted and could not remove itself. A second request for the same session
     * runs the removal again from the start, even over one already running, since that one may
     * have gone past the records the second is for.
     */
    fun requestDelete(
        sessionId: Long,
        startedAt: Long,
        finishedAt: Long,
    )
}
