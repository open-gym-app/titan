package com.titan.core.data.healthconnect

import android.health.connect.HealthConnectException
import android.os.Build
import androidx.annotation.RequiresApi
import com.titan.core.domain.healthconnect.HealthConnectError

/** Tells a queued job's Health Connect failures apart: a refusal, a rate limit, or anything else. */
internal object HealthConnectFailures {

    /**
     * Whether [failure] says the app may not do this: Health Connect missing, or the permission not granted or revoked
     * since.
     */
    fun isRefusal(failure: Throwable): Boolean = failure is HealthConnectError || failure is SecurityException

    /**
     * Whether [failure] is a rate limit, or a provider busy importing a backup. From Android 14 the client wraps the
     * platform's [HealthConnectException] in an `IllegalStateException`. Below, the provider app's code reaches us only
     * as a message.
     */
    fun isRateLimit(failure: Throwable): Boolean =
        generateSequence(failure) { it.cause.takeIf { cause -> cause !== it } }
            .take(MAX_CAUSES)
            .any { cause -> cause.isPlatformRateLimit() || cause.message.namesRateLimit() }

    private fun Throwable.isPlatformRateLimit(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && platformRateLimit(this)

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun platformRateLimit(failure: Throwable): Boolean =
        failure is HealthConnectException &&
            (
                failure.errorCode == HealthConnectException.ERROR_RATE_LIMIT_EXCEEDED ||
                    failure.errorCode == HealthConnectException.ERROR_DATA_SYNC_IN_PROGRESS
                )

    private fun String?.namesRateLimit(): Boolean {
        val message = this?.lowercase() ?: return false
        return RATE_LIMIT_WORDS.any { it in message }
    }

    private const val MAX_CAUSES = 8

    private val RATE_LIMIT_WORDS = listOf("rate limit", "rate-limit", "quota")
}
