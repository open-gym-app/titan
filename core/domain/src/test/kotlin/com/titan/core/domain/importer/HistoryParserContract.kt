package com.titan.core.domain.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.random.Random

/**
 * What every format's parser promises, run by each format's own test class, and the helpers those classes share.
 *
 * @param format the directory under `importer/` the format's samples are in.
 */
abstract class HistoryParserContract(
    private val format: String,
    protected val parser: HistoryParser,
) {

    /** Files one column or one quote short of being this format's. */
    protected abstract val lookalikes: List<String>

    /** Files with the format's header and nothing under it. */
    protected abstract val empty: List<String>

    /** A file with no row that reads. */
    protected abstract val unreadable: Refused

    /** A file whose CSV breaks after its header. */
    protected abstract val broken: Refused

    /** Samples that plan at least one workout or measurement. */
    protected abstract val importable: List<String>

    protected val plannedNow = millis("2026-11-16T00:00:00Z")

    /** A malformed file, and a part of the reason it is refused with. */
    protected data class Refused(
        val text: String,
        val reason: String,
    )

    protected fun parsed(
        sample: String,
        context: ImportContext = ImporterFixtures.METRIC_UTC,
    ): ImportedHistory = ImporterFixtures.parsed(parser, ImporterFixtures.resource("$format/$sample"), context)

    protected fun parsedText(
        text: String,
        context: ImportContext = ImporterFixtures.METRIC_UTC,
    ): ImportedHistory = ImporterFixtures.parsed(parser, ImporterFixtures.text(text), context)

    protected fun read(text: String): ParseResult = ImporterFixtures.read(parser, ImporterFixtures.text(text))

    /** The sets of the only exercise of the only workout [text] holds. */
    protected fun onlySets(
        text: String,
        context: ImportContext = ImporterFixtures.METRIC_UTC,
    ): List<ImportedSet> = parsedText(text, context).workouts.single().exercises.single().sets

    protected fun millis(instant: String) = Instant.parse(instant).toEpochMilli()

    protected fun ImportedWorkout.line(index: Int) = exercises[index]

    protected fun ImportedWorkout.names() = exercises.map { it.exercise.name }

    @Test
    fun `a file that is not this format's is not recognised`() {
        val strangers = listOf(
            ImporterFixtures.bytes(ByteArray(0)),
            ImporterFixtures.text("hello world\nthis is a shopping list\n"),
            ImporterFixtures.bytes(Random(seed = 247).nextBytes(4_096)),
        )
        (strangers + lookalikes.map(ImporterFixtures::text)).forEachIndexed { index, source ->
            assertEquals("source $index", ParseResult.NotRecognised, ImporterFixtures.read(parser, source))
        }
    }

    @Test
    fun `no sample of another format is recognised`() {
        ImporterFixtures.samplesOutside(format).forEach { (sample, source) ->
            assertEquals(sample, ParseResult.NotRecognised, ImporterFixtures.read(parser, source))
        }
    }

    @Test
    fun `a file with nothing under its header is an empty history, not a broken file`() {
        empty.forEach { text -> assertEquals(text, ImportedHistory(), parsedText(text)) }
    }

    @Test
    fun `a file with no row that reads is malformed`() = assertRefused(unreadable)

    @Test
    fun `CSV that breaks past the header is malformed, naming the line`() = assertRefused(broken)

    @Test
    fun `importing the same file again is a duplicate of every workout and measurement`() {
        importable.forEach { sample ->
            val history = parsed(sample)
            val first = ImportPlanner.plan(history, ImporterFixtures.freshInstall(plannedNow))
            val again = ImportPlanner.plan(
                history,
                ImporterFixtures.freshInstall(plannedNow).copy(
                    sessionStarts = first.workouts.map { it.startedAt }.toSet(),
                    measurementTimes = first.measurements.map { it.createdAt }.toSet(),
                ),
            )

            assertTrue(sample, first.workouts.isNotEmpty() || first.measurements.isNotEmpty())
            assertEquals(sample, first.workouts.size, again.skipped.duplicateWorkouts)
            assertEquals(sample, first.measurements.size, again.skipped.duplicateMeasurements)
            assertTrue(sample, again.workouts.isEmpty() && again.measurements.isEmpty())
        }
    }

    private fun assertRefused(refused: Refused) {
        val result = read(refused.text)

        assertTrue(result.toString(), result is ParseResult.Malformed && refused.reason in result.reason)
    }
}
