// proof:target core/data
package com.titan.core.data.healthconnect

import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectSetMetric
import org.junit.Assert.assertEquals
import org.junit.Test

/** `healthconnect/record-ids-are-distinct` over ids and times that run into one another. */
class RecordIdProof {

    private val ids = listOf(1L, 2L, 11L, 12L, 111L, 112L, 1_112L, Long.MAX_VALUE)
    private val times = listOf(-11L, -1L, 0L, 1L, 11L, 112L, 1_750_000_000_000L)
    private val sessions = ids.flatMap { id -> times.map { id to it } }

    @Test
    fun `no two records share an id`() {
        val written = sessions.flatMap { (id, at) ->
            listOf(clientRecordIdFor(id, at), caloriesClientRecordIdFor(id, at)) +
                HealthConnectBodyMetric.entries.map { bodyClientRecordIdFor(it, id, at) } +
                HealthConnectSetMetric.entries.flatMap { metric -> ids.map { setFigureClientRecordIdFor(metric, id, at, it) } }
        }
        assertEquals(written.size, written.toSet().size)
    }

    @Test
    fun `a set's id is read back for its own metric and session alone`() {
        val keys = HealthConnectSetMetric.entries.flatMap { metric -> sessions.map { metric to it } }
        for ((metric, session) in keys) {
            val written = setFigureClientRecordIdFor(metric, session.first, session.second, setId = 12)
            for ((otherMetric, other) in keys) {
                val expected = 12L.takeIf { metric == otherMetric && session == other }
                assertEquals(expected, setIdOf(written, otherMetric, other.first, other.second))
            }
        }
    }
}
