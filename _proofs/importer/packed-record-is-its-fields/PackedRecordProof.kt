// proof:target core/domain
package com.titan.core.domain.importer.csv

import org.junit.Assert.assertEquals
import org.junit.Test

/** `importer/packed-record-is-its-fields` for every short record. */
class PackedRecordProof {

    @Test
    fun `a record reads as the fields it was made from`() {
        val texts = listOf("", "a", ",", "80.5", "\uD83C\uDFCB")
        var records = listOf(emptyList<String>())
        repeat(5) {
            records.forEach { assertEquals(it, PackedRecord(it).toList()) }
            records = records.flatMap { start -> texts.map { start + it } }
        }
    }
}
