package com.titan.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The Stats hub, drawn over three years of history. */
@RunWith(AndroidJUnit4::class)
class StatsBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun overviewRender() =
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
                tabTag = TargetApp.STATS_TAB,
                contentTag = TargetApp.STATS_OVERVIEW,
                description = "the stats hub",
            )
            device.awaitTag(TargetApp.STATS_VOLUME_HERO, "the volume hero")
        }

    private companion object {
        const val ITERATIONS = 10
    }
}
