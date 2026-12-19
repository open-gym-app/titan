package com.titan.benchmark

import android.net.Uri
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

/**
 * Puts the 1,000-session / 50,000-set history behind the app, and returns the `workout_set` count the app reports back.
 */
internal fun seedTargetHistory(): Int {
    val context = InstrumentationRegistry.getInstrumentation().context
    val result = context.contentResolver.call(
        Uri.parse("content://${TargetApp.SEED_AUTHORITY}"),
        TargetApp.SEED_METHOD,
        null,
        null,
    )

    checkNotNull(result) {
        "The app did not answer on content://${TargetApp.SEED_AUTHORITY}. Install the " +
            "`benchmark` build type of :app — `BenchmarkSeedProvider` exists in no other."
    }
    return result.getInt(TargetApp.SEED_RESULT_SET_COUNT)
}

/** Waits for [selector], failing with a message that names what was missing. */
internal fun UiDevice.awaitObject(
    selector: BySelector,
    description: String,
): UiObject2 {
    wait(Until.hasObject(selector), TargetApp.UI_TIMEOUT_MS)
    return checkNotNull(findObject(selector)) {
        "$description did not appear within ${TargetApp.UI_TIMEOUT_MS}ms ($selector)"
    }
}

/** Waits for the node tagged [tag]. */
internal fun UiDevice.awaitTag(
    tag: String,
    description: String,
): UiObject2 = awaitObject(By.res(tag), description)

/** Waits for [selector] inside this node, failing with a message that names what was missing. */
internal fun UiObject2.awaitDescendant(
    selector: BySelector,
    description: String,
): UiObject2 =
    checkNotNull(wait(Until.findObject(selector), TargetApp.UI_TIMEOUT_MS)) {
        "$description did not appear within ${TargetApp.UI_TIMEOUT_MS}ms ($selector)"
    }

/** Presses a bottom-bar tab and waits for the pane behind it. */
internal fun UiDevice.selectTab(
    tabTag: String,
    contentTag: String,
    description: String,
): UiObject2 {
    awaitTag(tabTag, "the $description tab").click()
    return awaitTag(contentTag, description)
}

/** Opens the app on the tabs, from cold, without measuring it. */
internal fun MacrobenchmarkScope.restartOnHome() {
    killProcess()
    startActivityAndWait()
}

/** Flings [list] far enough to pass roughly [items] rows, then waits for the frames to land. */
internal fun UiDevice.flingThrough(
    list: UiObject2,
    items: Int,
) {
    list.setGestureMargin(displayWidth / GESTURE_MARGIN_DIVISOR)
    repeat(items / ITEMS_PER_FLING) { list.fling(Direction.DOWN) }
    waitForIdle()
}

/** A twelfth of the screen, the margin UiAutomator's own samples use. */
private const val GESTURE_MARGIN_DIVISOR = 12

/** How many rows one fling is counted as covering. */
private const val ITEMS_PER_FLING = 10
