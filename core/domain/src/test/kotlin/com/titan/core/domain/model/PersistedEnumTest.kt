package com.titan.core.domain.model

import com.titan.core.domain.healthconnect.HealthConnectBackfillPhase
import com.titan.core.domain.healthconnect.HealthConnectBackfillRange
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pins the constant names of the enums the schema stores. */
class PersistedEnumTest {

    @Test
    fun `exercise type names are the ones exercise_type holds`() {
        assertEquals(
            setOf("STRENGTH", "ENDURANCE", "ISOMETRIC"),
            ExerciseType.entries.map(ExerciseType::name).toSet(),
        )
    }

    @Test
    fun `set type names are the ones workout_set set_type holds`() {
        assertEquals(
            setOf("NORMAL", "WARMUP", "DROP_SET", "FAILURE", "INTERVAL"),
            SetType.entries.map(SetType::name).toSet(),
        )
    }

    @Test
    fun `discipline names are the ones exercise discipline holds`() {
        assertEquals(
            setOf(
                "STRENGTH",
                "POWERLIFTING",
                "OLYMPIC_WEIGHTLIFTING",
                "STRONGMAN",
                "PLYOMETRICS",
                "STRETCHING",
                "CARDIO",
            ),
            Discipline.entries.map(Discipline::name).toSet(),
        )
    }

    @Test
    fun `equipment type names are the ones exercise equipment_type holds`() {
        assertEquals(
            setOf(
                "BARBELL",
                "DUMBBELL",
                "MACHINE",
                "BODYWEIGHT",
                "CABLE",
                "KETTLEBELL",
                "BAND",
                "EZ_CURL_BAR",
                "MEDICINE_BALL",
                "EXERCISE_BALL",
                "FOAM_ROLL",
                "OTHER",
            ),
            EquipmentType.entries.map(EquipmentType::name).toSet(),
        )
    }

    @Test
    fun `difficulty level names are the ones exercise difficulty_level holds`() {
        assertEquals(
            setOf("BEGINNER", "INTERMEDIATE", "EXPERT"),
            DifficultyLevel.entries.map(DifficultyLevel::name).toSet(),
        )
    }

    @Test
    fun `mechanic type names are the ones exercise mechanic_type holds`() {
        assertEquals(setOf("COMPOUND", "ISOLATION"), MechanicType.entries.map(MechanicType::name).toSet())
    }

    @Test
    fun `template category names are the ones workout_template category holds`() {
        assertEquals(
            setOf("STRENGTH", "HYPERTROPHY", "ENDURANCE", "MOBILITY", "GENERAL"),
            TemplateCategory.entries.map(TemplateCategory::name).toSet(),
        )
    }

    @Test
    fun `pr type names are the ones personal_record pr_type holds`() {
        assertEquals(
            setOf(
                "MAX_WEIGHT",
                "MAX_REPS",
                "MAX_VOLUME",
                "ESTIMATED_1RM",
                "MAX_DISTANCE",
                "BEST_PACE",
                "MAX_DURATION",
                "MAX_WEIGHTED_HOLD",
            ),
            PrType.entries.map(PrType::name).toSet(),
        )
    }

    @Test
    fun `one rep max formula names are the ones the settings store holds`() {
        assertEquals(
            setOf("EPLEY", "BRZYCKI"),
            OneRepMaxFormula.entries.map(OneRepMaxFormula::name).toSet(),
        )
    }

    @Test
    fun `calorie source names are the ones workout_session calories_source holds`() {
        assertEquals(
            setOf("ESTIMATE", "USER", "IMPORT", "HEALTH_CONNECT"),
            CalorieSource.entries.map(CalorieSource::name).toSet(),
        )
    }

    @Test
    fun `workout activity names are the ones health_connect_activity and exercise workout_activity hold`() {
        assertEquals(
            setOf(
                "STRENGTH_TRAINING",
                "WEIGHTLIFTING",
                "CALISTHENICS",
                "STRETCHING",
                "YOGA",
                "PILATES",
                "HIGH_INTENSITY_INTERVAL_TRAINING",
                "RUNNING",
                "WALKING",
                "HIKING",
                "BIKING",
                "SWIMMING",
                "ROWING",
                "ELLIPTICAL",
                "STAIR_CLIMBING",
                "SKATING",
                "OTHER",
            ),
            WorkoutActivity.entries.map(WorkoutActivity::name).toSet(),
        )
    }

    @Test
    fun `body metric names are the ones health_connect_body_import metric holds`() {
        assertEquals(
            setOf("WEIGHT", "BODY_FAT"),
            HealthConnectBodyMetric.entries.map(HealthConnectBodyMetric::name).toSet(),
        )
    }

    @Test
    fun `backfill phase names are the ones the Health Connect backfill journal holds`() {
        assertEquals(
            setOf("WORKOUTS", "MEASUREMENTS", "DONE"),
            HealthConnectBackfillPhase.entries.map(HealthConnectBackfillPhase::name).toSet(),
        )
    }

    @Test
    fun `backfill range names are the ones the Health Connect screen's saved state holds`() {
        assertEquals(
            setOf("LAST_30_DAYS", "LAST_YEAR", "EVERYTHING"),
            HealthConnectBackfillRange.entries.map(HealthConnectBackfillRange::name).toSet(),
        )
    }
}
