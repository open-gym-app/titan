package com.titan.feature.home

/** Everything the home screen can report. */
sealed interface HomeEvent {

    /** The banner's Discard was tapped. */
    data object DiscardRequested : HomeEvent

    /** The question was answered yes. */
    data object DiscardConfirmed : HomeEvent

    /** The question was dismissed — the back gesture, the scrim, or "Keep training". */
    data object DiscardDismissed : HomeEvent

    /** The snackbar has been shown. */
    data object MessageShown : HomeEvent
}
