package com.titan.core.testing

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.isRoot
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityCheckOptions
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityChecker
import com.github.takahirom.roborazzi.checkRoboAccessibility
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckPreset
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResultUtils.matchesCheck
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResultUtils.matchesElements
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityViewCheckResult
import com.google.android.apps.common.testing.accessibility.framework.checks.TouchTargetSizeCheck
import com.google.android.apps.common.testing.accessibility.framework.uielement.ViewHierarchyElement
import org.hamcrest.Description
import org.hamcrest.Matcher
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.anyOf
import org.hamcrest.Matchers.anything
import org.hamcrest.Matchers.not
import org.hamcrest.TypeSafeMatcher

/** The Accessibility Test Framework, as this project runs it. */
@OptIn(ExperimentalRoborazziApi::class)
object AccessibilityChecks {

    /**
     * The checks the device Scanner runs, at its own severity: an ATF `ERROR` fails the test and a `WARNING` is logged.
     *
     * @param suppressions findings a particular test accepts on top of [ACCEPTED_DEVIATIONS].
     */
    fun options(
        suppressions: Matcher<in AccessibilityViewCheckResult> = nothing(),
    ): RoborazziATFAccessibilityCheckOptions =
        RoborazziATFAccessibilityCheckOptions(
            checker = RoborazziATFAccessibilityChecker(
                preset = AccessibilityCheckPreset.LATEST,
                suppressions = anyOf(ACCEPTED_DEVIATIONS, suppressions),
            ),
            failureLevel = RoborazziATFAccessibilityChecker.CheckLevel.Error,
        )

    /** Suppress nothing. */
    fun nothing(): Matcher<in AccessibilityViewCheckResult> = not(anything())

    /** The training calendar's day cells, and their size alone. */
    private val CALENDAR_DAY_SIZE: Matcher<AccessibilityViewCheckResult> = allOf(
        matchesCheck(TouchTargetSizeCheck::class.java),
        matchesElements(hasTestTag("calendar:day")),
    )

    /** Every finding the project accepts. */
    val ACCEPTED_DEVIATIONS: Matcher<AccessibilityViewCheckResult> = anyOf(CALENDAR_DAY_SIZE)

    /** A Compose `testTag`, as ATF sees it on the node the finding is about. */
    private fun hasTestTag(tag: String): Matcher<ViewHierarchyElement> =
        object : TypeSafeMatcher<ViewHierarchyElement>() {
            override fun matchesSafely(item: ViewHierarchyElement): Boolean = item.testTag?.toString() == tag

            override fun describeTo(description: Description) {
                description.appendText("an element with test tag ").appendValue(tag)
            }
        }
}

/**
 * Fails the test on any ATF error under this node — what a screen test calls on `onRoot()` after driving the UI
 * somewhere no preview goes: a row swiped into its delete state, a filter applied, a field left invalid.
 */
@OptIn(ExperimentalRoborazziApi::class)
fun SemanticsNodeInteraction.assertAccessible(
    suppressions: Matcher<in AccessibilityViewCheckResult> = AccessibilityChecks.nothing(),
) {
    checkRoboAccessibility(roborazziATFAccessibilityCheckOptions = AccessibilityChecks.options(suppressions))
}

/** [assertAccessible] over every window the test has composed. */
@OptIn(ExperimentalRoborazziApi::class)
fun SemanticsNodeInteractionsProvider.assertAllRootsAccessible(
    suppressions: Matcher<in AccessibilityViewCheckResult> = AccessibilityChecks.nothing(),
) {
    val roots = onAllNodes(isRoot())
    roots.fetchSemanticsNodes().indices.forEach { index -> roots[index].assertAccessible(suppressions) }
}
