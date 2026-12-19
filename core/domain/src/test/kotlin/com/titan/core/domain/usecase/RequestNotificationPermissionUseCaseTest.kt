package com.titan.core.domain.usecase

import com.titan.core.domain.fake.FakeNotificationPermission
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Whether the system permission prompt should go up, and the memory of having raised it. */
class RequestNotificationPermissionUseCaseTest {

    private val preferences = FakeUserPreferencesRepository()
    private val permission = FakeNotificationPermission(allowed = false)

    private val requestPermission = RequestNotificationPermissionUseCase(preferences, permission)

    @Test
    fun `a fresh install on Android 13 is asked, once`() =
        runTest {
            assertTrue(requestPermission())

            assertFalse(requestPermission())
        }

    @Test
    fun `the asking is recorded before the answer arrives`() =
        runTest {
            requestPermission()

            assertTrue(preferences.observe().first().notifications.permissionRequested)
        }

    @Test
    fun `nothing is asked when notifications already get through`() =
        runTest {
            permission.allowed = true

            assertFalse(requestPermission())
            assertFalse(preferences.observe().first().notifications.permissionRequested)
        }

    @Test
    fun `nothing is asked on a version with no runtime permission`() =
        runTest {
            permission.runtimePermissionRequired = false

            assertFalse(requestPermission())
            assertFalse(preferences.observe().first().notifications.permissionRequested)
        }
}
