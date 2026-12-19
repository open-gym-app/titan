package com.titan.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** One lift's progression chart, over every session it appears in. */
@RunWith(AndroidJUnit4::class)
class ExerciseProgressionBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun chartRender() =
        benchmarkRule.measureRepeated(
            packageName = TargetApp.PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.DEFAULT,
            iterations = ITERATIONS,
            setupBlock = {
                seedTargetHistory()
                restartOnHome()
                openExerciseChooser()
            },
        ) {
            device.awaitTag(TargetApp.EXERCISE_CHOOSER, "the exercise chooser")
                .awaitDescendant(
                    By.textStartsWith(TargetApp.SEEDED_EXERCISE_PREFIX),
                    "a seeded exercise in the chooser",
                )
                .click()

            device.awaitTag(TargetApp.EXERCISE_PROGRESSION_CHART, "the progression chart")
        }

    /** Stats tab, explore row, and stop at the list of lifts. */
    private fun MacrobenchmarkScope.openExerciseChooser() {
        device.selectTab(
            tabTag = TargetApp.STATS_TAB,
            contentTag = TargetApp.STATS_OVERVIEW,
            description = "the stats hub",
        )
        device.awaitTag(TargetApp.STATS_OVERVIEW, "the stats hub")
            .scrollUntil(Direction.DOWN, Until.findObject(By.res(TargetApp.STATS_EXPLORE_EXERCISE)))
        device.awaitTag(TargetApp.STATS_EXPLORE_EXERCISE, "the exercise progression row").click()
        device.awaitTag(TargetApp.EXERCISE_CHOOSER, "the exercise chooser")
    }

    private companion object {
        const val ITERATIONS = 10
    }
}
