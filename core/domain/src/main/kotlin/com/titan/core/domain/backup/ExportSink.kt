package com.titan.core.domain.backup

/** Where an export's bytes go, one chunk at a time. */
fun interface ExportSink {

    /** Appends [chunk] to the document. */
    suspend fun write(chunk: String)
}
