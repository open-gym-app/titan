package com.titan.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Cold start to first frame, twice: with nothing precompiled, and with the committed Baseline Profile. */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    /** The floor: a fresh install on a phone that has never run the app. */
    @Test
    fun startupNoCompilation() = measureStartup(CompilationMode.None())

    /** The same launch with the committed profile installed. */
    @Test
    fun startupWithBaselineProfile() =
        measureStartup(CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require))

    private fun measureStartup(compilationMode: CompilationMode) =
        benchmarkRule.measureRepeated(
            packageName = TargetApp.PACKAGE_NAME,
            metrics = listOf(StartupTimingMetric()),
            compilationMode = compilationMode,
            startupMode = StartupMode.COLD,
            iterations = ITERATIONS,
            setupBlock = {
                seedTargetHistory()
                pressHome()
            },
        ) {
            startActivityAndWait()
        }

    private companion object {
        /** Ten launches per compilation mode. */
        const val ITERATIONS = 10
    }
}
