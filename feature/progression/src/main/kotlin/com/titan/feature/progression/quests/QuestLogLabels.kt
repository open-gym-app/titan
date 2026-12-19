package com.titan.feature.progression.quests

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.gamification.LevelTitle
import com.titan.core.domain.model.Collectible
import com.titan.core.domain.model.DropSource
import com.titan.core.domain.model.Quest
import com.titan.core.domain.model.QuestMetric
import com.titan.core.domain.model.QuestPeriod
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.format.formatVolumeValue
import com.titan.feature.progression.R

/** The words behind the domain's ids. */
@Composable
internal fun Quest.label(): String =
    when (id) {
        "weekly_sessions" -> stringResource(R.string.quest_weekly_sessions)
        "weekly_sessions_plus" -> stringResource(R.string.quest_weekly_sessions_plus)
        "weekly_record" -> stringResource(R.string.quest_weekly_record)
        "weekly_volume" -> stringResource(R.string.quest_weekly_volume)
        "monthly_sessions" -> stringResource(R.string.quest_monthly_sessions)
        "monthly_records" -> stringResource(R.string.quest_monthly_records)
        "monthly_volume" -> stringResource(R.string.quest_monthly_volume)
        else -> stringResource(R.string.quest_unknown)
    }

/** The cadence's words — the heading over a group and the subject of its score. */
@Composable
internal fun QuestPeriod.heading(): String =
    when (this) {
        QuestPeriod.WEEKLY -> stringResource(R.string.quest_log_quests_weekly)
        QuestPeriod.MONTHLY -> stringResource(R.string.quest_log_quests_monthly)
    }

/** The rank's words. */
@Composable
internal fun LevelTitle.label(): String =
    when (id) {
        "newcomer" -> stringResource(R.string.level_title_newcomer)
        "regular" -> stringResource(R.string.level_title_regular)
        "iron_disciple" -> stringResource(R.string.level_title_iron_disciple)
        "steel_forged" -> stringResource(R.string.level_title_steel_forged)
        "relentless" -> stringResource(R.string.level_title_relentless)
        "unbreakable" -> stringResource(R.string.level_title_unbreakable)
        "legend" -> stringResource(R.string.level_title_legend)
        else -> stringResource(R.string.level_title_unknown)
    }

/** A collectible's name, or a generic one for a drop this build cannot place. */
@Composable
internal fun Collectible?.label(): String =
    when (this?.id) {
        "chalk_block" -> stringResource(R.string.collectible_chalk_block)
        "spare_collar" -> stringResource(R.string.collectible_spare_collar)
        "worn_wristband" -> stringResource(R.string.collectible_worn_wristband)
        "lifting_strap" -> stringResource(R.string.collectible_lifting_strap)
        "steel_shaker" -> stringResource(R.string.collectible_steel_shaker)
        "pet_egg" -> stringResource(R.string.collectible_pet_egg)
        "golden_dumbbell" -> stringResource(R.string.collectible_golden_dumbbell)
        "iron_crown" -> stringResource(R.string.collectible_iron_crown)
        else -> stringResource(R.string.collectible_unknown)
    }

/** What produced a drop, from the `source` key stored on the row. */
@Composable
internal fun dropSourceLabel(sourceKey: String): String =
    when (sourceKey) {
        DropSource.SESSION_FINISHED.key -> stringResource(R.string.drop_source_session_finished)
        else -> stringResource(R.string.drop_source_unknown)
    }

/** One of a quest's two figures, in the unit its metric is read in. */
@Composable
internal fun formatQuestFigure(
    metric: QuestMetric,
    value: Long,
): String =
    when (metric) {
        QuestMetric.SESSIONS_FINISHED, QuestMetric.RECORDS_BROKEN -> formatCount(value)
        QuestMetric.VOLUME_MILLIGRAMS -> formatVolumeValue(value)
    }
