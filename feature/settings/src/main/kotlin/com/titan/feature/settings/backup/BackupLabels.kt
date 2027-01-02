package com.titan.feature.settings.backup

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.backup.AutoBackupSchedule
import com.titan.core.domain.backup.ExportFormat
import com.titan.core.domain.backup.model.ImportError
import com.titan.core.domain.model.DataFootprint
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.format.formatDayAndMonth
import com.titan.core.ui.format.formatMonthAndYear
import com.titan.core.ui.format.formatPercentTenths
import com.titan.feature.settings.R
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** What each way a restore can be refused says to the user. */
@Composable
internal fun ImportError.message(): String =
    when (this) {
        is ImportError.DocumentTooLarge -> stringResource(
            R.string.backup_error_too_large,
            Formatter.formatShortFileSize(LocalContext.current, limitBytes),
        )

        is ImportError.MalformedJson -> stringResource(R.string.backup_error_malformed)

        is ImportError.UnsupportedSchemaVersion ->
            stringResource(R.string.backup_error_version, found, supported)

        is ImportError.ConstraintViolation -> stringResource(
            if (liveStateCleared) R.string.backup_error_constraint_live_state else R.string.backup_error_constraint,
        )

        is ImportError.IoFailure -> stringResource(
            if (liveStateCleared) R.string.backup_error_io_live_state else R.string.backup_error_io,
        )

        is ImportError.LiveStateNotCleared -> stringResource(R.string.backup_error_live_state)

        is ImportError.SettingsNotRestored -> pluralStringResource(
            R.plurals.backup_error_settings,
            rowsRestored.pluralQuantity(),
            formatCount(rowsRestored),
        )

        is ImportError.RemindersNotRescheduled -> pluralStringResource(
            R.plurals.backup_error_reminders,
            rowsRestored.pluralQuantity(),
            formatCount(rowsRestored),
        )
    }

/** The most a restore reads, as in `67 MB`. */
@Composable
internal fun restoreLimit(): String =
    Formatter.formatShortFileSize(LocalContext.current, ExportFormat.MAX_DOCUMENT_BYTES)

/** `Training since April 2026`, or the sentence for a device that has logged nothing. */
@Composable
internal fun DataFootprint.trainingSince(): String {
    val startedAt = firstSessionAt ?: return stringResource(R.string.backup_footprint_since_never)
    val month = YearMonth.from(Instant.ofEpochMilli(startedAt).atZone(ZoneId.systemDefault()))
    return stringResource(R.string.backup_footprint_since, formatMonthAndYear(month))
}

/** The line under the auto-backup switch: off, waiting for its first run, or `Last backup 26 Apr`. */
@Composable
internal fun AutoBackupSchedule.statusLine(): String {
    val lastSuccess = lastSuccessAt
    return when {
        !enabled -> stringResource(R.string.backup_auto_off)
        lastSuccess != null -> stringResource(R.string.backup_auto_last, formatDayAndMonth(lastSuccess))
        else -> stringResource(R.string.backup_auto_never)
    }
}

/** How far along a run is, as a screen reader says it: `40%`, `40 %`, `٤٠٪`. */
internal fun progressPercent(
    completed: Long,
    total: Long,
): String {
    val tens = (completed * PERCENT / total) / ANNOUNCEMENT_STEP_PERCENT * ANNOUNCEMENT_STEP_PERCENT
    return formatPercentTenths((tens * TENTHS_PER_PERCENT).toInt())
}

private const val PERCENT = 100

/** The step the spoken percentage moves in. */
private const val ANNOUNCEMENT_STEP_PERCENT = 10

/** [formatPercentTenths] counts in tenths of a percent; these figures are whole ones. */
private const val TENTHS_PER_PERCENT = 10

/** A row count as the quantity a `<plurals>` chooses its form by. */
internal fun Long.pluralQuantity(): Int = coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
