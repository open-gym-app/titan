package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.R
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme

/** A titled block of rows: the eyebrow, and the card under it. */
@Composable
fun PreferenceGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        Eyebrow(text = title, modifier = Modifier.padding(start = TitanTheme.spacing.xs))
        TitanCard(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

/**
 * A row that opens something: a picker, or a link out of the app.
 *
 * @param value the current setting, drawn in the mono numeric role on the right.
 * @param external draws the outbound-link glyph.
 * @param destructive paints the label in the error role.
 * @param enabled false for an action that has nothing to act on right now.
 * @param leading an optional mark before the label, in the neutral tile [PreferenceSoonRow] draws its own in.
 */
@Composable
fun PreferenceRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    supporting: String? = null,
    external: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    leading: ImageVector? = null,
) {
    PreferenceRowLayout(
        label = label,
        value = value,
        supporting = supporting,
        leading = leading,
        labelColor = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
            destructive -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurface
        },
        trailingIcon = when {
            !enabled -> null
            external -> Icons.AutoMirrored.Filled.OpenInNew
            else -> Icons.AutoMirrored.Filled.KeyboardArrowRight
        },
        trailingIconDescription = if (external && enabled) {
            stringResource(
                R.string.preference_opens_externally,
            )
        } else {
            null
        },
        valueIsState = true,
        modifier = modifier
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { if (value != null) stateDescription = value },
    )
}

/**
 * A row that is a setting in itself: on or off, no picker in between.
 *
 * @param badge a short flag drawn between the label and the switch — "Blocked", where the user has turned something on
 *   that the system is not letting through.
 * @param badgeTone how loud the badge is.
 */
@Composable
fun PreferenceSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    badge: String? = null,
    badgeTone: BadgeTone = BadgeTone.NEUTRAL,
) {
    PreferenceRowLayout(
        label = label,
        value = null,
        supporting = supporting,
        labelColor = MaterialTheme.colorScheme.onSurface,
        trailingIcon = null,
        trailingIconDescription = null,
        badge = badge,
        badgeTone = badgeTone,
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = null,
            )
        },
        modifier = modifier.toggleable(
            value = checked,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
    )
}

/** A row that states something and cannot be tapped: the version, the font scale. */
@Composable
fun PreferenceInfoRow(
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    supporting: String? = null,
) {
    PreferenceRowLayout(
        label = label,
        value = value,
        supporting = supporting,
        labelColor = MaterialTheme.colorScheme.onSurface,
        trailingIcon = null,
        trailingIconDescription = null,
        modifier = modifier,
    )
}

/**
 * A row for a feature that has not shipped yet.
 *
 * @param leading a mark drawn before the label, in the neutral tile [PreferenceRow]'s own `leading` shares.
 */
@Composable
fun PreferenceSoonRow(
    label: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    leading: ImageVector? = null,
) {
    PreferenceRowLayout(
        label = label,
        value = null,
        supporting = supporting,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        trailingIcon = null,
        trailingIconDescription = null,
        badge = stringResource(R.string.preference_soon),
        leading = leading,
        modifier = modifier.semantics(mergeDescendants = true) { disabled() },
    )
}

/**
 * The shared shape of every row above: an optional mark, the label and its supporting line on the left, an optional
 * value and an optional affordance on the right.
 *
 * @param valueIsState the caller has put [value] in the semantics tree as the row's state.
 */
@Composable
private fun PreferenceRowLayout(
    label: String,
    value: String?,
    supporting: String?,
    labelColor: Color,
    trailingIcon: ImageVector?,
    trailingIconDescription: String?,
    modifier: Modifier = Modifier,
    badge: String? = null,
    badgeTone: BadgeTone = BadgeTone.NEUTRAL,
    leading: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    valueIsState: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MIN_TOUCH_TARGET)
            .padding(horizontal = TitanTheme.spacing.xl, vertical = TitanTheme.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        if (leading != null) {
            IconTile(
                icon = leading,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                container = MaterialTheme.colorScheme.surfaceContainer,
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = labelColor,
            )
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (value != null) {
            Text(
                text = value,
                style = TitanTheme.typography.numeric,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = if (valueIsState) Modifier.clearAndSetSemantics { } else Modifier,
            )
        }

        if (badge != null) {
            TitanBadge(text = badge, tone = badgeTone)
        }

        trailing?.invoke()

        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = trailingIconDescription,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(CHEVRON_SIZE),
            )
        }
    }
}

/** The chevron, a size down from Material's 24dp default. */
private val CHEVRON_SIZE = 18.dp

// Previews

@Preview(name = "Preference rows", widthDp = 360, heightDp = CATALOGUE_HEIGHT_DP)
@Composable
fun PreferenceRowPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        PreferenceRowCatalogue()
    }
}

@Preview(name = "Preference rows, dark", widthDp = 360, heightDp = CATALOGUE_HEIGHT_DP)
@Composable
fun PreferenceRowDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        PreferenceRowCatalogue()
    }
}

@Composable
private fun PreferenceRowCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        PreferenceGroup(title = "Appearance") {
            PreferenceRow(label = "Theme", value = "Auto", onClick = {})
            HairlineDivider()
            PreferenceRow(label = "Units", value = "Metric", onClick = {})
            HairlineDivider()
            PreferenceInfoRow(label = "Version", value = "1.0.0")
        }
        PreferenceGroup(title = "Notifications") {
            PreferenceSwitchRow(label = "Workout reminders", checked = false, onCheckedChange = {})
            HairlineDivider()
            PreferenceSwitchRow(
                label = "Rest timer",
                supporting = "When the rest ends with the app closed",
                checked = true,
                badge = "Blocked",
                badgeTone = BadgeTone.CRITICAL,
                onCheckedChange = {},
            )
        }
        PreferenceGroup(title = "Data") {
            PreferenceSoonRow(label = "Backup", supporting = "Coming in a later release")
            HairlineDivider()
            PreferenceRow(label = "Source code", supporting = "github.com", external = true, onClick = {})
            HairlineDivider()
            PreferenceRow(label = "Delete all data", destructive = true, onClick = {})
        }
    }
}

/** Tall enough for the whole catalogue. */
private const val CATALOGUE_HEIGHT_DP = 640
