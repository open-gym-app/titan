package com.titan.core.data.notification

import android.content.Context
import com.titan.core.data.R
import com.titan.core.domain.model.Collectible
import com.titan.core.domain.model.FinishOrigin
import com.titan.core.domain.model.Rarity
import com.titan.core.domain.model.SessionProgression
import com.titan.core.domain.model.StreakUpdate
import com.titan.core.domain.navigation.DeepLinks
import com.titan.core.domain.notification.AppNotification
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.Notifier
import com.titan.core.domain.notification.ProgressionAnnouncer
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Announces a streak save and a loot drop. Every figure comes from the [SessionProgression]. */
@Singleton
class AndroidProgressionAnnouncer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val notifier: Notifier,
) : ProgressionAnnouncer {

    override suspend fun announce(
        progression: SessionProgression,
        origin: FinishOrigin,
    ) {
        val saved = progression.streak?.takeIf(StreakUpdate::protectionConsumed)
        val dropped = progression.lootDropped
        if (saved == null && dropped == null) return

        val celebratedOnScreen = when (origin) {
            FinishOrigin.WORKOUT_SCREEN -> true
            FinishOrigin.NOTIFICATION_ACTION -> false
        }
        if (celebratedOnScreen) return

        notifier.post(
            AppNotification(
                kind = NotificationKind.PROGRESSION,
                title = titleFor(saved, dropped),
                body = joinSentences(saved?.let(::streakBody), dropped?.let(::lootBody)),
                deepLink = DeepLinks.QUEST_LOG,
            ),
        )
    }

    private fun titleFor(
        saved: StreakUpdate?,
        dropped: Collectible?,
    ): String =
        when {
            saved != null && dropped != null -> context.getString(R.string.progression_notification_both)
            saved != null -> context.getString(R.string.progression_notification_streak)
            else -> context.getString(R.string.progression_notification_loot)
        }

    /** "Saved your 12-week streak. */
    private fun streakBody(saved: StreakUpdate): String {
        val weeks = context.resources.getQuantityString(
            R.plurals.progression_notification_streak_saved,
            saved.weeks,
            saved.weeks,
        )
        val left = context.resources.getQuantityString(
            R.plurals.progression_notification_protections_left,
            saved.protectionsRemaining,
            saved.protectionsRemaining,
        )
        return joinSentences(weeks, left)
    }

    /** [first] and [second] as one body, or whichever there is. */
    private fun joinSentences(
        first: String?,
        second: String?,
    ): String =
        when {
            first != null && second != null ->
                context.getString(R.string.progression_notification_body_join, first, second)

            else -> first ?: second.orEmpty()
        }

    /** "You found a Pet egg · Rare." */
    private fun lootBody(dropped: Collectible): String =
        context.getString(
            R.string.progression_notification_loot_found,
            context.getString(dropped.nameRes()),
            context.getString(dropped.rarity.labelRes()),
        )
}

/** A collectible's name by its id; generic for one this build doesn't know. */
private fun Collectible.nameRes(): Int =
    when (id) {
        "chalk_block" -> R.string.progression_collectible_chalk_block
        "spare_collar" -> R.string.progression_collectible_spare_collar
        "worn_wristband" -> R.string.progression_collectible_worn_wristband
        "lifting_strap" -> R.string.progression_collectible_lifting_strap
        "steel_shaker" -> R.string.progression_collectible_steel_shaker
        "pet_egg" -> R.string.progression_collectible_pet_egg
        "golden_dumbbell" -> R.string.progression_collectible_golden_dumbbell
        "iron_crown" -> R.string.progression_collectible_iron_crown
        else -> R.string.progression_collectible_unknown
    }

private fun Rarity.labelRes(): Int =
    when (this) {
        Rarity.COMMON -> R.string.progression_rarity_common
        Rarity.UNCOMMON -> R.string.progression_rarity_uncommon
        Rarity.RARE -> R.string.progression_rarity_rare
        Rarity.EPIC -> R.string.progression_rarity_epic
        Rarity.LEGENDARY -> R.string.progression_rarity_legendary
    }
