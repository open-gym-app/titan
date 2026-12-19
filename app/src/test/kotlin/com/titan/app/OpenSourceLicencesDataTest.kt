package com.titan.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The data behind the open source licences screen, asserted against the resource the build actually packages. */
@RunWith(RobolectricTestRunner::class)
class OpenSourceLicencesDataTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `the licence data is packaged as a raw resource`() {
        assertNotEquals(
            "raw/aboutlibraries is missing: the AboutLibraries plugin generated nothing for " +
                "this variant, and the screen would crash on open",
            0,
            rawResourceId(),
        )
    }

    @Test
    fun `every library ships with a licence, and every licence with its text`() {
        val json = context.resources.openRawResource(rawResourceId()).bufferedReader().use { it.readText() }
        val root = JSONObject(json)

        val libraries = root.getJSONArray("libraries")
        assertTrue("the dependency graph produced no libraries", libraries.length() > 0)

        val licences = root.getJSONObject("licenses")
        val withoutLicence = (0 until libraries.length())
            .map { libraries.getJSONObject(it) }
            .filter { it.getJSONArray("licenses").length() == 0 }
            .map { it.getString("uniqueId") }
        assertTrue("libraries with no licence at all: $withoutLicence", withoutLicence.isEmpty())

        val withoutText = licences.keys().asSequence()
            .filter { licences.getJSONObject(it).optString("content").isBlank() }
            .toList()
        assertTrue(
            "licences with no text — add a file under config/aboutlibraries/licenses/: $withoutText",
            withoutText.isEmpty(),
        )
        assertFalse(licences.keys().asSequence().toList().isEmpty())
    }

    /** The same by-name lookup `produceLibraries()` performs. */
    private fun rawResourceId(): Int = context.resources.getIdentifier("aboutlibraries", "raw", context.packageName)
}
