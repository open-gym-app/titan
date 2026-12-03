package com.titan.core.ui.component.titan

import android.content.Context
import android.content.res.Configuration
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
import androidx.test.core.app.ApplicationProvider
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanVital
import com.titan.core.ui.R
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class TitanComponentsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `a low vital says LOW in words as well as in colour, and says it aloud`() {
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) { TitanVitalRow(TitanVital.FUEL, value = 22, alert = true) }
        }

        composeTestRule.onNodeWithContentDescription("Fuel, low, 22 of 100").assertExists()
    }

    @Test
    fun `a vital that is not alerting reads its value`() {
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) { TitanVitalRow(TitanVital.ENERGY, value = 80, alert = false) }
        }

        composeTestRule.onNodeWithContentDescription("Energy, 80 of 100").assertExists()
    }

    @Test
    fun `with reduced motion the bar is at its value from the first frame`() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) { TitanVitalRow(TitanVital.SPIRIT, value = 55, alert = false) }
        }

        composeTestRule.onNodeWithContentDescription("Spirit, 55 of 100")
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
            TitanTheme(reducedMotion = false) { TitanVitalRow(TitanVital.SPIRIT, value = 55, alert = false) }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        val start = progressOf("Spirit, 55 of 100")

        composeTestRule.mainClock.advanceTimeBy(1_000)

        assertEquals(0f, start, 1f)
        assertEquals(55f, progressOf("Spirit, 55 of 100"), 0.01f)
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
    fun `in every locale an option says the words drawn on it`() {
        val base: Context = ApplicationProvider.getApplicationContext()
        listOf("en", "fr", "es", "pt-BR").forEach { tag ->
            val config = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
            val res = base.createConfigurationContext(config).resources
            listOf(
                res.getString(R.string.titan_activity_now) to res.getString(R.string.titan_activity_now_description),
                res.getString(R.string.titan_activity_cost, 12) to
                    res.getString(R.string.titan_activity_cost_description, 12),
                res.getString(R.string.titan_activity_needs, 20) to
                    res.getString(R.string.titan_activity_needs_description, 20),
                res.getString(R.string.titan_activity_refills) to
                    res.getString(R.string.titan_activity_refills_description),
            ).forEach { (drawn, spoken) ->
                assertTrue("$tag: \"$spoken\" does not contain \"$drawn\"", scanned(spoken).contains(scanned(drawn)))
            }
        }
    }

    @Test
    fun `the option being done is selected and says now`() {
        composeTestRule.setContent {
            TitanTheme { TitanActivityOption(TitanActivity.TRAIN, TitanOptionState.Now, {}) }
        }

        composeTestRule.onNodeWithContentDescription("Train, doing it now").assertIsSelected()
    }

    @Test
    fun `an unaffordable option is still listed, does nothing, and says what it needs`() {
        var taps = 0
        composeTestRule.setContent {
            TitanTheme { TitanActivityOption(TitanActivity.SPAR, TitanOptionState.Unaffordable(20), { taps++ }) }
        }

        composeTestRule.onNodeWithContentDescription("Spar, needs 20 energy")
            .assertIsNotEnabled()
            .assertHeightIsAtLeast(MIN_TOUCH_TARGET)
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(0, taps)
    }

    @Test
    fun `an available option says what it costs, and rest says it refills`() {
        composeTestRule.setContent {
            TitanTheme {
                androidx.compose.foundation.layout.Column {
                    TitanActivityOption(TitanActivity.SWIM, TitanOptionState.Available(12), {})
                    TitanActivityOption(TitanActivity.REST, TitanOptionState.Available(0), {})
                }
            }
        }

        composeTestRule.onNodeWithContentDescription("Swim, costs 12 energy").assertExists()
        composeTestRule.onNodeWithContentDescription("Rest, refills energy").assertExists()
    }

    @Test
    fun `an effect chip reads as a sentence`() {
        composeTestRule.setContent { TitanTheme { TitanEffectChip(TitanVital.FUEL, 40) } }

        composeTestRule.onNodeWithContentDescription("plus 40 Fuel").assertExists()
    }

    private fun progressOf(description: String): Float =
        composeTestRule.onNodeWithContentDescription(description).fetchSemanticsNode()
            .config[SemanticsProperties.ProgressBarRangeInfo].current

    /** Text as Accessibility Scanner's `UnexposedTextCheck` compares it: no case, no punctuation. */
    private fun scanned(text: String): String = text.lowercase().filter(Char::isLetterOrDigit)

    private companion object {
        val Color0 = androidx.compose.ui.graphics.Color.Gray
    }
}
