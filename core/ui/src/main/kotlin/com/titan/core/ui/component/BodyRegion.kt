package com.titan.core.ui.component

import com.titan.core.domain.model.MuscleGroup
import java.util.Locale

/** Which way round the figure is drawn. */
enum class BodyView {
    FRONT,
    BACK,
}

/**
 * A part of the drawn figure that can be highlighted.
 *
 * @property views the views this region is visible in.
 */
enum class BodyRegion(vararg views: BodyView) {
    NECK(BodyView.FRONT, BodyView.BACK),
    TRAPS(BodyView.BACK),
    SHOULDERS(BodyView.FRONT, BodyView.BACK),
    CHEST(BodyView.FRONT),
    LATS(BodyView.BACK),
    MIDDLE_BACK(BodyView.BACK),
    LOWER_BACK(BodyView.BACK),
    ABDOMINALS(BodyView.FRONT),
    BICEPS(BodyView.FRONT),
    TRICEPS(BodyView.BACK),
    FOREARMS(BodyView.FRONT, BodyView.BACK),
    GLUTES(BodyView.BACK),
    ABDUCTORS(BodyView.FRONT, BodyView.BACK),
    ADDUCTORS(BodyView.FRONT, BodyView.BACK),
    QUADRICEPS(BodyView.FRONT),
    HAMSTRINGS(BodyView.BACK),
    CALVES(BodyView.FRONT, BodyView.BACK),
    ;

    val views: Set<BodyView> = views.toSet()

    /** Whether this region has a shape in [view]. */
    fun isVisibleIn(view: BodyView): Boolean = view in this.views
}

/**
 * The shape this muscle group is drawn as, or null if the illustration has none for it. Null is a normal answer, not a
 * failure.
 */
fun MuscleGroup.bodyRegion(): BodyRegion? = SEEDED_REGIONS[name.uppercase(Locale.ROOT)]

private val SEEDED_REGIONS: Map<String, BodyRegion> = mapOf(
    "ABDOMINALS" to BodyRegion.ABDOMINALS,
    "ABDUCTORS" to BodyRegion.ABDUCTORS,
    "ADDUCTORS" to BodyRegion.ADDUCTORS,
    "BICEPS" to BodyRegion.BICEPS,
    "CALVES" to BodyRegion.CALVES,
    "CHEST" to BodyRegion.CHEST,
    "FOREARMS" to BodyRegion.FOREARMS,
    "GLUTES" to BodyRegion.GLUTES,
    "HAMSTRINGS" to BodyRegion.HAMSTRINGS,
    "LATS" to BodyRegion.LATS,
    "LOWER_BACK" to BodyRegion.LOWER_BACK,
    "MIDDLE_BACK" to BodyRegion.MIDDLE_BACK,
    "NECK" to BodyRegion.NECK,
    "QUADRICEPS" to BodyRegion.QUADRICEPS,
    "SHOULDERS" to BodyRegion.SHOULDERS,
    "TRAPS" to BodyRegion.TRAPS,
    "TRICEPS" to BodyRegion.TRICEPS,
)
