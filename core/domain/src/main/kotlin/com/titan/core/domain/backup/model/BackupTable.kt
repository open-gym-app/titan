package com.titan.core.domain.backup.model

/** Every table an export carries, in the order a restore has to write them. */
enum class BackupTable(val tableName: String) {

    /** Reference data. */
    MUSCLE_GROUP("muscle_group"),

    /** Reference data, and the user's own tags with it. */
    TAG("tag"),

    /** The catalogue: seeded exercises and the ones the user typed in. */
    EXERCISE("exercise"),

    /** Needs `exercise` and `muscle_group`. */
    EXERCISE_MUSCLE_GROUP("exercise_muscle_group"),

    /** Needs `exercise` and `tag`. */
    EXERCISE_TAG("exercise_tag"),

    WORKOUT_TEMPLATE("workout_template"),

    /** Needs `workout_template` and `exercise`. */
    TEMPLATE_EXERCISE("template_exercise"),

    /** Needs `template_exercise`. */
    TEMPLATE_SET("template_set"),

    /** Needs `workout_template`, which it references with `ON DELETE SET NULL`. */
    WORKOUT_SESSION("workout_session"),

    /** Needs `workout_session`, `exercise` and `template_exercise`. */
    SESSION_EXERCISE("session_exercise"),

    /** Needs `session_exercise`. */
    WORKOUT_SET("workout_set"),

    /** Needs `exercise` and `workout_set`. */
    PERSONAL_RECORD("personal_record"),

    /** Points at nothing. */
    BODY_MEASUREMENT("body_measurement"),

    /** Points at nothing. */
    DELETED_HEALTH_CONNECT_SESSION("deleted_health_connect_session"),

    /** Needs `workout_session`. */
    SESSION_XP_CLAIM("session_xp_claim"),

    /** Needs `workout_session`. */
    SESSION_LOOT_CLAIM("session_loot_claim"),

    /** Needs `workout_session`. */
    SESSION_PET_CLAIM("session_pet_claim"),

    /** Points at nothing. */
    USER_PROGRESS("user_progress"),

    /** Points at nothing. */
    ACHIEVEMENT("achievement"),

    /** Points at nothing. */
    QUEST_COMPLETION("quest_completion"),

    /** Points at nothing, and is pointed at: `pet` names the egg it hatched from. */
    COLLECTED_ITEM("collected_item"),

    /** Needs `collected_item`: a pet names the drop row of the egg it hatched from. */
    PET("pet"),

    /** Needs `pet`. */
    PET_STATE("pet_state"),

    /** Needs `pet`. */
    PET_LOADOUT("pet_loadout"),

    /** Needs `pet`. */
    PET_BACKDROP("pet_backdrop"),

    /** Needs `collected_item` and `pet`. */
    PET_FEED("pet_feed"),

    /** Points at nothing. */
    FOOD_SEEN("food_seen"),

    /** Points at nothing. */
    PET_UNLOCK("pet_unlock"),

    /** Points at nothing. */
    UNLOCK_DROP("unlock_drop"),
    ;

    companion object {

        /** The order a wipe deletes in: [entries] reversed. */
        val DELETE_ORDER: List<BackupTable> get() = entries.reversed()
    }
}
