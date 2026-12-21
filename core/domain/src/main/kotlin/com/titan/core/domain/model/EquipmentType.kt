package com.titan.core.domain.model

/** Equipment an exercise is performed with. */
enum class EquipmentType {
    BARBELL,
    DUMBBELL,
    MACHINE,
    BODYWEIGHT,
    CABLE,
    KETTLEBELL,
    BAND,
    EZ_CURL_BAR,
    MEDICINE_BALL,
    EXERCISE_BALL,
    FOAM_ROLL,
    OTHER,
    ;

    /** Whether this is a bar the user loads plates onto by hand. */
    val isPlateLoaded: Boolean get() = this == BARBELL || this == EZ_CURL_BAR
}
