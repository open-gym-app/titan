package com.titan.core.ui.component.titan

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.titan.core.domain.model.Gear
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TitanComponentsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `low fuel says LOW in words as well as in colour, and says it aloud`() {
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) { TitanFuelRow(value = 22, low = true) }
        }

        composeTestRule.onNodeWithContentDescription("Fuel, low, 22 of 100").assertExists()
    }

    @Test
    fun `fuel that is not low reads its value`() {
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) { TitanFuelRow(value = 80, low = false) }
        }

        composeTestRule.onNodeWithContentDescription("Fuel, 80 of 100").assertExists()
    }

    @Test
    fun `with reduced motion the bar is at its value from the first frame`() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) { TitanFuelRow(value = 55, low = false) }
        }

        composeTestRule.onNodeWithContentDescription("Fuel, 55 of 100")
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ProgressBarRangeInfo,
                    ProgressBarRangeInfo(55f, 0f..100f),
                ),
            )
    }

    @Test
    fun `with motion the bar counts up to its value`() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            TitanTheme(reducedMotion = false) { TitanFuelRow(value = 55, low = false) }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        val start = progressOf("Fuel, 55 of 100")

        composeTestRule.mainClock.advanceTimeBy(1_000)

        assertEquals(0f, start, 1f)
        assertEquals(55f, progressOf("Fuel, 55 of 100"), 0.01f)
    }

    @Test
    fun `an item tile says its name, its count and its state, and is a 48dp target`() {
        var taps = 0
        composeTestRule.setContent {
            TitanTheme {
                TitanItemTile(
                    TitanIcons.food("steak"),
                    "Steak",
                    "×1",
                    "1 left",
                    TitanItemState.NEW,
                    Color0,
                    Color0,
                    { taps++ },
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Steak, 1 left, New")
            .assertHeightIsAtLeast(MIN_TOUCH_TARGET)
            .performClick()
        assertEquals(1, taps)
    }

    @Test
    fun `a worn tile is selected, so it is not conveyed by the rule alone`() {
        composeTestRule.setContent {
            TitanTheme {
                TitanItemTile(
                    TitanIcons.of(Gear.HEADBAND),
                    "Headband",
                    "Worn",
                    "worn",
                    TitanItemState.WORN,
                    Color0,
                    Color0,
                    {},
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Headband, worn").assertIsSelected()
    }

    @Test
    fun `a worn tile still shows and speaks its slot, with the worn state beside it`() {
        composeTestRule.setContent {
            TitanTheme {
                TitanItemTile(
                    TitanIcons.of(Gear.CROWN),
                    "Crown",
                    "Head",
                    "Head",
                    TitanItemState.WORN,
                    Color0,
                    Color0,
                    {},
                )
            }
        }

        // The tile is one node: its drawn lines are read only through what it speaks.
        composeTestRule.onNodeWithContentDescription("Crown, Head, Worn").assertIsSelected()
    }

    @Test
    fun `an empty tile is a disabled button that does nothing`() {
        var taps = 0
        composeTestRule.setContent {
            TitanTheme {
                TitanItemTile(
                    TitanIcons.food("rice"),
                    "Rice",
                    "×0",
                    "0 left",
                    TitanItemState.EMPTY,
                    Color0,
                    Color0,
                    { taps++ },
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Rice, 0 left")
            .assertIsNotEnabled()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(0, taps)
    }

    @Test
    fun `a tile with nothing to do is not a button`() {
        composeTestRule.setContent {
            TitanTheme {
                TitanItemTile(
                    TitanIcons.of(Gear.HEADBAND),
                    "Headband",
                    "Owned",
                    "owned",
                    TitanItemState.STOCKED,
                    Color0,
                    Color0,
                    onClick = null,
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Headband, owned")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))
    }

    @Test
    fun `an effect chip reads as a sentence`() {
        composeTestRule.setContent { TitanTheme { TitanEffectChip(40) } }

        composeTestRule.onNodeWithContentDescription("plus 40 Fuel").assertExists()
    }

    private fun progressOf(description: String): Float =
        composeTestRule.onNodeWithContentDescription(description).fetchSemanticsNode()
            .config[SemanticsProperties.ProgressBarRangeInfo].current

    private companion object {
        val Color0 = androidx.compose.ui.graphics.Color.Gray
    }
}
