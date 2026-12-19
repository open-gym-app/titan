package com.titan.core.domain.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a fresh install wants to hear, and the rule that turns two facts into a rendered state. */
class NotificationPreferencesTest {

    @Test
    fun `a fresh install wants the rest timer and nothing else`() {
        assertEquals(setOf(NotificationKind.REST_TIMER), NotificationPreferences().enabled)

        assertEquals(NotificationPreferences.DEFAULT_ENABLED, NotificationPreferences().enabled)
    }

    @Test
    fun `a fresh install has not been asked for the permission`() {
        assertFalse(NotificationPreferences().permissionRequested)
    }

    @Test
    fun `turning a kind on and off again leaves the others alone`() {
        val preferences = NotificationPreferences()
            .with(NotificationKind.REMINDERS, enabled = true)
            .with(NotificationKind.SESSION, enabled = true)
            .with(NotificationKind.SESSION, enabled = false)

        assertTrue(NotificationKind.REMINDERS in preferences)
        assertFalse(NotificationKind.SESSION in preferences)
        assertTrue(NotificationKind.REST_TIMER in preferences)
    }

    @Test
    fun `turning on a kind that is already on changes nothing`() {
        val preferences = NotificationPreferences()

        assertEquals(preferences, preferences.with(NotificationKind.REST_TIMER, enabled = true))
    }

    @Test
    fun `allowed notifications are granted, whatever else is true`() {
        NotificationKind.entries.forEach { _ ->
            listOf(true, false).forEach { required ->
                listOf(true, false).forEach { asked ->
                    assertEquals(
                        NotificationPermissionState.GRANTED,
                        NotificationPermissionState.of(
                            allowed = true,
                            runtimePermissionRequired = required,
                            alreadyRequested = asked,
                        ),
                    )
                }
            }
        }
    }

    @Test
    fun `a prompt that has never been raised is not a refusal`() {
        assertEquals(
            NotificationPermissionState.NOT_REQUESTED,
            NotificationPermissionState.of(
                allowed = false,
                runtimePermissionRequired = true,
                alreadyRequested = false,
            ),
        )
    }

    @Test
    fun `a prompt that has been raised and left us without the permission is a refusal`() {
        assertEquals(
            NotificationPermissionState.DENIED,
            NotificationPermissionState.of(
                allowed = false,
                runtimePermissionRequired = true,
                alreadyRequested = true,
            ),
        )
    }

    @Test
    fun `with no runtime permission to ask for, not allowed means denied`() {
        assertEquals(
            NotificationPermissionState.DENIED,
            NotificationPermissionState.of(
                allowed = false,
                runtimePermissionRequired = false,
                alreadyRequested = false,
            ),
        )
    }

    @Test
    fun `only granted counts as granted`() {
        assertTrue(NotificationPermissionState.GRANTED.isGranted)
        assertFalse(NotificationPermissionState.NOT_REQUESTED.isGranted)
        assertFalse(NotificationPermissionState.DENIED.isGranted)
    }
}
