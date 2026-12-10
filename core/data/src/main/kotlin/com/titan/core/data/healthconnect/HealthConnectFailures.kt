package com.titan.core.data.healthconnect

import android.health.connect.HealthConnectException
import android.os.Build
import androidx.annotation.RequiresApi
import com.titan.core.domain.healthconnect.HealthConnectError

/**
 * What a failure from Health Connect means for a queued job: a refusal to stop on, a rate limit to
 * wait out, or anything else, which is retried a few times.
 *
 * Here, beside the adapter, because telling them apart means knowing what the Jetpack client
 * throws, and the domain does not see the client.
 */
internal object HealthConnectFailures {

    /**
     * Whether [failure] says the app may not do this: Health Connect missing or the permission not
     * granted ([HealthConnectError]), or the grant taken back between the check and the call, which
     * the provider reports as a `SecurityException`. A retry would be refused the same way.
     */
    fun isRefusal(failure: Throwable): Boolean = failure is HealthConnectError || failure is SecurityException

    /**
     * Whether [failure] is Health Connect asking the app to slow down — a call that will work once
     * some time has passed, and so is waited out rather than counted as a failure.
     *
     * Two shapes, one per provider. From Android 14 the provider is the platform's, and the client
     * wraps a rate limit as an `IllegalStateException` whose cause is a [HealthConnectException]
     * with [HealthConnectException.ERROR_RATE_LIMIT_EXCEEDED] (the client's `toKtException` maps
     * only the I/O, remote, security and argument codes, and everything else to that). A platform
     * busy importing a backup answers [HealthConnectException.ERROR_DATA_SYNC_IN_PROGRESS] the same
     * way, and that too passes. On Android 13 and below the provider is the Health Connect app,
     * whose error codes the client maps to an exception by a table of its own
     * (`ErrorStatusConverter`: security, argument, I/O and remote exceptions), and a code missing
     * from that table — a rate limit is one — to an `UnsupportedOperationException` carrying only
     * the provider's message. So the message is all there is to go on there: the provider's quota
     * message names a rate limit or a quota, which is what is matched, on any exception in the
     * chain. A failure that matches neither is retried as any other provider failure is, a few
     * times, so a missed match costs a run, not the history.
     */
    fun isRateLimit(failure: Throwable): Boolean =
        generateSequence(failure) { it.cause.takeIf { cause -> cause !== it } }
            .take(MAX_CAUSES)
            .any { cause -> cause.isPlatformRateLimit() || cause.message.namesRateLimit() }

    private fun Throwable.isPlatformRateLimit(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && platformRateLimit(this)

    /** Its own function so the platform class is only resolved on a version that has it. */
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

    /** How deep a cause chain is followed: far past any the client builds, short of a cycle. */
    private const val MAX_CAUSES = 8

    private val RATE_LIMIT_WORDS = listOf("rate limit", "rate-limit", "quota")
}
