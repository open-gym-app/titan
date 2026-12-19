package com.titan.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The app's promise to open no network connection, asserted against the files that ship it. */
class NetworkPolicyTest {

    @Test
    fun `manifest wires the network security config`() {
        val application = parse("src/main/AndroidManifest.xml").elements("application").single()

        assertEquals("@xml/network_security_config", application.getAttribute("android:networkSecurityConfig"))
        assertFalse(
            "usesCleartextTraffic must stay absent: the config owns that decision",
            application.hasAttribute("android:usesCleartextTraffic"),
        )
    }

    @Test
    fun `network security config refuses cleartext and trusts no authority`() {
        val config = parse("src/main/res/xml/network_security_config.xml")
        val base = config.elements("base-config").single()

        assertEquals("false", base.getAttribute("cleartextTrafficPermitted"))
        assertEquals("trust-anchors must be present to replace the system set", 1, base.elements("trust-anchors").size)
        assertTrue("no authority may be trusted anywhere", config.elements("certificates").isEmpty())
        assertTrue("no domain may be carved out of the block", config.elements("domain-config").isEmpty())
    }

    @Test
    fun `the app manifest strips internet from every dependency`() {
        val removed = parse("src/main/AndroidManifest.xml").elements("uses-permission").filter {
            it.getAttribute("android:name") == INTERNET && it.getAttribute("tools:node") == "remove"
        }

        assertEquals(1, removed.size)
    }

    @Test
    fun `no module requests the internet permission`() {
        val root = File("..").canonicalFile
        val manifests = root.walkTopDown()
            .onEnter { it == root || (it.name != "build" && !it.name.startsWith(".")) }
            .filter { it.name == "AndroidManifest.xml" && it.parentFile?.parentFile?.name == "src" }
            .toList()

        assertTrue("expected to find the project's manifests", manifests.size > 1)
        val offenders = manifests.filter { manifest ->
            parse(manifest.path).elements("uses-permission").any {
                it.getAttribute("android:name") == INTERNET && it.getAttribute("tools:node") != "remove"
            }
        }
        assertEquals("manifests requesting INTERNET: $offenders", emptyList<File>(), offenders)
    }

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

    private companion object {
        const val INTERNET = "android.permission.INTERNET"
    }
}
