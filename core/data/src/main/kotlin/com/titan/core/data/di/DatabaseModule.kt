package com.titan.core.data.di

import android.content.Context
import androidx.room.Room
import com.titan.core.data.db.TitanDatabase
import com.titan.core.data.db.dao.AchievementDao
import com.titan.core.data.db.dao.BodyMeasurementDao
import com.titan.core.data.db.dao.CollectedItemDao
import com.titan.core.data.db.dao.DeletedHealthConnectSessionDao
import com.titan.core.data.db.dao.ExerciseDao
import com.titan.core.data.db.dao.LoadoutDao
import com.titan.core.data.db.dao.MuscleGroupDao
import com.titan.core.data.db.dao.PantryDao
import com.titan.core.data.db.dao.PersonalRecordDao
import com.titan.core.data.db.dao.PetDao
import com.titan.core.data.db.dao.PetStateDao
import com.titan.core.data.db.dao.PetUnlockDao
import com.titan.core.data.db.dao.ProgressPhotoDao
import com.titan.core.data.db.dao.QuestCompletionDao
import com.titan.core.data.db.dao.SessionExerciseDao
import com.titan.core.data.db.dao.SessionLootClaimDao
import com.titan.core.data.db.dao.SessionPetClaimDao
import com.titan.core.data.db.dao.SessionXpClaimDao
import com.titan.core.data.db.dao.TagDao
import com.titan.core.data.db.dao.UserProgressDao
import com.titan.core.data.db.dao.WorkoutSessionDao
import com.titan.core.data.db.dao.WorkoutSetDao
import com.titan.core.data.db.dao.WorkoutTemplateDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Shared with `LocalDataRepositoryImpl`, which stats the file by name, and `:app`'s `BackupRulesTest`. */
const val DATABASE_NAME = "titan.db"

/** The Room database and its DAOs. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Suppress("SpreadOperator")
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): TitanDatabase =
        Room.databaseBuilder(context, TitanDatabase::class.java, DATABASE_NAME)
            .addCallback(TitanDatabase.foreignKeysCallback)
            .addCallback(TitanDatabase.singleRowProgressCallback)
            .addCallback(TitanDatabase.trainingRollupCallback)
            .addCallback(TitanDatabase.seedCallback(context))
            .addMigrations(*TitanDatabase.MIGRATIONS)
            .build()

    @Provides
    @Singleton
    fun provideExerciseDao(db: TitanDatabase): ExerciseDao = db.exerciseDao()

    @Provides
    @Singleton
    fun provideMuscleGroupDao(db: TitanDatabase): MuscleGroupDao = db.muscleGroupDao()

    @Provides
    @Singleton
    fun provideTagDao(db: TitanDatabase): TagDao = db.tagDao()

    @Provides
    @Singleton
    fun provideWorkoutTemplateDao(db: TitanDatabase): WorkoutTemplateDao = db.workoutTemplateDao()

    @Provides
    @Singleton
    fun provideWorkoutSessionDao(db: TitanDatabase): WorkoutSessionDao = db.workoutSessionDao()

    @Provides
    @Singleton
    fun provideDeletedHealthConnectSessionDao(db: TitanDatabase): DeletedHealthConnectSessionDao =
        db.deletedHealthConnectSessionDao()

    @Provides
    @Singleton
    fun provideSessionExerciseDao(db: TitanDatabase): SessionExerciseDao = db.sessionExerciseDao()

    @Provides
    @Singleton
    fun provideWorkoutSetDao(db: TitanDatabase): WorkoutSetDao = db.workoutSetDao()

    @Provides
    @Singleton
    fun providePersonalRecordDao(db: TitanDatabase): PersonalRecordDao = db.personalRecordDao()

    @Provides
    @Singleton
    fun provideBodyMeasurementDao(db: TitanDatabase): BodyMeasurementDao = db.bodyMeasurementDao()

    @Provides
    @Singleton
    fun provideUserProgressDao(db: TitanDatabase): UserProgressDao = db.userProgressDao()

    @Provides
    @Singleton
    fun provideAchievementDao(db: TitanDatabase): AchievementDao = db.achievementDao()

    @Provides
    @Singleton
    fun provideSessionXpClaimDao(db: TitanDatabase): SessionXpClaimDao = db.sessionXpClaimDao()

    @Provides
    @Singleton
    fun provideSessionLootClaimDao(db: TitanDatabase): SessionLootClaimDao = db.sessionLootClaimDao()

    @Provides
    @Singleton
    fun provideQuestCompletionDao(db: TitanDatabase): QuestCompletionDao = db.questCompletionDao()

    @Provides
    @Singleton
    fun provideCollectedItemDao(db: TitanDatabase): CollectedItemDao = db.collectedItemDao()

    @Provides
    @Singleton
    fun provideProgressPhotoDao(db: TitanDatabase): ProgressPhotoDao = db.progressPhotoDao()

    @Provides
    @Singleton
    fun providePetDao(db: TitanDatabase): PetDao = db.petDao()

    @Provides
    @Singleton
    fun providePetStateDao(db: TitanDatabase): PetStateDao = db.petStateDao()

    @Provides
    @Singleton
    fun providePantryDao(db: TitanDatabase): PantryDao = db.pantryDao()

    @Provides
    @Singleton
    fun providePetUnlockDao(db: TitanDatabase): PetUnlockDao = db.petUnlockDao()

    @Provides
    @Singleton
    fun provideSessionPetClaimDao(db: TitanDatabase): SessionPetClaimDao = db.sessionPetClaimDao()

    @Provides
    @Singleton
    fun provideLoadoutDao(db: TitanDatabase): LoadoutDao = db.loadoutDao()
}
