package com.titan.core.domain.backup

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream

/** [delegate], refusing to hand over more than [limit] bytes. */
internal class CappedStream(
    delegate: InputStream,
    private val limit: Long,
) : FilterInputStream(delegate) {

    private var count = 0L

    override fun read(): Int = super.read().also { if (it >= 0) consumed(1) }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int = super.read(buffer, offset, length).also { if (it > 0) consumed(it.toLong()) }

    override fun skip(n: Long): Long = super.skip(n).also { consumed(it) }

    override fun markSupported(): Boolean = false

    private fun consumed(bytes: Long) {
        count += bytes
        if (count > limit) throw SourceTooLargeException(limit)
    }
}

/** Thrown by [CappedStream], and an [IOException]. */
internal class SourceTooLargeException(val limitBytes: Long) :
    IOException("the file is larger than $limitBytes bytes")
