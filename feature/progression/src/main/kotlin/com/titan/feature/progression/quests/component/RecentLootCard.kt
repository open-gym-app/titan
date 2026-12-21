package com.titan.feature.progression.quests.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import com.titan.core.domain.model.Rarity
import com.titan.core.ui.component.BadgeTone
import com.titan.core.ui.component.ICON_TILE_SIZE
import com.titan.core.ui.component.IconTile
import com.titan.core.ui.component.TitanBadge
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.label
import com.titan.core.ui.format.formatDayAndMonth
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.feature.progression.quests.LootDrop
import com.titan.feature.progression.quests.dropSourceLabel
import com.titan.feature.progression.quests.label

/** The latest drops: what fell out, how rare it was, and what produced it. */
@Composable
internal fun RecentLootCard(
    drops: List<LootDrop>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
    ) {
        for (drop in drops) {
            LootRow(drop = drop)
        }
    }
}

@Composable
private fun LootRow(drop: LootDrop) {
    val rarity = drop.collectible?.rarity
    val notable = rarity.isNotable()

    val name = drop.collectible.label()
    val band = rarity.label()
    val source = dropSourceLabel(drop.item.source)
    val date = formatDayAndMonth(drop.item.acquiredAt.toEpochMilli())
    val spoken = stringResource(R.string.quest_log_loot_description, name, band, source, date)

    TitanCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(TitanTheme.spacing.screen)
                .clearAndSetSemantics { contentDescription = spoken },
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(
                icon = Icons.Outlined.Diamond,
                size = ICON_TILE_SIZE,
                tint = if (notable) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                container = if (notable) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    TitanBadge(
                        text = band,
                        tone = if (notable) BadgeTone.ACCENT else BadgeTone.NEUTRAL,
                    )
                }
                Text(
                    text = stringResource(R.string.quest_log_loot_meta, source, date),
                    style = TitanTheme.typography.numericSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Whether a band is one worth marking in the accent. An unplaceable drop (null) is not notable. */
private fun Rarity?.isNotable(): Boolean = this != null && this >= Rarity.RARE
