package com.titan.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Writes `app/src/main/baselineProfiles/baseline-prof.txt`. */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun generate() =
        baselineProfileRule.collect(
            packageName = TargetApp.PACKAGE_NAME,
            includeInStartupProfile = false,
        ) {
            seedTargetHistory()

            pressHome()
            startActivityAndWait()

            val history = device.selectTab(
                tabTag = TargetApp.SESSIONS_TAB,
                contentTag = TargetApp.SESSIONS_HISTORY_LIST,
                description = "the sessions history",
            )
            device.flingThrough(history, items = PROFILED_SCROLL_ITEMS)

            device.selectTab(
                tabTag = TargetApp.STATS_TAB,
                contentTag = TargetApp.STATS_OVERVIEW,
                description = "the stats hub",
            )
            device.awaitTag(TargetApp.STATS_VOLUME_HERO, "the volume hero")
            device.awaitTag(TargetApp.STATS_OVERVIEW, "the stats hub")
                .scrollUntil(Direction.DOWN, Until.findObject(By.res(TargetApp.STATS_EXPLORE_EXERCISE)))
        }

    private companion object {
        /** A shorter fling than the benchmark's thirty rows. */
        const val PROFILED_SCROLL_ITEMS = 10
    }
}
