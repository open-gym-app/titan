package com.titan.core.ui.component

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** The week as seven cells that are each on or off. */
@RunWith(RobolectricTestRunner::class)
class WeekdayPickerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val toggles = mutableListOf<Pair<DayOfWeek, Boolean>>()

    @Test
    fun `every day is drawn, announcing its full name and its state`() {
        setPicker(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))

        DayOfWeek.entries.forEach { day ->
            val node = composeTestRule.onNodeWithContentDescription(day.name())
            if (day in setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)) {
                node.assertIsOn()
            } else {
                node.assertIsOff()
            }
        }
    }

    @Test
    fun `tapping an off day asks for it to be turned on`() {
        setPicker(setOf(DayOfWeek.MONDAY))

        composeTestRule.onNodeWithContentDescription(DayOfWeek.THURSDAY.name()).performClick()

        assertEquals(listOf(DayOfWeek.THURSDAY to true), toggles)
    }

    @Test
    fun `the last chosen day can still be cleared`() {
        setPicker(setOf(DayOfWeek.MONDAY))

        composeTestRule.onNodeWithContentDescription(DayOfWeek.MONDAY.name()).performClick()

        assertEquals(listOf(DayOfWeek.MONDAY to false), toggles)
    }

    @Test
    fun `a disabled picker still says which days are chosen`() {
        setPicker(setOf(DayOfWeek.MONDAY), enabled = false)

        composeTestRule.onNodeWithContentDescription(DayOfWeek.MONDAY.name()).assertIsOn()
        composeTestRule.onNodeWithContentDescription(DayOfWeek.MONDAY.name()).performClick()

        assertEquals(emptyList<Pair<DayOfWeek, Boolean>>(), toggles)
    }

    @Test
    fun `the ambiguous letters really are drawn twice`() {
        setPicker(emptySet())

        composeTestRule.onAllNodesWithText("T").assertCountEquals(2)
        composeTestRule.onAllNodesWithText("S").assertCountEquals(2)
    }

    private fun setPicker(
        selected: Set<DayOfWeek>,
        enabled: Boolean = true,
    ) {
        composeTestRule.setContent {
            TitanTheme {
                WeekdayPicker(
                    selected = selected,
                    onToggle = { day, on -> toggles += day to on },
                    enabled = enabled,
                )
            }
        }
    }

    /** The day as the cell announces it. */
    private fun DayOfWeek.name(): String = getDisplayName(TextStyle.FULL, Locale.US)
}
