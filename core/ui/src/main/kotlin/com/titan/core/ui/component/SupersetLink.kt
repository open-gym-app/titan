package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.ui.R
import com.titan.core.ui.theme.TitanTheme

/**
 * The join between one exercise and the one performed after it.
 *
 * @param isLinked whether the two exercises either side are already one superset.
 * @param groupLabel the letter of the group they are in, for the pill to name when [isLinked].
 * @param exerciseName the exercise above the join, and [nextExerciseName] the one below.
 */
@Composable
fun SupersetLink(
    isLinked: Boolean,
    exerciseName: String,
    nextExerciseName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    groupLabel: String? = null,
    enabled: Boolean = true,
) {
    val label = when {
        isLinked && groupLabel != null -> stringResource(R.string.superset_linked_label, groupLabel)
        else -> stringResource(R.string.superset_link_label)
    }
    val action = stringResource(
        if (isLinked) R.string.superset_break else R.string.superset_link,
        exerciseName,
        nextExerciseName,
    )
    val description = stringResource(R.string.superset_description, label, action)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                if (!enabled) disabled()
                onClick {
                    if (enabled) onClick()
                    enabled
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        Connector(isLinked = isLinked)

        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(percent = 50),
            color = if (isLinked) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            contentColor = if (isLinked) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = TitanTheme.spacing.lg,
                    vertical = TitanTheme.spacing.sm,
                ),
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (isLinked) Icons.Outlined.LinkOff else Icons.Outlined.Link,
                    contentDescription = null,
                    modifier = Modifier.width(ICON_SIZE).height(ICON_SIZE),
                )
                Text(
                    text = label,
                    style = TitanTheme.typography.eyebrow,
                    maxLines = 1,
                )
            }
        }

        Connector(isLinked = isLinked)
    }
}

/** The short rule above and below the pill. */
@Composable
private fun Connector(isLinked: Boolean) {
    Box(
        modifier = Modifier
            .width(CONNECTOR_WIDTH)
            .height(CONNECTOR_HEIGHT)
            .background(
                if (isLinked) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
            ),
    )
}

private val ICON_SIZE: Dp = 14.dp
private val CONNECTOR_WIDTH: Dp = 2.dp
private val CONNECTOR_HEIGHT: Dp = 8.dp
