package com.titan.feature.home.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.format.formatAsClock
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.home.R
import com.titan.feature.home.ResumeState
import com.titan.feature.home.SessionPosition

/** The workout the app is still holding open, and the two things that can be done about it. */
@Composable
fun ResumeCard(
    resume: ResumeState,
    onResume: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spoken = resume.spokenDescription()

    TitanCard(accented = true, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .clickable(
                    onClickLabel = stringResource(R.string.home_resume_action),
                    onClick = onResume,
                )
                .semantics(mergeDescendants = true) { contentDescription = spoken }
                .padding(TitanTheme.spacing.card),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        ) {
            val status = stringResource(
                if (resume.isPaused) R.string.home_resume_paused else R.string.home_resume_running,
            )
            val eyebrow = stringResource(
                R.string.home_resume_eyebrow,
                status,
                resume.elapsed.formatAsClock(),
            )
            val title = resume.name ?: formatSessionDate(resume.startedAt)
            Eyebrow(
                text = eyebrow,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clearAndSetSemantics { },
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            resume.position?.let { position ->
                Text(
                    text = position.label(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Actions(
                onResume = onResume,
                onDiscard = onDiscard,
                modifier = Modifier.padding(top = TitanTheme.spacing.md),
            )
        }
    }
}

/** The banner as one sentence: what the workout is doing and for how long, what it is called, and where it was left. */
@Composable
private fun ResumeState.spokenDescription(): String {
    val status = stringResource(if (isPaused) R.string.home_resume_paused else R.string.home_resume_running)
    val opening = stringResource(
        R.string.home_resume_description,
        stringResource(R.string.home_resume_eyebrow, status, elapsed.formatAsClock()),
        name ?: formatSessionDate(startedAt),
    )

    return position?.let { stringResource(R.string.home_resume_description, opening, it.label()) }
        ?: opening
}

/** The two things that can be done about the workout: side by side, or stacked once the type is too large for that. */
@Composable
private fun Actions(
    onResume: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stacked = LocalDensity.current.fontScale >= STACKED_FONT_SCALE
    val resume: @Composable (Modifier) -> Unit = { buttonModifier ->
        Button(
            onClick = onResume,
            shape = MaterialTheme.shapes.small,
            modifier = buttonModifier,
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.padding(end = TitanTheme.spacing.xs),
            )
            Eyebrow(
                text = stringResource(R.string.home_resume_action),
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
    val discard: @Composable (Modifier) -> Unit = { buttonModifier ->
        OutlinedButton(
            onClick = onDiscard,
            shape = MaterialTheme.shapes.small,
            modifier = buttonModifier,
        ) {
            Text(
                text = stringResource(R.string.home_resume_discard),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (stacked) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        ) {
            resume(Modifier.fillMaxWidth())
            discard(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            resume(Modifier.weight(1f))
            discard(Modifier)
        }
    }
}

/** The font scale at which the two actions stop fitting across a phone and stack. */
private const val STACKED_FONT_SCALE = 1.3f

/** `Bench press · set 3`. */
@Composable
private fun SessionPosition.label(): String = stringResource(R.string.home_resume_position, exerciseName, setNumber)
