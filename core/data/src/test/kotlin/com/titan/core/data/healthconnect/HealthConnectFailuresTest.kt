package com.titan.core.data.healthconnect

import android.health.connect.HealthConnectException
import android.os.RemoteException
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectError
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

/**
 * Which failures a queued Health Connect job stops on, which it waits out, and which it merely
 * retries — in the shapes the Jetpack client really throws them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class HealthConnectFailuresTest {

    @Test
    fun `a refusal is Health Connect missing, a permission not granted, or the provider's security exception`() {
        assertTrue(HealthConnectFailures.isRefusal(HealthConnectError.NotPermitted(HealthConnectAccess.WRITE_EXERCISE)))
        assertTrue(
            HealthConnectFailures.isRefusal(HealthConnectError.Unavailable(HealthConnectAvailability.NOT_INSTALLED)),
        )
        assertTrue(HealthConnectFailures.isRefusal(SecurityException("not granted")))
        assertFalse(HealthConnectFailures.isRefusal(IOException("disk")))
    }

    /** Android 14 and later: the client wraps the platform's exception, keeping it as the cause. */
    @Test
    fun `the platform's rate limit and its data sync in progress, wrapped as the client wraps them, are rate limits`() {
        listOf(
            HealthConnectException.ERROR_RATE_LIMIT_EXCEEDED,
            HealthConnectException.ERROR_DATA_SYNC_IN_PROGRESS,
        ).forEach { code ->
            assertTrue("code $code", HealthConnectFailures.isRateLimit(IllegalStateException(platform(code, "busy"))))
        }
        assertFalse(
            HealthConnectFailures.isRateLimit(
                IllegalStateException(platform(HealthConnectException.ERROR_INTERNAL, "x")),
            ),
        )
    }

    /** Android 13 and below: the provider app's message is all there is to go on. */
    @Test
    fun `a provider message naming a rate limit or a quota is a rate limit, anywhere in the causes`() {
        // The client's own shape for a provider code it has no exception for, which a rate limit is.
        assertTrue(HealthConnectFailures.isRateLimit(UnsupportedOperationException("API call quota exceeded")))
        assertFalse(HealthConnectFailures.isRateLimit(UnsupportedOperationException("Provider not installed")))
        assertTrue(HealthConnectFailures.isRateLimit(RemoteException("Rate limited request")))
        assertTrue(HealthConnectFailures.isRateLimit(IllegalStateException("API call quota exceeded")))
        assertTrue(HealthConnectFailures.isRateLimit(RuntimeException("wrapped", IOException("rate-limit hit"))))
        assertFalse(HealthConnectFailures.isRateLimit(IOException("the provider went away")))
        assertFalse(HealthConnectFailures.isRateLimit(IllegalStateException()))
    }

    /** `HealthConnectException`'s constructor is hidden; the client builds it through the platform. */
    private fun platform(
        code: Int,
        message: String,
    ): HealthConnectException =
        HealthConnectException::class.java
            .getDeclaredConstructor(Int::class.javaPrimitiveType, String::class.java)
            .apply { isAccessible = true }
            .newInstance(code, message)
}
