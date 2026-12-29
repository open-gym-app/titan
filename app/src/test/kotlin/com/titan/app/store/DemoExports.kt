package com.titan.app.store

import java.io.File
import java.security.MessageDigest

/** The generated demo exports under `tools/demo/`, which are not committed, and the checksums that are. */
internal object DemoExports {

    private val directory: File get() = File(StoreAssets.rootDir, "tools/demo")

    /** One `<sha256>  <file name>` line per export, as `sha256sum` writes and checks them. */
    private val checksums: File get() = File(directory, "titan-demo.sha256")

    fun file(locale: StoreLocale): File = File(directory, "titan-demo-${locale.tag}.json")

    /** The committed checksum of [locale]'s export, or null when none is recorded. */
    fun checksum(locale: StoreLocale): String? = readChecksums()[file(locale).name]

    /** Writes [locale]'s export and records its checksum. */
    fun write(
        locale: StoreLocale,
        export: String,
    ) {
        file(locale).writeText(export)
        val updated = readChecksums() + (file(locale).name to sha256(export))
        checksums.writeText(updated.toSortedMap().map { (name, sum) -> "$sum  $name\n" }.joinToString(""))
    }

    fun sha256(text: String): String = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).toHexString()

    private fun readChecksums(): Map<String, String> =
        if (checksums.isFile) {
            checksums.readLines().associate { line -> line.substringAfter("  ") to line.substringBefore("  ") }
        } else {
            emptyMap()
        }
}
