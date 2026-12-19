package com.titan.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The Sessions tab at 1,000 sessions: the first page, and a fling through it. */
@RunWith(AndroidJUnit4::class)
class SessionsListBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    /** Opening the tab: the twenty rows of the newest month, drawn over a three-year history. */
    @Test
    fun firstPage() =
        benchmarkRule.measureRepeated(
            packageName = TargetApp.PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.DEFAULT,
            iterations = ITERATIONS,
            setupBlock = {
                seedTargetHistory()
                restartOnHome()
            },
        ) {
            device.selectTab(
                tabTag = TargetApp.SESSIONS_TAB,
                contentTag = TargetApp.SESSIONS_HISTORY_LIST,
                description = "the sessions history",
            )
            device.awaitObject(
                By.res(TargetApp.SESSIONS_HISTORY_LIST).hasChild(By.clickable(true)),
                "a session row",
            )
        }

    /** Thirty rows under a thumb. */
    @Test
    fun scroll() =
        benchmarkRule.measureRepeated(
            packageName = TargetApp.PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.DEFAULT,
            iterations = ITERATIONS,
            setupBlock = {
                seedTargetHistory()
                restartOnHome()
                device.selectTab(
                    tabTag = TargetApp.SESSIONS_TAB,
                    contentTag = TargetApp.SESSIONS_HISTORY_LIST,
                    description = "the sessions history",
                )
            },
        ) {
            val list = device.awaitTag(TargetApp.SESSIONS_HISTORY_LIST, "the sessions history")
            device.flingThrough(list, items = SCROLLED_ITEMS)
        }

    private companion object {
        const val ITERATIONS = 10

        /** The fling length, in rows. */
        const val SCROLLED_ITEMS = 30
    }
}
