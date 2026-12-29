package com.titan.app

import com.titan.core.data.di.DATABASE_NAME
import com.titan.core.data.di.DATASTORE_DIRECTORY
import com.titan.core.data.photo.ProgressPhotoFiles
import com.titan.core.data.repository.InProgressSessionRepositoryImpl
import com.titan.core.data.repository.TemplateDraftRepositoryImpl
import com.titan.core.domain.backup.BackupDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The Android auto-backup boundary, asserted against the files that ship it. */
class BackupRulesTest {

    /** Every path the app persists outside `no_backup/`, as the rule files spell it. */
    private val persistedPaths = listOf(
        "database" to DATABASE_NAME,
        "database" to "$DATABASE_NAME-wal",
        "database" to "$DATABASE_NAME-shm",
        "database" to "$DATABASE_NAME-journal",
        "file" to DATASTORE_DIRECTORY,
        "file" to InProgressSessionRepositoryImpl.DOCUMENT_NAME,
        "file" to InProgressSessionRepositoryImpl.SCRATCH_NAME,
        "file" to TemplateDraftRepositoryImpl.DOCUMENT_NAME,
        "file" to TemplateDraftRepositoryImpl.SCRATCH_NAME,
        "file" to BackupDirectory.NAME,
        "external" to BackupDirectory.NAME,
        "file" to ProgressPhotoFiles.DIRECTORY,
    )

    @Test
    fun `manifest wires both rule files`() {
        val application = parse("src/main/AndroidManifest.xml").elements("application").single()

        assertEquals("true", application.getAttribute("android:allowBackup"))
        assertEquals("@xml/data_extraction_rules", application.getAttribute("android:dataExtractionRules"))
        assertEquals("@xml/backup_rules", application.getAttribute("android:fullBackupContent"))
    }

    @Test
    fun `cloud backup excludes every persisted path`() {
        assertEquals(persistedPaths, excludesIn("data-extraction-rules", "cloud-backup"))
    }

    @Test
    fun `device transfer excludes every persisted path`() {
        assertEquals(persistedPaths, excludesIn("data-extraction-rules", "device-transfer"))
    }

    @Test
    fun `the pre-Android 12 rules exclude the same paths`() {
        assertEquals(persistedPaths, excludesIn("full-backup-content"))
    }

    @Test
    fun `negative - neither file includes anything`() {
        for (root in listOf("data-extraction-rules", "full-backup-content")) {
            assertTrue(root, document(root).elements("include").isEmpty())
        }
    }

    private fun excludesIn(
        root: String,
        section: String? = null,
    ): List<Pair<String, String>> {
        val document = document(root)
        val scope = section?.let { document.elements(it).single() } ?: document
        return scope.elements("exclude").map { it.getAttribute("domain") to it.getAttribute("path") }
    }

    private fun document(root: String): Element =
        parse(
            when (root) {
                "data-extraction-rules" -> "src/main/res/xml/data_extraction_rules.xml"
                else -> "src/main/res/xml/backup_rules.xml"
            },
        ).also { assertEquals(root, it.tagName) }

    private fun parse(path: String): Element {
        val file = File(path)
        assertTrue("missing: ${file.absolutePath}", file.isFile)
        return DocumentBuilderFactory.newInstance()
            .also { it.isNamespaceAware = false }
            .newDocumentBuilder()
            .parse(file)
            .documentElement
    }

    private fun Element.elements(tagName: String): List<Element> =
        getElementsByTagName(tagName).let { nodes ->
            (0 until nodes.length).mapNotNull { nodes.item(it) as? Element }
        }
}
