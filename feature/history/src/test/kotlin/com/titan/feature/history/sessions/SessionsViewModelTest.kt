package com.titan.feature.history.sessions

import androidx.lifecycle.SavedStateHandle
import com.titan.core.domain.fake.FakeExerciseRepository
import com.titan.core.domain.fake.FakeTemplateRepository
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.fake.MutableClock
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateExercise
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.CreateTemplateUseCase
import com.titan.core.domain.usecase.DeleteSessionUseCase
import com.titan.core.domain.usecase.DeleteTemplateUseCase
import com.titan.core.domain.usecase.GetTemplateSummariesUseCase
import com.titan.core.domain.usecase.PrDetectionUseCase
import com.titan.core.domain.usecase.UpdateTemplateUseCase
import com.titan.core.testing.MainDispatcherRule
import com.titan.core.ui.component.TrainingLoad
import com.titan.feature.history.afterProcessDeath
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The sessions browser's ViewModel against in-memory stores. */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionsViewModelTest {

    private val sessions = FakeSessionStore()
    private val records = FakePersonalRecordStore()
    private val templates = FakeTemplateRepository()
    private val deletions = FakeSessionDeletions(sessions)

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @Test
    fun `sessions come out newest first, grouped by the month they started in`() =
        runTest {
            sessions.setSessions(
                listOf(
                    loggedSession(1, APRIL_10, name = "Legs"),
                    loggedSession(2, APRIL_28, name = "Push"),
                    loggedSession(3, MARCH_30, name = "Pull"),
                ),
            )

            val state = viewModel().uiState.value

            assertEquals(
                listOf(YearMonth.of(2026, 4), YearMonth.of(2026, 3)),
                state.months.map { it.month },
            )
            assertEquals(listOf("Push", "Legs"), state.months.first().sessions.map { it.name })
            assertEquals(3, state.sessionCount)
            assertFalse(state.isLoading)
        }

    @Test
    fun `a long history comes a slice at a time, each month whole, until all of it is shown`() =
        runTest {
            sessions.setSessions(List(400) { loggedSession(id = it + 1L, date = TODAY.minusDays(it.toLong())) })
            val viewModel = viewModel()
            val all = List(400) { YearMonth.from(TODAY.minusDays(it.toLong())) }.groupingBy { it }.eachCount()

            fun shown() = viewModel.uiState.value.months.associate { it.month to it.sessions.size }
            assertTrue(viewModel.uiState.value.hasMore)
            assertEquals(400, viewModel.uiState.value.sessionCount)
            assertEquals(400, viewModel.uiState.value.matchCount)
            assertTrue(shown().values.sum() in 60..90)
            assertEquals(all.filterKeys { it in shown() }, shown())

            repeat(4) { viewModel.onEvent(SessionsEvent.MoreSessionsNeeded(shown().values.sum())) }

            assertFalse(viewModel.uiState.value.hasMore)
            assertEquals(all, shown())
        }

    @Test
    fun `a row carries the duration off the session and the totals off the aggregate`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28, duration = 52.minutes)))
            sessions.setTotals(sessionId = 1, sets = 12, volume = 4_820_000_000)

            val row = viewModel().uiState.value.months.single().sessions.single()

            assertEquals(52.minutes, row.duration)
            assertEquals(12, row.totalSets)
            assertEquals(4_820_000_000L, row.totalVolume)
        }

    @Test
    fun `a session that logged nothing reads as zeroes rather than disappearing`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28, name = "Gave up")))

            val row = viewModel().uiState.value.months.single().sessions.single()

            assertEquals(0, row.totalSets)
            assertEquals(0L, row.totalVolume)
        }

    @Test
    fun `a session still in progress is not history`() =
        runTest {
            sessions.setSessions(
                listOf(
                    loggedSession(1, APRIL_28, name = "Finished"),
                    loggedSession(2, APRIL_28, name = "Running", isInProgress = true),
                ),
            )

            val state = viewModel().uiState.value

            assertEquals(listOf("Finished"), state.months.single().sessions.map { it.name })
            assertEquals(1, state.sessionCount)
        }

    @Test
    fun `today's session is marked as today's`() =
        runTest {
            sessions.setSessions(
                listOf(loggedSession(1, TODAY), loggedSession(2, APRIL_10)),
            )

            val rows = viewModel().uiState.value.months.flatMap { it.sessions }

            assertTrue(rows.first { it.id == 1L }.isToday)
            assertFalse(rows.first { it.id == 2L }.isToday)
        }

    @Test
    fun `nothing is settled until the sessions read comes back`() =
        runTest {
            val state = viewModel(sessions = FakeSessionStore(sessions = null)).uiState.value

            assertTrue(state.isLoading)
        }

    @Test
    fun `a session that set a record is badged and no other is`() =
        runTest {
            sessions.setSessions(
                listOf(
                    loggedSession(1, APRIL_28, name = "Push", duration = 60.minutes),
                    loggedSession(2, APRIL_10, name = "Legs"),
                ),
            )

            val viewModel = viewModel(records = FakePersonalRecordStore(sessionsWithRecords = setOf(1L)))
            val rows = viewModel.uiState.value.months.flatMap { it.sessions }

            assertTrue(rows.first { it.id == 1L }.hasRecord)
            assertFalse(rows.first { it.id == 2L }.hasRecord)
        }

    @Test
    fun `no records means no badges`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28)))

            assertFalse(viewModel().uiState.value.months.single().sessions.single().hasRecord)
        }

    @Test
    fun `search matches a name, ignoring case`() =
        runTest {
            sessions.setSessions(
                listOf(
                    loggedSession(1, APRIL_28, name = "Push Day · Upper"),
                    loggedSession(2, APRIL_10, name = "Leg Day"),
                ),
            )
            val viewModel = viewModel()

            viewModel.onEvent(SessionsEvent.QueryChanged("push"))

            assertEquals(listOf(1L), viewModel.uiState.value.months.flatMap { it.sessions }.map { it.id })
            assertEquals(1, viewModel.uiState.value.matchCount)
            assertEquals(2, viewModel.uiState.value.sessionCount)
        }

    @Test
    fun `search matches a note as well as a name`() =
        runTest {
            sessions.setSessions(
                listOf(
                    loggedSession(1, APRIL_28, name = "Push Day", notes = "shoulder felt tweaky"),
                    loggedSession(2, APRIL_10, name = "Leg Day"),
                ),
            )
            val viewModel = viewModel()

            viewModel.onEvent(SessionsEvent.QueryChanged("tweaky"))

            assertEquals(listOf(1L), viewModel.uiState.value.months.flatMap { it.sessions }.map { it.id })
        }

    @Test
    fun `a blank search narrows nothing`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28), loggedSession(2, APRIL_10)))
            val viewModel = viewModel()

            viewModel.onEvent(SessionsEvent.QueryChanged("   "))

            assertEquals(2, viewModel.uiState.value.matchCount)
        }

    @Test
    fun `a rolling window includes today and the days before it`() =
        runTest {
            sessions.setSessions(
                listOf(
                    loggedSession(1, TODAY),
                    loggedSession(2, TODAY.minusDays(6)),
                    loggedSession(3, TODAY.minusDays(7)),
                ),
            )
            val viewModel = viewModel()

            viewModel.onEvent(SessionsEvent.DateFilterSelected(DateFilter.LastDays(7)))

            assertEquals(
                listOf(1L, 2L),
                viewModel.uiState.value.months.flatMap { it.sessions }.map { it.id },
            )
        }

    @Test
    fun `an explicit window includes both of its ends`() =
        runTest {
            sessions.setSessions(
                listOf(
                    loggedSession(1, APRIL_28),
                    loggedSession(2, APRIL_10),
                    loggedSession(3, MARCH_30),
                ),
            )
            val viewModel = viewModel()

            viewModel.onEvent(
                SessionsEvent.DateFilterSelected(DateFilter.Between(MARCH_30, APRIL_10)),
            )

            assertEquals(
                listOf(2L, 3L),
                viewModel.uiState.value.months.flatMap { it.sessions }.map { it.id },
            )
        }

    @Test
    fun `a window handed back the wrong way round still matches`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_10)))
            val viewModel = viewModel()

            viewModel.onEvent(
                SessionsEvent.DateFilterSelected(DateFilter.Between(APRIL_28, MARCH_30)),
            )

            assertEquals(1, viewModel.uiState.value.matchCount)
        }

    @Test
    fun `the search and the window combine as an intersection`() =
        runTest {
            sessions.setSessions(
                listOf(
                    loggedSession(1, TODAY, name = "Push Day"),
                    loggedSession(2, TODAY, name = "Leg Day"),
                    loggedSession(3, TODAY.minusDays(20), name = "Push Day"),
                ),
            )
            val viewModel = viewModel()

            viewModel.onEvent(SessionsEvent.QueryChanged("push"))
            viewModel.onEvent(SessionsEvent.DateFilterSelected(DateFilter.LastDays(7)))

            assertEquals(
                listOf(1L),
                viewModel.uiState.value.months.flatMap { it.sessions }.map { it.id },
            )
        }

    @Test
    fun `clearing drops the search and the window together`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28, name = "Push")))
            val viewModel = viewModel()

            viewModel.onEvent(SessionsEvent.QueryChanged("nothing matches this"))
            viewModel.onEvent(SessionsEvent.DateFilterSelected(DateFilter.LastDays(7)))
            assertEquals(0, viewModel.uiState.value.matchCount)

            viewModel.onEvent(SessionsEvent.SearchAndFiltersCleared)

            assertEquals(1, viewModel.uiState.value.matchCount)
            assertFalse(viewModel.uiState.value.hasFilters)
        }

    @Test
    fun `clearing a search nothing matched loads, rather than reading as an empty history`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28, name = "Push")))
            val viewModel = viewModel()
            viewModel.onEvent(SessionsEvent.QueryChanged("nothing matches this"))
            assertFalse(viewModel.uiState.value.isLoading)

            sessions.headingsDelay = 1.seconds
            viewModel.onEvent(SessionsEvent.SearchAndFiltersCleared)
            assertTrue(viewModel.uiState.value.isLoading)

            advanceTimeBy(2.seconds)
            assertFalse(viewModel.uiState.value.isLoading)
            assertEquals(1, viewModel.uiState.value.months.size)
        }

    @Test
    fun `a search finds an accented letter however it is encoded, in a name or a note`() =
        runTest {
            sessions.setSessions(
                listOf(
                    loggedSession(1, APRIL_28, name = "S\u00e9ance"),
                    loggedSession(2, APRIL_28, name = "Se\u0301ance"),
                    loggedSession(3, APRIL_28, name = "Push", notes = "bonne se\u0301ance"),
                    loggedSession(4, APRIL_28, name = "Seance"),
                ),
            )
            val viewModel = viewModel()

            listOf("s\u00e9ance", "se\u0301ance", "S\u00c9ANCE", "SE\u0301ANCE").forEach { query ->
                viewModel.onEvent(SessionsEvent.QueryChanged(query))
                val found = viewModel.uiState.value.months.flatMap { it.sessions }.map { it.id }
                assertEquals(query, setOf(1L, 2L, 3L), found.toSet())
            }
        }

    @Test
    fun `changing a filter nothing matched loads, rather than reading as no results`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, TODAY.minusDays(20), name = "Push")))
            val viewModel = viewModel()
            viewModel.onEvent(SessionsEvent.DateFilterSelected(DateFilter.LastDays(7)))
            assertFalse(viewModel.uiState.value.isLoading)
            assertEquals(0, viewModel.uiState.value.matchCount)

            sessions.headingsDelay = 1.seconds
            viewModel.onEvent(SessionsEvent.DateFilterSelected(DateFilter.LastDays(30)))
            assertTrue(viewModel.uiState.value.isLoading)

            advanceTimeBy(2.seconds)
            assertFalse(viewModel.uiState.value.isLoading)
            assertEquals(1, viewModel.uiState.value.matchCount)
        }

    @Test
    fun `a month paged to loads until its sessions are read`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, MARCH_30)))
            val viewModel = viewModel()
            assertFalse(viewModel.uiState.value.calendar.isLoading)

            sessions.headingsDelay = 1.seconds
            viewModel.onEvent(SessionsEvent.CalendarMonthChanged(forward = false))
            assertTrue(viewModel.uiState.value.calendar.isLoading)

            advanceTimeBy(2.seconds)
            assertFalse(viewModel.uiState.value.calendar.isLoading)
            assertEquals(1, viewModel.uiState.value.calendar.sessionCount)
        }

    @Test
    fun `a window is read even when the day changes between two readings of the clock`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28, name = "Push"), loggedSession(2, APRIL_10)))
            var now = middayOn(TODAY)
            val clock = object : Clock {
                override fun nowMillis(): Long = now.also { now += 1.days.inWholeMilliseconds }
            }
            val viewModel = viewModel(clock = clock)

            viewModel.onEvent(SessionsEvent.DateFilterSelected(DateFilter.LastDays(3650)))
            viewModel.onEvent(SessionsEvent.QueryChanged("push"))

            assertEquals(listOf(1L), viewModel.uiState.value.months.flatMap { it.sessions }.map { it.id })
        }

    @Test
    fun `the calendar keeps the month it read when a new month starts without an event`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28)))
            val clock = MutableClock(middayOn(TODAY))
            val viewModel = viewModel(clock = clock)

            clock.advance(31.days.inWholeMilliseconds)
            sessions.setTotals(sessionId = 1, sets = 12, volume = 4_000_000_000)

            val calendar = viewModel.uiState.value.calendar
            assertFalse(calendar.isLoading)
            assertEquals(YearMonth.of(2026, 4), calendar.month)
            assertEquals(4_000_000_000, calendar.totalVolume)

            viewModel.onEvent(SessionsEvent.TabSelected(SessionsTab.CALENDAR))
            assertEquals(YearMonth.of(2026, 5), viewModel.uiState.value.calendar.month)
            assertFalse(viewModel.uiState.value.calendar.isLoading)
        }

    @Test
    fun `the calendar opens on this month and marks the days that were trained`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28), loggedSession(2, APRIL_10)))
            sessions.setTotals(sessionId = 1, sets = 12, volume = 4_000_000_000)
            sessions.setTotals(sessionId = 2, sets = 6, volume = 1_000_000_000)

            val calendar = viewModel().uiState.value.calendar

            assertEquals(YearMonth.of(2026, 4), calendar.month)
            assertEquals(setOf(10, 28), calendar.days.keys)
            assertEquals(2, calendar.sessionCount)
            assertEquals(TODAY, calendar.today)
        }

    @Test
    fun `a day is heavy from half of the month's heaviest upwards`() =
        runTest {
            sessions.setSessions(
                listOf(
                    loggedSession(1, APRIL_28),
                    loggedSession(2, APRIL_10),
                    loggedSession(3, APRIL_2),
                ),
            )
            sessions.setTotals(sessionId = 1, sets = 12, volume = 4_000_000_000)
            sessions.setTotals(sessionId = 2, sets = 8, volume = 2_000_000_000)
            sessions.setTotals(sessionId = 3, sets = 4, volume = 1_000_000_000)

            val days = viewModel().uiState.value.calendar.days

            assertEquals(TrainingLoad.HEAVY, days.getValue(28).load)
            assertEquals(TrainingLoad.HEAVY, days.getValue(10).load)
            assertEquals(TrainingLoad.LIGHT, days.getValue(2).load)
        }

    @Test
    fun `a month of nothing but cardio is light rather than uniformly heavy`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28), loggedSession(2, APRIL_10)))
            sessions.setTotals(sessionId = 1, sets = 5, volume = 0)
            sessions.setTotals(sessionId = 2, sets = 5, volume = 0)

            val days = viewModel().uiState.value.calendar.days

            assertTrue(days.values.all { it.load == TrainingLoad.LIGHT })
        }

    @Test
    fun `two sessions on one day are one cell that says two`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28), loggedSession(2, APRIL_28)))

            val days = viewModel().uiState.value.calendar.days

            assertEquals(1, days.size)
            assertEquals(2, days.getValue(28).sessionCount)
        }

    @Test
    fun `paging back changes the month and drops the today marker`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28), loggedSession(2, MARCH_30)))
            val viewModel = viewModel()

            viewModel.onEvent(SessionsEvent.CalendarMonthChanged(forward = false))

            val calendar = viewModel.uiState.value.calendar
            assertEquals(YearMonth.of(2026, 3), calendar.month)
            assertEquals(setOf(30), calendar.days.keys)
            assertNull(calendar.today)
        }

    @Test
    fun `the calendar ignores the history's filters`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28, name = "Push")))
            val viewModel = viewModel()

            viewModel.onEvent(SessionsEvent.QueryChanged("nothing matches this"))

            assertEquals(0, viewModel.uiState.value.matchCount)
            assertEquals(1, viewModel.uiState.value.calendar.sessionCount)
        }

    @Test
    fun `tapping a day narrows the history to it and shows the history`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28), loggedSession(2, APRIL_10)))
            val viewModel = viewModel()

            viewModel.onEvent(SessionsEvent.TabSelected(SessionsTab.CALENDAR))
            viewModel.onEvent(SessionsEvent.CalendarDaySelected(APRIL_10))

            val state = viewModel.uiState.value
            assertEquals(SessionsTab.HISTORY, state.tab)
            assertEquals(DateFilter.Between(APRIL_10, APRIL_10), state.dateFilter)
            assertEquals(listOf(2L), state.months.flatMap { it.sessions }.map { it.id })
        }

    @Test
    fun `templates arrive as summaries and are not loading once they have`() =
        runTest {
            val viewModel = viewModel(
                templates = FakeTemplateRepository(
                    templates = listOf(namedTemplate(1, "Push Day"), namedTemplate(2, "Pull Day")),
                ),
            )

            val state = viewModel.uiState.value

            assertEquals(listOf("Pull Day", "Push Day"), state.templates.map { it.template.name })
            assertFalse(state.isLoadingTemplates)
        }

    @Test
    fun `renaming keeps the template's exercises and its category`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(SessionsEvent.TemplateRenameRequested(1))
            viewModel.onEvent(SessionsEvent.TemplateNameChanged("Push Day · Heavy"))
            viewModel.onEvent(SessionsEvent.TemplateNameConfirmed)

            assertEquals(
                listOf("Push Day · Heavy", "Pull Day"),
                templates.all.map(WorkoutTemplate::name),
            )
            assertEquals(TemplateCategory.STRENGTH, templates.all.first().category)
            assertEquals(listOf(10L, 11L), templates.storedExercises(1).map(TemplateExercise::exerciseId))
            assertNull(viewModel.uiState.value.templateAction)
        }

    @Test
    fun `the rename dialog opens on the template's own name and category`() =
        runTest {
            val viewModel = viewModel(templates = templateStore())

            viewModel.onEvent(SessionsEvent.TemplateRenameRequested(1))

            val naming = viewModel.uiState.value.templateAction as TemplateAction.Naming
            assertEquals(TemplateNaming.RENAME, naming.kind)
            assertEquals("Push Day", naming.name)
            assertEquals(TemplateCategory.STRENGTH, naming.category)
        }

    @Test
    fun `duplicating writes a second template with the same body`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(SessionsEvent.TemplateDuplicateRequested(1, "Push Day (copy)"))
            viewModel.onEvent(SessionsEvent.TemplateNameConfirmed)

            val copy = templates.all.single { it.name == "Push Day (copy)" }
            assertEquals(TemplateCategory.STRENGTH, copy.category)
            assertEquals(
                listOf(10L, 11L),
                templates.storedExercises(copy.id).map(TemplateExercise::exerciseId),
            )
            assertEquals(listOf(10L, 11L), templates.storedExercises(1).map(TemplateExercise::exerciseId))
            assertEquals(SessionsMessage.TEMPLATE_DUPLICATED, viewModel.uiState.value.message)
        }

    @Test
    fun `a name already in use is reported under the field and the dialog stays up`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(SessionsEvent.TemplateDuplicateRequested(1, "Pull Day"))
            viewModel.onEvent(SessionsEvent.TemplateNameConfirmed)

            val naming = viewModel.uiState.value.templateAction as TemplateAction.Naming
            assertTrue(naming.nameTaken)
            assertEquals("Pull Day", naming.name)
            assertNull(viewModel.uiState.value.message)
            assertEquals(2, templates.all.size)
        }

    @Test
    fun `typing again clears the name-already-taken refusal`() =
        runTest {
            val viewModel = viewModel(templates = templateStore())

            viewModel.onEvent(SessionsEvent.TemplateDuplicateRequested(1, "Pull Day"))
            viewModel.onEvent(SessionsEvent.TemplateNameConfirmed)
            viewModel.onEvent(SessionsEvent.TemplateNameChanged("Pull Day · Volume"))

            val naming = viewModel.uiState.value.templateAction as TemplateAction.Naming
            assertFalse(naming.nameTaken)
        }

    @Test
    fun `deleting asks first, and the template is still there until it is confirmed`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(SessionsEvent.TemplateDeleteRequested(1))

            val deleting = viewModel.uiState.value.templateAction as TemplateAction.Deleting
            assertEquals("Push Day", deleting.name)
            assertEquals(2, templates.all.size)
        }

    @Test
    fun `a confirmed delete removes the template and says so`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(SessionsEvent.TemplateDeleteRequested(1))
            viewModel.onEvent(SessionsEvent.TemplateDeleteConfirmed)

            assertEquals(listOf("Pull Day"), templates.all.map(WorkoutTemplate::name))
            assertEquals(emptyList<TemplateExercise>(), templates.storedExercises(1))
            assertEquals(SessionsMessage.TEMPLATE_DELETED, viewModel.uiState.value.message)
            assertNull(viewModel.uiState.value.templateAction)
        }

    @Test
    fun `acting on a template that has gone reports it rather than writing`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(SessionsEvent.TemplateDeleteRequested(1))
            templates.delete(1)
            viewModel.onEvent(SessionsEvent.TemplateDeleteConfirmed)

            assertEquals(SessionsMessage.TEMPLATE_GONE, viewModel.uiState.value.message)
            assertNull(viewModel.uiState.value.templateAction)
        }

    @Test
    fun `a store that cannot be written closes the dialog and says so`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(SessionsEvent.TemplateDeleteRequested(1))
            templates.writeFailure = IllegalStateException("disk full")
            viewModel.onEvent(SessionsEvent.TemplateDeleteConfirmed)

            assertEquals(SessionsMessage.TEMPLATE_ACTION_FAILED, viewModel.uiState.value.message)
            assertNull(viewModel.uiState.value.templateAction)
        }

    @Test
    fun `a row action on a template the list no longer holds does nothing`() =
        runTest {
            val viewModel = viewModel(templates = templateStore())

            viewModel.onEvent(SessionsEvent.TemplateRenameRequested(404))

            assertNull(viewModel.uiState.value.templateAction)
        }

    /** Two templates, the first of them with a body and a category. */
    private fun templateStore() =
        FakeTemplateRepository(
            templates = listOf(
                namedTemplate(1, "Push Day", TemplateCategory.STRENGTH),
                namedTemplate(2, "Pull Day"),
            ),
            exercises = listOf(
                TemplateExercise(
                    id = 100,
                    templateId = 1,
                    exerciseId = 10,
                    position = 0,
                    sets = List(4) { PlannedSet() },
                ),
                TemplateExercise(
                    id = 101,
                    templateId = 1,
                    exerciseId = 11,
                    position = 1,
                    sets = List(3) { PlannedSet() },
                ),
            ),
        )

    private fun TestScope.viewModel(
        sessions: FakeSessionStore = this@SessionsViewModelTest.sessions,
        records: FakePersonalRecordStore = this@SessionsViewModelTest.records,
        templates: FakeTemplateRepository = this@SessionsViewModelTest.templates,
        savedState: SavedStateHandle = SavedStateHandle(),
        clock: Clock = MutableClock(middayOn(TODAY)),
    ): SessionsViewModel {
        val viewModel = SessionsViewModel(
            savedStateHandle = savedState,
            sessionRepository = sessions,
            personalRecordRepository = records,
            getTemplateSummaries = GetTemplateSummariesUseCase(
                templateRepository = templates,
                userPreferencesRepository = FakeUserPreferencesRepository(),
                exerciseRepository = FakeExerciseRepository(),
            ),
            templateRepository = templates,
            createTemplate = CreateTemplateUseCase(templates),
            updateTemplate = UpdateTemplateUseCase(templates),
            deleteTemplate = DeleteTemplateUseCase(templates),
            deleteSession = DeleteSessionUseCase(
                sessionRepository = sessions,
                deletions = if (sessions === this@SessionsViewModelTest.sessions) {
                    deletions
                } else {
                    FakeSessionDeletions(
                        sessions,
                    )
                },
                detectPersonalRecords = PrDetectionUseCase(
                    sessions,
                    FakeExerciseRepository(),
                    records,
                    FakeUserPreferencesRepository(),
                ),
                healthConnectSync = null,
            ),
            clock = clock,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        return viewModel
    }

    @Test
    fun `a long press asks first, naming the session, and writes nothing`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28, name = "Push")))
            val viewModel = viewModel()

            viewModel.onEvent(SessionsEvent.SessionDeleteRequested(1))

            val deletion = viewModel.uiState.value.sessionDeletion
            assertEquals(SessionDeletion(1, "Push", middayOn(APRIL_28), isImported = false), deletion)
            assertEquals(1, viewModel.uiState.value.sessionCount)
        }

    @Test
    fun `a session imported from Health Connect is asked about as one`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28).copy(healthConnectId = "run-1")))
            val viewModel = viewModel()

            viewModel.onEvent(SessionsEvent.SessionDeleteRequested(1))

            assertEquals(true, viewModel.uiState.value.sessionDeletion?.isImported)
            assertEquals(true, viewModel.uiState.value.months.single().sessions.single().isImported)
        }

    @Test
    fun `confirming deletes the session, closes the question and says so`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28, name = "Push"), loggedSession(2, APRIL_10)))
            val viewModel = viewModel()

            viewModel.onEvent(SessionsEvent.SessionDeleteRequested(1))
            viewModel.onEvent(SessionsEvent.SessionDeleteConfirmed)

            val state = viewModel.uiState.value
            assertNull(state.sessionDeletion)
            assertEquals(SessionsMessage.SESSION_DELETED, state.message)
            assertEquals(listOf(2L), state.months.flatMap(SessionMonth::sessions).map(HistorySession::id))
        }

    @Test
    fun `a delete the store refuses keeps the session and says it failed`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28)))
            deletions.failure = IllegalStateException("disk full")
            val viewModel = viewModel()

            viewModel.onEvent(SessionsEvent.SessionDeleteRequested(1))
            viewModel.onEvent(SessionsEvent.SessionDeleteConfirmed)

            assertEquals(SessionsMessage.SESSION_DELETE_FAILED, viewModel.uiState.value.message)
            assertNull(viewModel.uiState.value.sessionDeletion)
            assertEquals(1, viewModel.uiState.value.sessionCount)
        }

    @Test
    fun `a session gone before the confirm is reported as gone`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28)))
            val viewModel = viewModel()

            viewModel.onEvent(SessionsEvent.SessionDeleteRequested(1))
            sessions.setSessions(emptyList())
            viewModel.onEvent(SessionsEvent.SessionDeleteConfirmed)

            assertEquals(SessionsMessage.SESSION_GONE, viewModel.uiState.value.message)
        }

    @Test
    fun `dismissing writes nothing, and a long press on a row the list no longer holds does nothing`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28)))
            val viewModel = viewModel()

            viewModel.onEvent(SessionsEvent.SessionDeleteRequested(1))
            viewModel.onEvent(SessionsEvent.SessionDeleteDismissed)
            viewModel.onEvent(SessionsEvent.SessionDeleteRequested(404))
            viewModel.onEvent(SessionsEvent.SessionDeleteConfirmed)

            assertNull(viewModel.uiState.value.sessionDeletion)
            assertNull(viewModel.uiState.value.message)
            assertEquals(1, viewModel.uiState.value.sessionCount)
        }

    @Test
    fun `the question comes back after process death`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(1, APRIL_28, name = "Push")))
            val handle = SavedStateHandle()
            viewModel(savedState = handle).onEvent(SessionsEvent.SessionDeleteRequested(1))

            val restored = viewModel(savedState = handle.afterProcessDeath()).uiState.value.sessionDeletion

            assertEquals("Push", restored?.name)
            assertEquals(false, restored?.isDeleting)
        }

    @Test
    fun `the tab, the search and the date filter come back after process death`() =
        runTest {
            val handle = SavedStateHandle()
            val before = viewModel(savedState = handle)
            before.onEvent(SessionsEvent.TabSelected(SessionsTab.TEMPLATES))
            before.onEvent(SessionsEvent.QueryChanged("push"))
            before.onEvent(SessionsEvent.DateFilterSelected(DateFilter.Between(APRIL_10, APRIL_28)))

            val state = viewModel(savedState = handle.afterProcessDeath()).uiState.value

            assertEquals(SessionsTab.TEMPLATES, state.tab)
            assertEquals("push", state.query)
            assertEquals(DateFilter.Between(APRIL_10, APRIL_28), state.dateFilter)
        }

    @Test
    fun `the month the calendar was scrolled to comes back after process death`() =
        runTest {
            val handle = SavedStateHandle()
            val before = viewModel(savedState = handle)
            before.onEvent(SessionsEvent.TabSelected(SessionsTab.CALENDAR))
            before.onEvent(SessionsEvent.CalendarMonthChanged(forward = false))
            before.onEvent(SessionsEvent.CalendarMonthChanged(forward = false))
            val restored = viewModel(savedState = handle.afterProcessDeath()).uiState.value

            assertEquals(YearMonth.of(2026, 2), restored.calendar.month)
            assertEquals(SessionsTab.CALENDAR, restored.tab)
        }

    @Test
    fun `a rename dialog comes back with what was typed into it`() =
        runTest {
            val handle = SavedStateHandle()
            val before = viewModel(templates = templateStore(), savedState = handle)
            before.onEvent(SessionsEvent.TemplateRenameRequested(1))
            before.onEvent(SessionsEvent.TemplateNameChanged("Push day v"))

            val action = viewModel(templates = templateStore(), savedState = handle.afterProcessDeath())
                .uiState.value.templateAction

            assertTrue(action is TemplateAction.Naming)
            assertEquals("Push day v", (action as TemplateAction.Naming).name)
        }

    private companion object {
        /** A Tuesday, and "today" for every test here. */
        val TODAY: LocalDate = LocalDate.of(2026, 4, 28)

        val APRIL_28: LocalDate = LocalDate.of(2026, 4, 28)
        val APRIL_10: LocalDate = LocalDate.of(2026, 4, 10)
        val APRIL_2: LocalDate = LocalDate.of(2026, 4, 2)
        val MARCH_30: LocalDate = LocalDate.of(2026, 3, 30)
    }
}
