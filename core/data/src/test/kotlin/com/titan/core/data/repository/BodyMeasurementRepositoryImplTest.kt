package com.titan.core.data.repository

import com.titan.core.data.db.RoomTestBase
import com.titan.core.data.db.entity.HealthConnectBodyImportEntity
import com.titan.core.data.mapper.BodyMeasurementMapper
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectBodyReading
import com.titan.core.domain.healthconnect.HealthConnectBodyRecord
import com.titan.core.domain.healthconnect.HealthConnectImportedBodyRecord
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.repository.MeasurementsToShare
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The body measurement history through the repository, over a real SQLite.
 *
 * What the tests are about is the round trip: every field the body screen offers has to come
 * back as it went in, and a field the user left blank has to come back blank rather than as a
 * zero somebody could mistake for a measurement of nothing.
 */
class BodyMeasurementRepositoryImplTest : RoomTestBase() {

    private companion object {
        /** A full entry, so a dropped field shows up as an inequality rather than a null. */
        val FULL = BodyMeasurement(
            weight = 79_800_000,
            chest = 1_040,
            waist = 820,
            arm = 385,
            thigh = 610,
            bodyFat = 155,
            notes = "morning, fasted",
            createdAt = 1_700_000_000_000,
            updatedAt = 1_700_000_000_000,
        )
    }

    private val repository by lazy {
        BodyMeasurementRepositoryImpl(
            bodyMeasurementDao = db.bodyMeasurementDao(),
            bodyMeasurementMapper = BodyMeasurementMapper(),
        )
    }

    @Test
    fun `every measurement survives the round trip`() =
        runBlocking {
            val id = repository.insert(FULL)

            assertEquals(FULL.copy(id = id), repository.getLatest().first())
        }

    @Test
    fun `an entry of weight alone is stored without the rest`() =
        runBlocking {
            val weighIn = BodyMeasurement(weight = 80_000_000, createdAt = 100, updatedAt = 100)

            val id = repository.insert(weighIn)

            assertEquals(weighIn.copy(id = id), repository.getLatest().first())
        }

    @Test
    fun `an entry with no weight in it is stored just as readily`() =
        runBlocking {
            // The other half of independent optionality: a user tracking a cut logs a waist
            // without stepping on the scale, and must not have to invent a weight to do it.
            val tapeOnly = BodyMeasurement(waist = 820, createdAt = 100, updatedAt = 100)

            val id = repository.insert(tapeOnly)

            assertEquals(tapeOnly.copy(id = id), repository.getLatest().first())
            assertNull(repository.getLatest().first()?.weight)
        }

    @Test
    fun `history comes back newest first`() =
        runBlocking {
            repository.insert(FULL.copy(createdAt = 100, updatedAt = 100))
            repository.insert(FULL.copy(createdAt = 300, updatedAt = 300))
            repository.insert(FULL.copy(createdAt = 200, updatedAt = 200))

            assertEquals(
                listOf(300L, 200L, 100L),
                repository.getAll().first().map { it.createdAt },
            )
        }

    @Test
    fun `the latest entry is the one taken most recently, not the one typed last`() =
        runBlocking {
            // `createdAt` is when the measurement was taken, so an entry logged this evening
            // for yesterday's weigh-in does not displace this morning's.
            repository.insert(FULL.copy(weight = 79_000_000, createdAt = 300, updatedAt = 300))
            repository.insert(FULL.copy(weight = 81_000_000, createdAt = 100, updatedAt = 400))

            assertEquals(79_000_000L, repository.getLatest().first()?.weight)
        }

    @Test
    fun `two entries taken at the same moment are ordered newest-written first`() =
        runBlocking {
            // A weigh-in and a set of circumferences logged for the same moment tie on
            // `created_at`, and "the latest entry" has to be the one written last rather than
            // whichever row the query plan reaches first.
            repository.insert(FULL.copy(weight = 81_000_000, createdAt = 100, updatedAt = 100))
            val second = repository.insert(FULL.copy(weight = 79_000_000, createdAt = 100, updatedAt = 100))

            assertEquals(second, repository.getLatest().first()?.id)
            assertEquals(second, repository.getAll().first().first().id)
        }

    @Test
    fun `latest is null before anything is logged`() =
        runBlocking {
            assertNull(repository.getLatest().first())
            assertTrue(repository.getAll().first().isEmpty())
        }

    @Test
    fun `an update clears a measurement the user removed`() =
        runBlocking {
            val id = repository.insert(FULL)

            repository.update(FULL.copy(id = id, waist = null, notes = null))

            val stored = repository.getLatest().first()
            assertNull(stored?.waist)
            assertNull(stored?.notes)
            assertEquals(FULL.chest, stored?.chest)
        }

    @Test
    fun `a deleted entry leaves the rest of the history alone`() =
        runBlocking {
            val kept = repository.insert(FULL.copy(createdAt = 100, updatedAt = 100))
            val removed = repository.insert(FULL.copy(createdAt = 200, updatedAt = 200))

            repository.delete(removed)

            assertEquals(listOf(kept), repository.getAll().first().map { it.id })
        }

    @Test
    fun `deleting an id nothing holds is not an error`() =
        runBlocking {
            repository.delete(404)

            assertTrue(repository.getAll().first().isEmpty())
        }

    @Test
    fun `an imported entry keeps its mark through the round trip`() =
        runBlocking {
            val imported = FULL.copy(fromHealthConnect = true)

            val id = repository.insert(imported)

            assertEquals(imported.copy(id = id), repository.get(id))
        }

    @Test
    fun `get answers null for an id with no row`() =
        runBlocking {
            assertNull(repository.get(42L))
        }

    @Test
    fun `the measured range is half open and oldest first`() =
        runBlocking {
            listOf(99L, 100L, 150L, 200L).shuffled().forEach { at ->
                repository.insert(BodyMeasurement(weight = 80_000_000, createdAt = at, updatedAt = at))
            }

            assertEquals(listOf(100L, 150L), repository.getMeasuredBetween(100L, 200L).map { it.createdAt })
        }

    @Test
    fun `a Health Connect import stores its entries, its completions and its records`() =
        runBlocking {
            val earlier = repository.insert(
                BodyMeasurement(weight = 80_000_000, createdAt = 50, updatedAt = 50, fromHealthConnect = true),
            )

            repository.saveHealthConnectImport(
                added = listOf(
                    BodyMeasurement(weight = 80_000_000, createdAt = 100, updatedAt = 100, fromHealthConnect = true),
                    BodyMeasurement(bodyFat = 150, createdAt = 200, updatedAt = 200, fromHealthConnect = true),
                ),
                completed = listOf(
                    BodyMeasurement(
                        id = earlier,
                        weight = 80_000_000,
                        bodyFat = 170,
                        createdAt = 50,
                        updatedAt = 300,
                        fromHealthConnect = true,
                    ),
                ),
                records = listOf(
                    bodyRecord("w-1", 100),
                    bodyRecord("f-1", 200, HealthConnectBodyMetric.BODY_FAT),
                    bodyRecord("f-0", 50, HealthConnectBodyMetric.BODY_FAT),
                ),
                forgetBefore = 0,
            )

            val all = repository.getAll().first()
            assertEquals(listOf(200L, 100L, 50L), all.map { it.createdAt })
            assertTrue(all.all { it.fromHealthConnect })
            assertEquals(170, repository.get(earlier)?.bodyFat)
            assertEquals(
                setOf(
                    HealthConnectImportedBodyRecord("w-1", 100, HealthConnectBodyMetric.WEIGHT),
                    HealthConnectImportedBodyRecord("f-1", 200, HealthConnectBodyMetric.BODY_FAT),
                    HealthConnectImportedBodyRecord("f-0", 50, HealthConnectBodyMetric.BODY_FAT),
                ),
                repository.getImportedRecords(measuredFrom = 0).toSet(),
            )
        }

    @Test
    fun `imported records outlive their entries and leave with the window`() =
        runBlocking {
            repository.saveHealthConnectImport(
                added = listOf(BodyMeasurement(weight = 80_000_000, createdAt = 100, updatedAt = 100)),
                completed = emptyList(),
                records = listOf(bodyRecord("old", 100), bodyRecord("recent", 500)),
                forgetBefore = 0,
            )
            repository.delete(repository.getAll().first().single().id)

            assertEquals(setOf("old", "recent"), importedIds(measuredFrom = 0))
            assertEquals(setOf("recent"), importedIds(measuredFrom = 200))

            // A record dealt with again keeps its row; the one now out of the window goes.
            repository.saveHealthConnectImport(
                added = emptyList(),
                completed = emptyList(),
                records = listOf(bodyRecord("recent", 500)),
                forgetBefore = 200,
            )

            assertEquals(setOf("recent"), importedIds(measuredFrom = 0))
        }

    @Test
    fun `entries to share hold a weight or a body fat, were logged here, and come newest first a page at a time`() =
        runBlocking {
            val old = repository.insert(BodyMeasurement(weight = 80_000_000, createdAt = 100, updatedAt = 100))
            val fat = repository.insert(BodyMeasurement(bodyFat = 160, createdAt = 200, updatedAt = 200))
            val tie = repository.insert(BodyMeasurement(weight = 79_000_000, createdAt = 200, updatedAt = 200))
            repository.insert(BodyMeasurement(waist = 820, createdAt = 300, updatedAt = 300))
            repository.insert(
                BodyMeasurement(weight = 78_000_000, createdAt = 400, updatedAt = 400, fromHealthConnect = true),
            )

            assertEquals(
                MeasurementsToShare(withWeight = 2, withBodyFat = 1, withEither = 3),
                repository.countToShare(0),
            )
            assertEquals(
                MeasurementsToShare(withWeight = 1, withBodyFat = 1, withEither = 2),
                repository.countToShare(150),
            )
            val first = repository.getToShare(0, true, true, Long.MAX_VALUE, Long.MAX_VALUE, limit = 2)
            val second = repository.getToShare(0, true, true, first.last().createdAt, first.last().id, limit = 2)
            assertEquals(listOf(tie, fat), first.map(BodyMeasurement::id))
            assertEquals(listOf(old), second.map(BodyMeasurement::id))
            assertEquals(
                listOf(tie, fat),
                repository.getToShare(150, true, true, Long.MAX_VALUE, Long.MAX_VALUE, 10).map { it.id },
            )
        }

    /** Each figure's write is granted on its own, so an entry is sent only for a figure it holds. */
    @Test
    fun `entries to share are only those holding a figure asked for, and an empty range counts zero`() =
        runBlocking {
            val weight = repository.insert(BodyMeasurement(weight = 80_000_000, createdAt = 100, updatedAt = 100))
            val fat = repository.insert(BodyMeasurement(bodyFat = 160, createdAt = 200, updatedAt = 200))
            val both = repository.insert(
                BodyMeasurement(weight = 79_000_000, bodyFat = 150, createdAt = 300, updatedAt = 300),
            )

            assertEquals(
                listOf(both, weight),
                repository.getToShare(0, true, false, Long.MAX_VALUE, Long.MAX_VALUE, 10).map { it.id },
            )
            assertEquals(
                listOf(both, fat),
                repository.getToShare(0, false, true, Long.MAX_VALUE, Long.MAX_VALUE, 10).map { it.id },
            )
            assertTrue(repository.getToShare(0, false, false, Long.MAX_VALUE, Long.MAX_VALUE, 10).isEmpty())
            assertEquals(
                MeasurementsToShare(withWeight = 0, withBodyFat = 0, withEither = 0),
                repository.countToShare(400),
            )
        }

    @Test
    fun `an imported record naming a figure this build does not know is left out`() =
        runBlocking {
            db.bodyMeasurementDao().insertImportedRecords(
                listOf(
                    HealthConnectBodyImportEntity("known", 100, HealthConnectBodyMetric.WEIGHT.name),
                    HealthConnectBodyImportEntity("unknown", 100, "HEIGHT"),
                ),
            )

            assertEquals(setOf("known"), importedIds(measuredFrom = 0))
        }

    private suspend fun importedIds(measuredFrom: Long): Set<String> =
        repository.getImportedRecords(measuredFrom).map(HealthConnectImportedBodyRecord::id).toSet()

    private fun bodyRecord(
        id: String,
        measuredAt: Long,
        metric: HealthConnectBodyMetric = HealthConnectBodyMetric.WEIGHT,
    ) = HealthConnectBodyRecord(
        id = id,
        reading = HealthConnectBodyReading(metric, measuredAt = measuredAt, value = 150),
        writtenByThisApp = false,
    )
}
