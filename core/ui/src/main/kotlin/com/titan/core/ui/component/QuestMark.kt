package com.titan.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.QuestMetric
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.TitanTheme

/**
 * A quest's mark: the glyph for what it counts, on the tinted round ground its metric owns.
 *
 * @param size the mark's diameter.
 */
@Composable
fun QuestMark(
    metric: QuestMetric,
    modifier: Modifier = Modifier,
    isComplete: Boolean = false,
    size: Dp = QUEST_MARK_SIZE,
) {
    val quest = TitanTheme.quest
    val container = if (isComplete) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        when (metric) {
            QuestMetric.SESSIONS_FINISHED -> quest.sessions
            QuestMetric.RECORDS_BROKEN -> quest.records
            QuestMetric.VOLUME_MILLIGRAMS -> quest.volume
        }
    }
    val tint = if (isComplete) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        when (metric) {
            QuestMetric.SESSIONS_FINISHED -> quest.onSessions
            QuestMetric.RECORDS_BROKEN -> quest.onRecords
            QuestMetric.VOLUME_MILLIGRAMS -> quest.onVolume
        }
    }

    IconTile(
        icon = if (isComplete) Icons.Outlined.Check else metric.icon(),
        modifier = modifier.size(size),
        size = size,
        tint = tint,
        container = container,
        shape = CircleShape,
    )
}

/** The glyph for what a metric counts. */
private fun QuestMetric.icon(): ImageVector =
    when (this) {
        QuestMetric.SESSIONS_FINISHED -> Icons.Outlined.FitnessCenter
        QuestMetric.RECORDS_BROKEN -> Icons.Outlined.EmojiEvents
        QuestMetric.VOLUME_MILLIGRAMS -> Icons.Outlined.Scale
    }

/** The mark beside a quest on the board. */
val QUEST_MARK_SIZE: Dp = 44.dp

/** The mark on a dashboard row, where it hints at the metric. */
val QUEST_MARK_COMPACT_SIZE: Dp = 32.dp

// Previews

@Preview(name = "Quest marks")
@Composable
fun QuestMarkPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        QuestMarkRow()
    }
}

@Preview(name = "Quest marks - dark")
@Composable
fun QuestMarkDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        QuestMarkRow()
    }
}

@Composable
private fun QuestMarkRow() {
    Box(modifier = Modifier.padding(TitanTheme.spacing.md)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuestMetric.entries.forEach { metric -> QuestMark(metric = metric) }
            QuestMark(metric = QuestMetric.SESSIONS_FINISHED, isComplete = true)
        }
    }
}
