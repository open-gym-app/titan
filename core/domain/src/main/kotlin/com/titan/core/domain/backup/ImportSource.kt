package com.titan.core.domain.backup

import java.io.InputStream

/** Where an import's bytes come from, one stream at a time. */
fun interface ImportSource {

    /** Opens a fresh stream over the document's UTF-8 bytes. */
    fun open(): InputStream
}
