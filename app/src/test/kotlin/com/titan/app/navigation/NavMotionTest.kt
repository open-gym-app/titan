package com.titan.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

/** What each kind of move animates as. */
class NavMotionTest {

    @Test
    fun `switching between two tabs is lateral`() {
        assertEquals(
            NavMotion.LATERAL,
            motionBetween(tab(TopLevelDestination.HOME), tab(TopLevelDestination.SESSIONS)),
        )
    }

    @Test
    fun `pushing a screen inside a tab is forward`() {
        assertEquals(
            NavMotion.FORWARD,
            motionBetween(tab(TopLevelDestination.SESSIONS), tab(TopLevelDestination.SESSIONS)),
        )
    }

    @Test
    fun `entering the session flow is modal`() {
        assertEquals(NavMotion.MODAL, motionBetween(tab(TopLevelDestination.HOME), sessionFlow()))
    }

    @Test
    fun `leaving the session flow is modal`() {
        assertEquals(NavMotion.MODAL, motionBetween(sessionFlow(), tab(TopLevelDestination.HOME)))
    }

    @Test
    fun `moving between two steps of the session flow is forward`() {
        assertEquals(NavMotion.FORWARD, motionBetween(sessionFlow(), sessionFlow()))
    }

    @Test
    fun `opening settings from a tab is forward, not lateral`() {
        assertEquals(NavMotion.FORWARD, motionBetween(tab(TopLevelDestination.HOME), outsideTabs()))
    }

    @Test
    fun `re-tapping the active tab is a reset`() {
        assertEquals(
            NavMotion.RESET,
            motionBetween(
                from = tab(TopLevelDestination.LIBRARY),
                to = tab(TopLevelDestination.LIBRARY),
                sameDestination = true,
            ),
        )
    }

    @Test
    fun `negative - a tab and itself is not lateral`() {
        assertEquals(
            NavMotion.FORWARD,
            motionBetween(tab(TopLevelDestination.STATS), tab(TopLevelDestination.STATS)),
        )
    }

    @Test
    fun `negative - leaving the session flow onto the same destination is still modal`() {
        assertEquals(
            NavMotion.MODAL,
            motionBetween(sessionFlow(), tab(TopLevelDestination.HOME), sameDestination = true),
        )
    }

    @Test
    fun `negative - two destinations outside the tabs are not lateral`() {
        assertEquals(NavMotion.FORWARD, motionBetween(outsideTabs(), outsideTabs()))
    }

    private fun tab(destination: TopLevelDestination) =
        ShellChrome(
            currentTopLevelDestination = destination,
            isInSessionFlow = false,
        )

    private fun sessionFlow() =
        ShellChrome(
            currentTopLevelDestination = null,
            isInSessionFlow = true,
        )

    /** Settings, onboarding — outside the tabs without being the session mode. */
    private fun outsideTabs() =
        ShellChrome(
            currentTopLevelDestination = null,
            isInSessionFlow = false,
        )
}
