package com.titan.feature.history.sessions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.titan.core.ui.component.TrainingDay
import com.titan.core.ui.component.TrainingLoad
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.test.TitanTestTags
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.YearMonth
import kotlin.time.Duration.Companion.minutes

/** The sessions screen, driven from hand-built states. */
@RunWith(RobolectricTestRunner::class)
class SessionsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<SessionsEvent>()
    private val opened = mutableListOf<Long>()
    private val openedTemplates = mutableListOf<Long>()
    private var started = 0
    private var newTemplates = 0

    @Test
    fun `a populated history draws its months and its rows`() {
        setContent(populated())

        composeTestRule.onNodeWithText("APRIL 2026 · 2").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Push Day · Upper", substring = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Leg Day", substring = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("2 SESSIONS").assertIsDisplayed()
    }

    @Test
    fun `tapping a row opens that session`() {
        setContent(populated())

        composeTestRule.onNodeWithContentDescription("Push Day · Upper", substring = true)
            .performClick()

        assertEquals(listOf(1L), opened)
    }

    @Test
    fun `scrolling past the middle of the shown sessions asks for more, once, while older ones match`() {
        val row = populated().months.first().sessions.first()
        val month = populated().months.first().copy(sessions = List(60) { row.copy(id = it + 1L) })
        var state by mutableStateOf(populated().copy(months = listOf(month), hasMore = true))
        composeTestRule.setContent {
            TitanTheme { SessionsScreen(state, onEvent = events::add, onSessionClick = {}, onStartSession = {}) }
        }
        composeTestRule.waitForIdle()
        assertEquals(emptyList<SessionsEvent>(), events)

        composeTestRule.onNodeWithTag(TitanTestTags.SESSIONS_HISTORY_LIST).performScrollToIndex(45)
        composeTestRule.waitForIdle()
        assertEquals(listOf(SessionsEvent.MoreSessionsNeeded(shown = 60)), events)

        state = state.copy(months = listOf(month.copy(sessions = month.sessions.dropLast(1))), hasMore = false)
        composeTestRule.waitForIdle()
        assertEquals(listOf(SessionsEvent.MoreSessionsNeeded(shown = 60)), events)
    }

    @Test
    fun `long-pressing a row asks to delete that session`() {
        setContent(populated())

        composeTestRule.onNodeWithContentDescription("Leg Day", substring = true)
            .performTouchInput { longClick() }

        assertEquals(listOf(SessionsEvent.SessionDeleteRequested(2)), events)
        assertEquals(emptyList<Long>(), opened)
    }

    @Test
    fun `the delete dialog names the session and says what goes and what stays`() {
        setContent(
            populated().copy(
                sessionDeletion = SessionDeletion(1, "Push Day · Upper", middayOn(APRIL_28), isImported = false),
            ),
        )

        composeTestRule.onNodeWithText("Delete “Push Day · Upper”?").assertIsDisplayed()
        composeTestRule.onNodeWithText("XP, achievements and quests stay.", substring = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("If Titan wrote it to Health Connect, it is deleted there too.")
            .assertIsDisplayed()

        composeTestRule.onNodeWithText("Delete").performClick()
        composeTestRule.onNodeWithText("Cancel").performClick()
        assertEquals(listOf(SessionsEvent.SessionDeleteConfirmed, SessionsEvent.SessionDeleteDismissed), events)
    }

    @Test
    fun `an imported session's dialog says it stays in Health Connect`() {
        setContent(
            populated().copy(sessionDeletion = SessionDeletion(2, null, middayOn(APRIL_10), isImported = true)),
        )

        composeTestRule.onNodeWithText(
            "It stays in Health Connect and will not be imported again.",
        ).assertIsDisplayed()
    }

    @Test
    fun `a delete in flight holds both buttons`() {
        setContent(
            populated().copy(
                sessionDeletion = SessionDeletion(1, "Push Day · Upper", middayOn(APRIL_28), false, isDeleting = true),
            ),
        )

        composeTestRule.onNodeWithText("Delete").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Cancel").assertIsNotEnabled()
    }

    @Test
    fun `an empty history offers the way to fill it`() {
        setContent(SessionsUiState(isLoading = false, isLoadingTemplates = false))

        composeTestRule.onNodeWithText("No sessions yet").assertIsDisplayed()
        composeTestRule.onNodeWithText("START A SESSION").performClick()

        assertEquals(1, started)
    }

    @Test
    fun `nothing is drawn while the read is still in flight`() {
        setContent(SessionsUiState(isLoading = true))

        composeTestRule.onNodeWithText("No sessions yet").assertDoesNotExist()
    }

    @Test
    fun `a filtered history that matches nothing offers the way back`() {
        setContent(populated().copy(query = "deadlift", months = emptyList(), matchCount = 0))

        composeTestRule.onNodeWithText("Nothing in that window").assertIsDisplayed()
        composeTestRule.onNodeWithText("CLEAR FILTERS").performClick()

        assertEquals(listOf(SessionsEvent.SearchAndFiltersCleared), events)
    }

    @Test
    fun `the header counts what survived the filters`() {
        setContent(populated().copy(query = "push", matchCount = 1))

        composeTestRule.onNodeWithText("1 OF 2").assertIsDisplayed()
    }

    @Test
    fun `typing in the search box reports every keystroke`() {
        setContent(populated())

        composeTestRule.onNodeWithContentDescription("Search").performClick()
        composeTestRule.onNodeWithText("Search names and notes…").performTextInput("push")

        assertEquals(listOf(SessionsEvent.QueryChanged("push")), events)
    }

    @Test
    fun `closing the search box clears what was in it`() {
        setContent(populated().copy(query = "push", matchCount = 1))

        composeTestRule.onNodeWithContentDescription("Search").performClick()
        composeTestRule.onNodeWithContentDescription("Search").performClick()

        assertEquals(listOf(SessionsEvent.QueryChanged("")), events)
    }

    @Test
    fun `the dates button opens the sheet on the window that is set`() {
        setContent(populated().copy(dateFilter = DateFilter.LastDays(7), matchCount = 1))

        composeTestRule.onNodeWithContentDescription("Dates").performClick()

        composeTestRule.onNodeWithText("LAST 7 DAYS").assertIsDisplayed()
    }

    @Test
    fun `a search and a window together still draw one list`() {
        setContent(
            populated().copy(
                query = "push",
                dateFilter = DateFilter.LastDays(7),
                months = populated().months.take(1),
                matchCount = 1,
            ),
        )

        composeTestRule.onNodeWithText("1 OF 2").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Push Day · Upper", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun `choosing a tab reports it`() {
        setContent(populated())

        composeTestRule.onNodeWithText("CALENDAR").performClick()

        assertEquals(listOf(SessionsEvent.TabSelected(SessionsTab.CALENDAR)), events)
    }

    @Test
    fun `the templates tab lists the templates and counts them`() {
        setContent(populated(tab = SessionsTab.TEMPLATES))

        composeTestRule.onNodeWithText("1 TEMPLATE").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Push Day, 8 ex · ~55m")
            .assertIsDisplayed()
    }

    @Test
    fun `tapping a template row opens its editor`() {
        setContent(populated(tab = SessionsTab.TEMPLATES))

        composeTestRule.onNodeWithContentDescription("Push Day, 8 ex · ~55m")
            .performClick()

        assertEquals(listOf(1L), openedTemplates)
    }

    @Test
    fun `the row's overflow offers rename, duplicate and delete`() {
        setContent(populated(tab = SessionsTab.TEMPLATES))

        composeTestRule.onNodeWithContentDescription("More for Push Day").performClick()
        composeTestRule.onNodeWithText("Rename").performClick()

        assertEquals(listOf(SessionsEvent.TemplateRenameRequested(1)), events)
    }

    @Test
    fun `duplicating proposes a name the ViewModel could not have worded`() {
        setContent(populated(tab = SessionsTab.TEMPLATES))

        composeTestRule.onNodeWithContentDescription("More for Push Day").performClick()
        composeTestRule.onNodeWithText("Duplicate").performClick()

        assertEquals(
            listOf(SessionsEvent.TemplateDuplicateRequested(1, "Push Day (copy)")),
            events,
        )
    }

    @Test
    fun `deleting from the overflow asks rather than deleting`() {
        setContent(populated(tab = SessionsTab.TEMPLATES))

        composeTestRule.onNodeWithContentDescription("More for Push Day").performClick()
        composeTestRule.onNodeWithText("Delete").performClick()

        assertEquals(listOf(SessionsEvent.TemplateDeleteRequested(1)), events)
    }

    @Test
    fun `the delete dialog names the template and says the history survives`() {
        setContent(
            populated(tab = SessionsTab.TEMPLATES).copy(
                templateAction = TemplateAction.Deleting(templateId = 1, name = "Push Day"),
            ),
        )

        composeTestRule.onNodeWithText("Delete “Push Day”?").assertIsDisplayed()
        composeTestRule.onNodeWithText(
            "The sessions you have already logged from it stay exactly where they are.",
        ).assertIsDisplayed()

        composeTestRule.onNodeWithText("Delete").performClick()
        assertEquals(listOf(SessionsEvent.TemplateDeleteConfirmed), events)
    }

    @Test
    fun `the rename dialog draws the name and reports what is typed into it`() {
        setContent(
            populated(tab = SessionsTab.TEMPLATES).copy(
                templateAction = TemplateAction.Naming(
                    templateId = 1,
                    kind = TemplateNaming.RENAME,
                    name = "Push Day",
                ),
            ),
        )

        composeTestRule.onNodeWithText("Rename template").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Template name").performTextInput("!")

        assertEquals(listOf(SessionsEvent.TemplateNameChanged("!Push Day")), events)
    }

    @Test
    fun `a name already in use is drawn under the field`() {
        setContent(
            populated(tab = SessionsTab.TEMPLATES).copy(
                templateAction = TemplateAction.Naming(
                    templateId = 1,
                    kind = TemplateNaming.DUPLICATE,
                    name = "Pull Day",
                    nameTaken = true,
                ),
            ),
        )

        composeTestRule.onNodeWithText("You already have a template with that name")
            .assertIsDisplayed()
    }

    @Test
    fun `the empty templates tab opens the editor on nothing`() {
        setContent(populated(tab = SessionsTab.TEMPLATES).copy(templates = emptyList()))

        composeTestRule.onNodeWithText("No templates yet").assertIsDisplayed()
        composeTestRule.onNodeWithText("CREATE A TEMPLATE").performClick()

        assertEquals(1, newTemplates)
        assertEquals(0, started)
    }

    @Test
    fun `the header's new action makes a template on the templates tab`() {
        setContent(populated(tab = SessionsTab.TEMPLATES))

        composeTestRule.onNodeWithContentDescription("New template").performClick()

        assertEquals(1, newTemplates)
        assertEquals(0, started)
    }

    @Test
    fun `the search box is not drawn over the calendar`() {
        setContent(populated(tab = SessionsTab.CALENDAR))

        composeTestRule.onNodeWithContentDescription("Search").assertDoesNotExist()
    }

    @Test
    fun `the calendar heads itself with the month and its count`() {
        setContent(populated(tab = SessionsTab.CALENDAR))

        composeTestRule.onNodeWithText("APRIL 2026 · 2 SESSIONS").assertIsDisplayed()
    }

    @Test
    fun `tapping a trained day reports the day`() {
        setContent(populated(tab = SessionsTab.CALENDAR))

        composeTestRule
            .onNodeWithContentDescription(formatSessionDate(APRIL_28) + ", 1 session")
            .performClick()

        assertEquals(listOf(SessionsEvent.CalendarDaySelected(APRIL_28)), events)
    }

    @Test
    fun `paging the calendar reports which way`() {
        setContent(populated(tab = SessionsTab.CALENDAR))

        composeTestRule.onNodeWithContentDescription("Previous month").performClick()
        composeTestRule.onNodeWithContentDescription("Next month").performClick()

        assertEquals(
            listOf(
                SessionsEvent.CalendarMonthChanged(forward = false),
                SessionsEvent.CalendarMonthChanged(forward = true),
            ),
            events,
        )
    }

    @Test
    fun `a month with nothing in it says so rather than showing zeroed totals`() {
        setContent(
            populated(tab = SessionsTab.CALENDAR).copy(
                calendar = CalendarPage(month = YearMonth.of(2026, 3)),
            ),
        )

        composeTestRule.onNodeWithText("Nothing logged this month").assertIsDisplayed()
    }

    @Test
    fun `the new-session action is offered on a tab that is not the history`() {
        setContent(populated(tab = SessionsTab.CALENDAR))

        composeTestRule.onNodeWithText("+ NEW").performClick()

        assertEquals(1, started)
    }

    private fun setContent(state: SessionsUiState) {
        composeTestRule.setContent {
            TitanTheme {
                SessionsScreen(
                    state = state,
                    onEvent = events::add,
                    onSessionClick = opened::add,
                    onStartSession = { started++ },
                    onTemplateClick = openedTemplates::add,
                    onNewTemplate = { newTemplates++ },
                )
            }
        }
    }

    /** Two sessions in one month, one template, and a calendar page with both days on it. */
    private fun populated(tab: SessionsTab = SessionsTab.HISTORY) =
        SessionsUiState(
            tab = tab,
            months = listOf(
                SessionMonth(
                    month = YearMonth.of(2026, 4),
                    sessions = listOf(
                        HistorySession(
                            id = 1,
                            name = "Push Day · Upper",
                            startedAt = middayOn(APRIL_28),
                            duration = 52.minutes,
                            totalSets = 12,
                            totalVolume = 4_820_000_000,
                            hasRecord = true,
                        ),
                        HistorySession(
                            id = 2,
                            name = "Leg Day",
                            startedAt = middayOn(APRIL_10),
                            duration = 64.minutes,
                            totalSets = 16,
                            totalVolume = 6_820_000_000,
                        ),
                    ),
                ),
            ),
            sessionCount = 2,
            matchCount = 2,
            templates = listOf(
                com.titan.core.domain.model.TemplateSummary(
                    template = namedTemplate(1, "Push Day"),
                    exerciseCount = 8,
                    estimatedDuration = 55.minutes,
                ),
            ),
            calendar = CalendarPage(
                month = YearMonth.of(2026, 4),
                days = mapOf(
                    10 to TrainingDay(sessionCount = 1, load = TrainingLoad.HEAVY),
                    28 to TrainingDay(sessionCount = 1, load = TrainingLoad.LIGHT),
                ),
                sessionCount = 2,
                totalVolume = 11_640_000_000,
                totalDuration = 116.minutes,
            ),
            isLoading = false,
            isLoadingTemplates = false,
        )

    private companion object {
        val APRIL_28: LocalDate = LocalDate.of(2026, 4, 28)
        val APRIL_10: LocalDate = LocalDate.of(2026, 4, 10)
    }
}
