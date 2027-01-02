package com.titan.feature.history.sessions

import com.titan.core.domain.model.SessionHeading
import com.titan.core.domain.model.SessionTotals
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.text.composed
import com.titan.core.ui.format.localDateOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import java.time.LocalDate
import java.time.YearMonth

/**
 * Which part of the history the list shows.
 *
 * @param query what a name or a note has to contain, in any case and accent encoding; empty for every session.
 * @param window the days a session may have started on, or null for any.
 * @param atLeast how many sessions to show, rounded up to whole months.
 * @param dateFilter what [window] was resolved from.
 */
internal data class HistoryRequest(
    val query: String,
    val window: ClosedRange<LocalDate>?,
    val atLeast: Int,
    val dateFilter: DateFilter = DateFilter.All,
)

/** A closed session with what it added up to. */
internal data class LoggedSession(
    val heading: SessionHeading,
    val startedOn: LocalDate,
    val totals: SessionTotals?,
    val hasRecord: Boolean = false,
)

/**
 * The sessions shown.
 *
 * @param request what they answer.
 * @param matchCount how many match in all, or null when nothing narrows the history.
 * @param hasMore whether older ones match too.
 */
internal data class HistorySlice(
    val request: HistoryRequest,
    val sessions: List<LoggedSession>,
    val matchCount: Int?,
    val hasMore: Boolean,
)

/** Reads the history a slice at a time: figures are read for the sessions shown only. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SessionHistory(
    private val sessions: SessionRepository,
    private val records: PersonalRecordRepository,
) {

    /** The slice each of [requests] asks for, kept up to date. */
    fun observe(requests: Flow<HistoryRequest>): Flow<HistorySlice> {
        val headings = requests.map(HistoryRequest::reach).distinctUntilChanged().flatMapLatest { reach ->
            headingsWithin(reach).map { reach to it }
        }
        return combine(requests, headings) { request, (reach, found) ->
            if (request.reach() == reach) request.select(found) else null
        }.mapNotNull { it }.distinctUntilChanged().flatMapLatest { selection ->
            val ids = selection.shown.map { it.heading.id }
            combine(sessions.getTotals(ids), records.observeSessionsWithRecords(ids)) { totals, withRecords ->
                HistorySlice(
                    request = selection.request,
                    sessions = selection.shown.map { session ->
                        session.copy(
                            totals = totals[session.heading.id],
                            hasRecord = session.heading.id in withRecords,
                        )
                    },
                    matchCount = selection.matchCount,
                    hasMore = selection.hasMore,
                )
            }
        }
    }

    /** Every closed session started in [month], latest first, without its records. */
    fun observeMonth(month: YearMonth): Flow<List<LoggedSession>> =
        headingsOn(month.atDay(1)..month.atEndOfMonth()).flatMapLatest { found ->
            sessions.getTotals(found.map { it.heading.id }).map { totals ->
                found.map { it.copy(totals = totals[it.heading.id]) }
            }
        }

    private fun headingsWithin(reach: Reach): Flow<Headings> =
        when (reach) {
            is Reach.Days -> headingsOn(reach.window).map { Headings(it, hasOlder = false) }
            Reach.Everything -> headingsFrom(Long.MIN_VALUE).map { Headings(it, hasOlder = false) }
            is Reach.Latest -> latestMonths(reach.count)
        }

    /** The latest months that hold [count] sessions between them, whole. */
    private fun latestMonths(count: Int): Flow<Headings> =
        sessions.getClosedStart(rank = count)
            .map { start -> start?.let { YearMonth.from(localDateOf(it)) } }
            .distinctUntilChanged()
            .flatMapLatest { oldest ->
                if (oldest == null) {
                    headingsFrom(Long.MIN_VALUE).map { Headings(it, hasOlder = false) }
                } else {
                    headingsFrom(startOfDayBefore(oldest.atDay(1))).map { found ->
                        Headings(found.filter { YearMonth.from(it.startedOn) >= oldest }, hasOlder = true)
                    }
                }
            }

    private fun headingsOn(days: ClosedRange<LocalDate>): Flow<List<LoggedSession>> =
        headingsFrom(startOfDayBefore(days.start), before = endOfDayAfter(days.endInclusive))
            .map { found -> found.filter { it.startedOn in days } }

    private fun headingsFrom(
        from: Long,
        before: Long = Long.MAX_VALUE,
    ): Flow<List<LoggedSession>> =
        sessions.getHeadings(from, before).map { found ->
            found.map { LoggedSession(heading = it, startedOn = localDateOf(it.startedAt), totals = null) }
        }
}

/** What has to be read to answer a request, whatever its query. */
private sealed interface Reach {
    data class Latest(val count: Int) : Reach
    data class Days(val window: ClosedRange<LocalDate>) : Reach
    data object Everything : Reach
}

private data class Headings(
    val sessions: List<LoggedSession>,
    val hasOlder: Boolean,
) {
    /** The composed name and notes of each of [sessions]. */
    private val texts: List<List<String>> by lazy {
        sessions.map { listOfNotNull(it.heading.name, it.heading.notes).map(String::composed) }
    }

    /** The sessions whose name or notes contain [query]. */
    fun matching(query: String): List<LoggedSession> {
        if (query.isEmpty()) return sessions
        val text = query.composed()
        return sessions.filterIndexed { index, _ -> texts[index].any { it.contains(text, ignoreCase = true) } }
    }
}

private data class Selection(
    val request: HistoryRequest,
    val shown: List<LoggedSession>,
    val matchCount: Int?,
    val hasMore: Boolean,
)

private fun HistoryRequest.reach(): Reach =
    when {
        window != null -> Reach.Days(window)
        query.isNotEmpty() -> Reach.Everything
        else -> Reach.Latest(atLeast)
    }

private fun HistoryRequest.select(found: Headings): Selection {
    if (reach() is Reach.Latest) {
        return Selection(request = this, shown = found.sessions, matchCount = null, hasMore = found.hasOlder)
    }
    val matches = found.matching(query)
    val shown = matches.wholeMonths(atLeast)
    return Selection(
        request = this,
        shown = shown,
        matchCount = matches.size,
        hasMore = shown.size < matches.size,
    )
}

/** The first [atLeast] of these, and the rest of the month the last of them is in. */
private fun List<LoggedSession>.wholeMonths(atLeast: Int): List<LoggedSession> {
    val last = getOrNull(atLeast - 1) ?: return this
    val oldest = YearMonth.from(last.startedOn)
    return filter { YearMonth.from(it.startedOn) >= oldest }
}

/** An instant before [day] starts in every time zone. */
private fun startOfDayBefore(day: LocalDate): Long = (day.boundedEpochDay() - MARGIN_DAYS) * DAY_MILLIS

/** An instant after [day] ends in every time zone. */
private fun endOfDayAfter(day: LocalDate): Long = (day.boundedEpochDay() + 1 + MARGIN_DAYS) * DAY_MILLIS

private fun LocalDate.boundedEpochDay(): Long = toEpochDay().coerceIn(-MAX_EPOCH_DAY, MAX_EPOCH_DAY)

private const val DAY_MILLIS = 86_400_000L

/** More than any time zone is ahead of or behind UTC. */
private const val MARGIN_DAYS = 2
private const val MAX_EPOCH_DAY = 100_000_000_000L
