package com.titan.core.testing

import androidx.compose.ui.test.junit4.ComposeContentTestRule
import com.github.takahirom.roborazzi.AndroidComposePreviewTester
import com.github.takahirom.roborazzi.ComposePreviewTester
import com.github.takahirom.roborazzi.ComposePreviewTester.TestParameter.JUnit4TestParameter.AndroidPreviewJUnit4TestParameter
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziComposeCaptureOption
import com.github.takahirom.roborazzi.captureRoboImage

/**
 * The tester behind every generated `@Preview` test: a screenshot, and the Accessibility Test Framework over the same
 * frame.
 */
@OptIn(ExperimentalRoborazziApi::class)
class AccessibleComposePreviewTester : ComposePreviewTester<AndroidPreviewJUnit4TestParameter> {

    /**
     * Scanning is Roborazzi's, untouched: what the plugin was told to scan, it scans, and the only thing this class
     * changes is what happens once a preview is composed.
     */
    override fun testParameters(): List<AndroidPreviewJUnit4TestParameter> =
        AndroidComposePreviewTester().testParameters()

    override fun test(testParameter: AndroidPreviewJUnit4TestParameter) {
        AndroidComposePreviewTester(capturer = AccessibilityCheckingCapturer(testParameter.composeTestRule))
            .test(testParameter)
    }
}

/** Roborazzi's default capture with [AccessibilityCheckOption] appended to its options. */
@OptIn(ExperimentalRoborazziApi::class)
private class AccessibilityCheckingCapturer(private val composeTestRule: ComposeContentTestRule) :
    AndroidComposePreviewTester.Capturer {

    override fun capture(parameter: AndroidComposePreviewTester.CaptureParameter) {
        parameter.preview.captureRoboImage(
            filePath = parameter.filePath,
            roborazziOptions = parameter.roborazziOptions,
            roborazziComposeOptions = parameter.roborazziComposeOptions
                .builder()
                .addOption(AccessibilityCheckOption(composeTestRule))
                .build(),
        )
    }
}

/** Runs [AccessibilityChecks] over the whole composed window just before it is screenshotted. */
@OptIn(ExperimentalRoborazziApi::class)
private class AccessibilityCheckOption(private val composeTestRule: ComposeContentTestRule) :
    RoborazziComposeCaptureOption {

    override fun beforeCapture() {
        composeTestRule.assertAllRootsAccessible()
    }

    override fun afterCapture() = Unit
}
