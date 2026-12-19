package com.titan.core.ui.component

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.format.formatTimeOfDay
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.time.Duration.Companion.minutes

/** The session row, the tab strip and the training calendar. */
@RunWith(RobolectricTestRunner::class)
class SessionsComponentsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `a session row announces its name, date and three figures as one sentence`() {
        setRow(name = "Push Day · Upper")

        val date = formatSessionDate(LocalDate.of(2026, 4, 28))
        composeTestRule.onNodeWithContentDescription(
            "Push Day · Upper, $date, 52m, 12 sets, 4,820 kg",
        ).assertIsDisplayed()
    }

    @Test
    fun `a session nobody named falls back to the time it started`() {
        setRow(name = null)

        val time = formatTimeOfDay(STARTED_AT)
        composeTestRule.onNodeWithContentDescription("$time, ", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun `a record puts the badge on the row and says so out loud`() {
        setRow(name = "Legs · Heavy", hasRecord = true)

        composeTestRule.onNodeWithContentDescription("Legs · Heavy, PR, personal record, ", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun `a row with nowhere to go takes no click`() {
        composeTestRule.setContent {
            TitanTheme {
                SessionRow(
                    name = "Push Day",
                    startedAt = STARTED_AT,
                    duration = 52.minutes,
                    totalSets = 12,
                    totalVolume = VOLUME,
                    onClick = null,
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Push Day", substring = true)
            .assertHasNoClickAction()
    }

    @Test
    fun `tapping a row reports it`() {
        var clicked = false
        composeTestRule.setContent {
            TitanTheme {
                SessionRow(
                    name = "Push Day",
                    startedAt = STARTED_AT,
                    duration = 52.minutes,
                    totalSets = 12,
                    totalVolume = VOLUME,
                    onClick = { clicked = true },
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Push Day", substring = true).performClick()

        assertTrue(clicked)
    }

    @Test
    fun `a long press reports it, and is offered to a screen reader under its label`() {
        var longClicked = false
        var clicked = false
        composeTestRule.setContent {
            TitanTheme {
                SessionRow(
                    name = "Push Day",
                    startedAt = STARTED_AT,
                    duration = 52.minutes,
                    totalSets = 12,
                    totalVolume = VOLUME,
                    onClick = { clicked = true },
                    onLongClick = { longClicked = true },
                    onLongClickLabel = "Delete session",
                )
            }
        }
        val row = composeTestRule.onNodeWithContentDescription("Push Day", substring = true)

        row.assert(
            SemanticsMatcher("a long press labelled \"Delete session\"") {
                it.config.getOrNull(SemanticsActions.OnLongClick)?.label == "Delete session"
            },
        )
        row.performTouchInput { longClick() }

        assertTrue(longClicked)
        assertFalse(clicked)
    }

    @Test
    fun `a row without a long press offers none`() {
        setRow(name = "Push Day")

        composeTestRule.onNodeWithContentDescription("Push Day", substring = true)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick))
    }

    @Test
    fun `the tab strip marks one tab selected and reports the others`() {
        val selected = mutableListOf<Int>()
        composeTestRule.setContent {
            TitanTheme {
                TitanTabRow(
                    labels = listOf("History", "Templates", "Calendar"),
                    selectedIndex = 0,
                    onSelect = selected::add,
                )
            }
        }

        composeTestRule.onNodeWithText("HISTORY").assertIsSelected()
        composeTestRule.onNodeWithText("CALENDAR").assertIsNotSelected()
        composeTestRule.onNodeWithText("CALENDAR").performClick()

        assertEquals(listOf(2), selected)
    }

    @Test
    fun `an out-of-range selection selects nothing rather than throwing`() {
        composeTestRule.setContent {
            TitanTheme {
                TitanTabRow(
                    labels = listOf("History", "Templates"),
                    selectedIndex = 7,
                    onSelect = {},
                )
            }
        }

        composeTestRule.onNodeWithText("HISTORY").assertIsNotSelected()
    }

    @Test
    fun `a trained day announces its count and opens, and a rest day does neither`() {
        composeTestRule.setContent {
            TitanTheme {
                TrainingCalendar(
                    month = MONTH,
                    days = mapOf(28 to TrainingDay(sessionCount = 2, load = TrainingLoad.HEAVY)),
                    weekStart = DayOfWeek.MONDAY,
                    onDayClick = {},
                )
            }
        }

        composeTestRule.onNodeWithContentDescription(day(28) + ", 2 sessions")
            .assertHasClickAction()
        composeTestRule.onNodeWithContentDescription(day(29) + ", rest day")
            .assertHasNoClickAction()
    }

    @Test
    fun `tapping a trained day reports its date`() {
        val tapped = mutableListOf<LocalDate>()
        composeTestRule.setContent {
            TitanTheme {
                TrainingCalendar(
                    month = MONTH,
                    days = mapOf(28 to TrainingDay(sessionCount = 1, load = TrainingLoad.LIGHT)),
                    weekStart = DayOfWeek.MONDAY,
                    onDayClick = tapped::add,
                )
            }
        }

        composeTestRule.onNodeWithContentDescription(day(28) + ", 1 session").performClick()

        assertEquals(listOf(LocalDate.of(2026, 4, 28)), tapped)
    }

    @Test
    fun `the grid holds exactly the month's days`() {
        composeTestRule.setContent {
            TitanTheme {
                TrainingCalendar(month = MONTH, days = emptyMap(), weekStart = DayOfWeek.MONDAY)
            }
        }

        composeTestRule.onNodeWithContentDescription(day(30) + ", rest day").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(
            formatSessionDate(LocalDate.of(2026, 5, 1)) + ", rest day",
        ).assertDoesNotExist()
    }

    /** A day of the fixture's month, spelled the way the calendar cell spells it. */
    private fun day(dayOfMonth: Int): String = formatSessionDate(MONTH.atDay(dayOfMonth))

    private fun setRow(
        name: String?,
        hasRecord: Boolean = false,
    ) {
        composeTestRule.setContent {
            TitanTheme {
                SessionRow(
                    name = name,
                    startedAt = STARTED_AT,
                    duration = 52.minutes,
                    totalSets = 12,
                    totalVolume = VOLUME,
                    hasRecord = hasRecord,
                    onClick = {},
                )
            }
        }
    }

    private companion object {
        /** 2026-04-28, midday UTC — far enough from midnight to be the 28th in every zone. */
        const val STARTED_AT = 1_777_377_600_000L
        const val VOLUME = 4_820_000_000L

        val MONTH: YearMonth = YearMonth.of(2026, 4)
    }
}
