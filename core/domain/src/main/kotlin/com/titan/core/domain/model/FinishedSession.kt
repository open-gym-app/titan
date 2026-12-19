package com.titan.core.domain.model

/**
 * What [com.titan.core.domain.usecase.FinishSessionUseCase] hands back: the session's own closing state, and everything
 * finishing it moved.
 *
 * @property state the published [SessionState.Finished], summary and all.
 * @property progression what the cascade did, or null when no cascade was wired to run — see
 *   [com.titan.core.domain.usecase.FinishSessionUseCase]'s `completeSession`.
 */
data class FinishedSession(
    val state: SessionState.Finished,
    val progression: SessionProgression?,
) {

    /** The session's figures — [SessionState.Finished.summary], reached without the hop. */
    val summary: SessionSummary get() = state.summary
}
