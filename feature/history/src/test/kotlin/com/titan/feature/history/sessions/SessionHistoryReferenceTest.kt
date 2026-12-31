package com.titan.feature.history.sessions

import com.titan.core.domain.model.SessionTotals
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.text.composed
import com.titan.core.ui.format.localDateOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.TimeZone
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes

/** The history read in slices against the same lists worked out from every session, over random histories. */
class SessionHistoryReferenceTest {

    private val random = Random(29)
    private val zone = TimeZone.getDefault()

    @After
    fun restoreZone() = TimeZone.setDefault(zone)

    @Test
    fun `a slice holds the first whole months of what every session gives`() =
        runTest {
            ZONES.forEach { name ->
                TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of(name)))
                repeat(60) { assertSliceMatches(randomHistory()) }
            }
        }

    @Test
    fun `a month holds every session started in it`() =
        runTest {
            ZONES.forEach { name ->
                TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of(name)))
                repeat(20) {
                    val history = randomHistory()
                    val month = YearMonth.of(2010, 11).plusMonths(random.nextLong(-3, 3))
                    val shown = history.reader().observeMonth(month).first()
                    assertEquals(
                        history.expected("", null).filter { YearMonth.from(it.startedOn) == month }
                            .map { it.copy(hasRecord = false) },
                        shown,
                    )
                }
            }
        }

    private suspend fun assertSliceMatches(history: RandomSessions) {
        val query = listOf("", "", "PUSH", "ß", "é", "e\u0301", "%", "zz").random(random)
        val window = randomWindow().takeIf { random.nextBoolean() }
        val atLeast = random.nextInt(1, 50)
        val expected = history.expected(query, window)

        val slice = history.reader().observe(flowOf(HistoryRequest(query, window, atLeast))).first()

        val months = slice.sessions.groupBy { YearMonth.from(it.startedOn) }
        val expectedMonths = expected.groupBy { YearMonth.from(it.startedOn) }
        assertEquals(expectedMonths.entries.take(months.size).map { it.toPair() }, months.entries.map { it.toPair() })
        assertTrue(slice.sessions.size >= minOf(atLeast, expected.size))
        slice.matchCount?.let { assertEquals(expected.size, it) }
        assertEquals(query.isEmpty() && window == null, slice.matchCount == null)
        if (!slice.hasMore) assertEquals(expected, slice.sessions)
    }

    private fun randomWindow(): ClosedRange<LocalDate> {
        val start = LocalDate.of(2010, 9, 1).plusDays(random.nextLong(120))
        return start..start.plusDays(random.nextLong(40))
    }

    private fun randomHistory(): RandomSessions {
        val sessions = List(random.nextInt(0, 90)) { index ->
            val startedAt = FIRST_START + random.nextLong(120 * 24 * 60).minutes.inWholeMilliseconds
            loggedSession(
                id = index + 1L,
                date = LocalDate.EPOCH,
                name = listOf(null, "Push day", "STRASSE ß", "Élan", "E\u0301lan", "100%").random(random),
                notes = listOf(null, null, "a push", "zzz").random(random),
                isInProgress = random.nextInt(12) == 0,
            ).copy(createdAt = startedAt, completedAt = startedAt + 60_000, lastActiveAt = startedAt + 30_000)
        }
        return RandomSessions(
            sessions = sessions,
            totals = sessions.filter { random.nextInt(4) > 0 }
                .associate { it.id to SessionTotals(random.nextInt(1, 20), random.nextLong(1_000)) },
            withRecords = sessions.filter { random.nextInt(4) == 0 }.mapTo(HashSet(), WorkoutSession::id),
        )
    }

    private class RandomSessions(
        val sessions: List<WorkoutSession>,
        val totals: Map<Long, SessionTotals>,
        val withRecords: Set<Long>,
    ) {
        fun reader(): SessionHistory {
            val store = FakeSessionStore(sessions)
            totals.forEach { (id, total) -> store.setTotals(id, total.totalSets, total.totalVolume) }
            return SessionHistory(store, FakePersonalRecordStore(withRecords))
        }

        /** Every match, from one pass over the whole history. */
        fun expected(
            query: String,
            window: ClosedRange<LocalDate>?,
        ): List<LoggedSession> =
            sessions.sortedByDescending(WorkoutSession::id).filterNot(WorkoutSession::isInProgress)
                .sortedByDescending(WorkoutSession::createdAt)
                .filter { session ->
                    val text = query.composed()
                    query.isEmpty() || session.name?.composed()?.contains(text, ignoreCase = true) == true ||
                        session.notes?.composed()?.contains(text, ignoreCase = true) == true
                }
                .map { session ->
                    LoggedSession(
                        heading = com.titan.core.domain.model.SessionHeading(
                            id = session.id,
                            name = session.name,
                            notes = session.notes,
                            startedAt = session.createdAt,
                            endedAt = session.completedAt ?: session.lastActiveAt,
                            isImported = session.isImported,
                        ),
                        startedOn = localDateOf(session.createdAt),
                        totals = totals[session.id],
                        hasRecord = session.id in withRecords,
                    )
                }
                .filter { window == null || it.startedOn in window }
    }

    private companion object {
        /** 1 September 2010, UTC. */
        const val FIRST_START = 1_283_299_200_000L

        /** St John's put its clocks back at 00:01 on 7 November 2010, and so had that date's first minute twice. */
        val ZONES = listOf("UTC", "America/St_Johns", "Pacific/Kiritimati", "Pacific/Pago_Pago", "Europe/Paris")
    }
}
