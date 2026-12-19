package com.titan.app.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.navigation.NavBackStackEntry

/** What a move between two destinations means. */
internal enum class NavMotion {
    /** A sideways move between peers: one tab to another. */
    LATERAL,

    /** A step down or back up a hierarchy: a list to its detail, a flow's step to the next. */
    FORWARD,

    /** Into or out of a mode that owns the whole screen: the session flow. */
    MODAL,

    /** A destination replacing itself. */
    RESET,
}

/**
 * Classifies a move from the chrome each end of it implies.
 *
 * @param sameDestination both ends are the same destination, which is a destination being torn down and rebuilt in
 *   place.
 */
internal fun motionBetween(
    from: ShellChrome,
    to: ShellChrome,
    sameDestination: Boolean = false,
): NavMotion =
    when {
        from.isInSessionFlow != to.isInSessionFlow -> NavMotion.MODAL

        sameDestination -> NavMotion.RESET

        from.currentTopLevelDestination != to.currentTopLevelDestination &&
            from.currentTopLevelDestination != null &&
            to.currentTopLevelDestination != null -> NavMotion.LATERAL

        else -> NavMotion.FORWARD
    }

/** A tab switch is a jump, not a journey. */
private const val LATERAL_MS = 150

/** A push. */
private const val FORWARD_MS = 300

/** A mode change. */
private const val MODAL_MS = 350

/** How far the screen being left behind travels during a push, as a fraction of the width. */
private const val PARALLAX_DIVISOR = 4

private fun AnimatedContentTransitionScope<NavBackStackEntry>.motion(): NavMotion =
    motionBetween(
        from = ShellChrome.of(initialState.destination),
        to = ShellChrome.of(targetState.destination),
        sameDestination = initialState.destination.id == targetState.destination.id,
    )

/** Arriving somewhere new. */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.enter(): EnterTransition =
    when (motion()) {
        NavMotion.LATERAL -> fadeIn(tween(LATERAL_MS))

        NavMotion.FORWARD -> slideInHorizontally(tween(FORWARD_MS)) { width -> width } +
            fadeIn(tween(FORWARD_MS))

        NavMotion.MODAL -> slideInVertically(tween(MODAL_MS)) { height -> height }

        NavMotion.RESET -> EnterTransition.None
    }

/** Leaving somewhere that stays on the back stack, to be returned to. */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.exit(): ExitTransition =
    when (motion()) {
        NavMotion.LATERAL -> fadeOut(tween(LATERAL_MS))

        NavMotion.FORWARD ->
            slideOutHorizontally(tween(FORWARD_MS)) { width -> -width / PARALLAX_DIVISOR } +
                fadeOut(tween(FORWARD_MS))

        NavMotion.MODAL -> fadeOut(tween(MODAL_MS))

        NavMotion.RESET -> ExitTransition.None
    }

/** Coming back to somewhere that was left on the back stack. */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.popEnter(): EnterTransition =
    when (motion()) {
        NavMotion.LATERAL -> fadeIn(tween(LATERAL_MS))

        NavMotion.FORWARD ->
            slideInHorizontally(tween(FORWARD_MS)) { width -> -width / PARALLAX_DIVISOR } +
                fadeIn(tween(FORWARD_MS))

        NavMotion.MODAL -> fadeIn(tween(MODAL_MS))

        NavMotion.RESET -> EnterTransition.None
    }

/** Being popped off the back stack for good. */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.popExit(): ExitTransition =
    when (motion()) {
        NavMotion.LATERAL -> fadeOut(tween(LATERAL_MS))

        NavMotion.FORWARD -> slideOutHorizontally(tween(FORWARD_MS)) { width -> width } +
            fadeOut(tween(FORWARD_MS))

        NavMotion.MODAL -> slideOutVertically(tween(MODAL_MS)) { height -> height }

        NavMotion.RESET -> ExitTransition.None
    }
