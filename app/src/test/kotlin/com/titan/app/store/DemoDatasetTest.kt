package com.titan.app.store

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.backup.model.ImportProgress
import com.titan.core.domain.gamification.DropTableEvaluator
import com.titan.core.domain.gamification.FoodDrop
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.random.RandomSource
import com.titan.core.domain.repository.BackupRepository
import com.titan.core.domain.repository.BodyMeasurementRepository
import com.titan.core.domain.repository.CollectedItemRepository
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.TemplateRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.AchievementTriggerUseCase
import com.titan.core.domain.usecase.AwardXpUseCase
import com.titan.core.domain.usecase.EstimateSessionCaloriesUseCase
import com.titan.core.domain.usecase.ExportUseCase
import com.titan.core.domain.usecase.GrowPetUseCase
import com.titan.core.domain.usecase.ImportUseCase
import com.titan.core.domain.usecase.LootRollUseCase
import com.titan.core.domain.usecase.NextLoadUseCase
import com.titan.core.domain.usecase.PrDetectionUseCase
import com.titan.core.domain.usecase.QuestCompletionUseCase
import com.titan.core.domain.usecase.RollDropsUseCase
import com.titan.core.domain.usecase.SessionCompletionPipeline
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject
import kotlin.random.Random
import com.titan.core.data.R as DataR

/**
 * The demo dataset the store screenshots are taken from: one export per listing language under `tools/demo/`, generated
 * by [DemoHistory] over the real graph.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class DemoDatasetTest {

    @get:Rule
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var exercises: ExerciseRepository

    @Inject lateinit var templates: TemplateRepository

    @Inject lateinit var sessions: SessionRepository

    @Inject lateinit var bodyMeasurements: BodyMeasurementRepository

    @Inject lateinit var preferences: UserPreferencesRepository

    @Inject lateinit var backup: BackupRepository

    @Inject lateinit var personalRecords: PersonalRecordRepository

    @Inject lateinit var gamification: GamificationRepository

    @Inject lateinit var collectedItems: CollectedItemRepository

    @Inject lateinit var pets: PetRepository

    @Inject lateinit var detectPersonalRecords: PrDetectionUseCase

    @Inject lateinit var awardXp: AwardXpUseCase

    @Inject lateinit var triggerAchievements: AchievementTriggerUseCase

    @Inject lateinit var completeQuests: QuestCompletionUseCase

    @Inject lateinit var growPet: GrowPetUseCase

    @Inject lateinit var rollDrops: RollDropsUseCase

    @Inject lateinit var nextLoad: NextLoadUseCase

    @Inject lateinit var restore: ImportUseCase

    @Before
    fun setUp() {
        hilt.inject()
    }

    @Test
    @Config(qualifiers = "en-rUS")
    fun `the English demo export is what the generator writes`() = generate(StoreLocale.EN_US)

    @Test
    @Config(qualifiers = "fr-rFR")
    fun `the French demo export is what the generator writes`() = generate(StoreLocale.FR_FR)

    @Test
    @Config(qualifiers = "es-rES")
    fun `the Spanish demo export is what the generator writes`() = generate(StoreLocale.ES_ES)

    @Test
    @Config(qualifiers = "pt-rBR")
    fun `the Portuguese demo export is what the generator writes`() = generate(StoreLocale.PT_BR)

    private fun generate(locale: StoreLocale) =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val random = Random(StoreAssets.DEMO_SEED)

            preferences.setOnboardingCompleted(true)
            preferences.setTrainingGoal(TrainingGoal.HYPERTROPHY)
            preferences.setFitnessLevel(FitnessLevel.INTERMEDIATE)
            preferences.setWeeklyWorkoutGoal(DemoHistory.WEEKLY_GOAL)

            DemoHistory(
                exercises = exercises,
                templates = templates,
                sessions = sessions,
                bodyMeasurements = bodyMeasurements,
                nextLoad = nextLoad,
                pipeline = pipeline(random),
                estimateCalories = EstimateSessionCaloriesUseCase(
                    sessionRepository = sessions,
                    exerciseRepository = exercises,
                    userPreferencesRepository = preferences,
                    bodyMeasurementRepository = bodyMeasurements,
                ),
                random = random,
            ).write(
                templateNames = listOf(
                    context.getString(DataR.string.default_template_push),
                    context.getString(DataR.string.default_template_pull),
                    context.getString(DataR.string.default_template_legs),
                ),
                repRange = preferences.observe().first().repRange,
                lastTrainingDay = StoreAssets.LAST_TRAINING_DAY,
            )

            val generated = export()
            val file = StoreAssets.demoFile(locale)
            if (StoreAssets.isRecording) {
                file.parentFile?.mkdirs()
                file.writeText(generated)
                return@runBlocking
            }

            assertTrue("${file.path} is missing — run `make demo-data`", file.isFile)
            assertTrue(
                "${file.name} is not what the generator writes any more — run `make demo-data`, " +
                    "then `make store-screenshots`",
                generated == file.readText(),
            )

            val restored = restore(ImportSource { file.inputStream() }).last()
            assertTrue("${file.name} does not restore: $restored", restored is ImportProgress.Complete)
            assertEquals(DemoHistory.SESSION_COUNT, sessions.countFinishedBy(Long.MAX_VALUE))
        }

    /** The production cascade, with loot and food rolled from [random]. */
    private fun pipeline(random: Random) =
        SessionCompletionPipeline(
            detectPersonalRecords = detectPersonalRecords,
            awardXp = awardXp,
            triggerAchievements = triggerAchievements,
            completeQuests = completeQuests,
            rollLoot = LootRollUseCase(
                dropTable = DropTableEvaluator(random = RandomSource { bound -> random.nextInt(bound) }),
                collectedItemRepository = collectedItems,
                gamificationRepository = gamification,
                petRepository = pets,
                sessionRepository = sessions,
                foodDrop = FoodDrop(RandomSource { bound -> random.nextInt(bound) }),
            ),
            growPet = growPet,
            rollDrops = rollDrops,
            sessionRepository = sessions,
            personalRecordRepository = personalRecords,
            gamificationRepository = gamification,
            userPreferencesRepository = preferences,
        )

    private suspend fun export(): String {
        val text = StringBuilder()
        ExportUseCase(
            backupRepository = backup,
            userPreferencesRepository = preferences,
            clock = Clock { StoreAssets.DEMO_NOW },
        )(sink = { chunk -> text.append(chunk) }, appVersion = StoreAssets.DEMO_APP_VERSION).last()
        return text.toString()
    }
}
