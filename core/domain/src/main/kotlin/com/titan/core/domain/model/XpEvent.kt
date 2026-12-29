package com.titan.core.domain.model

/** Something the user did that experience points are awarded for. */
sealed interface XpEvent {

    /** One working set done. */
    data object SetLogged : XpEvent

    /** A session finished with real work in it. */
    data object SessionFinished : XpEvent

    /** A personal record beaten, one event per [PrType] the session actually beat. */
    data class PrBroken(val prType: PrType) : XpEvent

    /** An achievement unlocked. */
    data class AchievementUnlocked(val achievementId: String) : XpEvent

    /**
     * A quest completed, for the period it was completed in.
     *
     * @property questId the stable catalogue key.
     * @property xp what this quest pays, copied off [com.titan.core.domain.model.Quest.xpReward] at the moment of
     *   completion.
     */
    data class QuestCompleted(
        val questId: String,
        val xp: Int,
    ) : XpEvent
}
