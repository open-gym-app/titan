package com.titan.feature.settings.backup.component

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.backup.AutoBackupSchedule
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.settings.R
import com.titan.feature.settings.backup.restoreLimit
import com.titan.feature.settings.backup.statusLine

/**
 * The weekly automatic backup: the switch, what it last did, and what it does not protect.
 *
 * @param schedule what the store holds: the flag, when a run last wrote a file, whether a restore can read it, and
 *   whether the last run gave up.
 * @param saveFailed whether the last flip could not be stored.
 * @param onToggle reports the value the switch moved to.
 */
@Composable
internal fun AutoBackupSection(
    schedule: AutoBackupSchedule,
    saveFailed: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        SectionHeading(text = stringResource(R.string.backup_auto_title))
        Text(
            text = stringResource(R.string.backup_auto_detail),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = schedule.enabled,
                    role = Role.Switch,
                    onValueChange = onToggle,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.backup_auto_action),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = schedule.statusLine(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = schedule.enabled, onCheckedChange = null)
        }

        if (schedule.enabled && schedule.hasFailed) {
            Text(
                text = stringResource(R.string.backup_auto_failed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (schedule.enabled && schedule.lastSuccessAt != null && !schedule.isLastRestorable) {
            Text(
                text = stringResource(R.string.backup_auto_too_large, restoreLimit()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (saveFailed) {
            Text(
                text = stringResource(R.string.backup_auto_save_failed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Text(
            text = stringResource(R.string.backup_auto_uninstall),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// Previews

/** Every state the row has, one under the other. */
@Preview(name = "Auto backup section", showBackground = true, widthDp = 360, heightDp = 700)
@Preview(
    name = "Auto backup section, dark",
    showBackground = true,
    widthDp = 360,
    heightDp = 700,
    uiMode = UI_MODE_NIGHT_YES,
)
@Composable
fun AutoBackupSectionPreview() {
    TitanTheme {
        AutoBackupSectionCatalogue()
    }
}

@Composable
private fun AutoBackupSectionCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        AutoBackupSection(schedule = AutoBackupSchedule(), saveFailed = false, onToggle = {})
        AutoBackupSection(
            schedule = AutoBackupSchedule(enabled = true, lastSuccessAt = SAMPLE_LAST_BACKUP_AT),
            saveFailed = false,
            onToggle = {},
        )
        AutoBackupSection(
            schedule = AutoBackupSchedule(
                enabled = true,
                lastSuccessAt = SAMPLE_LAST_BACKUP_AT,
                lastFailureAt = SAMPLE_LAST_FAILURE_AT,
            ),
            saveFailed = false,
            onToggle = {},
        )
        AutoBackupSection(
            schedule = AutoBackupSchedule(
                enabled = true,
                lastSuccessAt = SAMPLE_LAST_BACKUP_AT,
                isLastRestorable = false,
            ),
            saveFailed = false,
            onToggle = {},
        )
    }
}

/** 2026-04-26. */
private const val SAMPLE_LAST_BACKUP_AT = 1_777_161_600_000L

/** A week later. */
private const val SAMPLE_LAST_FAILURE_AT = 1_777_766_400_000L
