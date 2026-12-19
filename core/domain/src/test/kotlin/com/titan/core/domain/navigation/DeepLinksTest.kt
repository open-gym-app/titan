package com.titan.core.domain.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The URIs, spelled out. */
class DeepLinksTest {

    @Test
    fun `the active session link is the scheme, the host and the id`() {
        assertEquals("titan://session/active/42", DeepLinks.activeSession(42))
    }

    @Test
    fun `the base path is the link without its id`() {
        assertEquals("titan://session/active", DeepLinks.ACTIVE_SESSION)
        assertTrue(DeepLinks.activeSession(7).startsWith("${DeepLinks.ACTIVE_SESSION}/"))
    }

    @Test
    fun `the new session link is the whole URI, not a base path`() {
        assertEquals("titan://session/new", DeepLinks.NEW_SESSION)
    }

    @Test
    fun `the two session links are different screens`() {
        assertTrue(DeepLinks.NEW_SESSION != DeepLinks.ACTIVE_SESSION)
        assertTrue(DeepLinks.NEW_SESSION.startsWith("${DeepLinks.SCHEME}://${DeepLinks.SESSION_HOST}/"))
    }

    @Test
    fun `the quest log link is the whole URI, not a base path`() {
        assertEquals("titan://progression/quests", DeepLinks.QUEST_LOG)
    }

    @Test
    fun `the manifest filter's scheme and host are the ones the links are built from`() {
        assertTrue(DeepLinks.activeSession(1).startsWith("${DeepLinks.SCHEME}://${DeepLinks.SESSION_HOST}/"))
        assertTrue(DeepLinks.QUEST_LOG.startsWith("${DeepLinks.SCHEME}://${DeepLinks.PROGRESSION_HOST}/"))
        assertTrue(DeepLinks.HISTORY_IMPORT.startsWith("${DeepLinks.SCHEME}://${DeepLinks.SETTINGS_HOST}/"))
    }

    @Test
    fun `the history import link is the whole URI, not a base path`() {
        assertEquals("titan://settings/import", DeepLinks.HISTORY_IMPORT)
    }
}
