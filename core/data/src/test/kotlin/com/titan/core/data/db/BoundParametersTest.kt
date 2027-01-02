package com.titan.core.data.db

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reads by a list of ids, split to fit the parameters one statement binds. */
class BoundParametersTest {

    @Test
    fun `every id is read once, in statements of fewer than 999`() =
        runBlocking {
            listOf(0, 1, 900, 901, 1_800, 2_500).forEach { count ->
                val ids = List(count) { it.toLong() }
                val reads = mutableListOf<List<Long>>()

                val rows = ids.observeInChunks { chunk ->
                    reads += chunk
                    flowOf(chunk)
                }.first()

                assertEquals(ids, rows)
                assertEquals(ids, reads.flatten())
                assertTrue(reads.all { it.size < 999 })
            }
        }
}
