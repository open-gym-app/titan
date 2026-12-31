package com.titan.core.data.di

import com.titan.core.data.repository.AutoBackupRepositoryImpl
import com.titan.core.data.repository.BackupRepositoryImpl
import com.titan.core.data.repository.BodyMeasurementRepositoryImpl
import com.titan.core.data.repository.CollectedItemRepositoryImpl
import com.titan.core.data.repository.DefaultTemplateCatalogueImpl
import com.titan.core.data.repository.ExerciseRepositoryImpl
import com.titan.core.data.repository.GamificationRepositoryImpl
import com.titan.core.data.repository.HealthConnectSessionRepositoryImpl
import com.titan.core.data.repository.HistoryImportRepositoryImpl
import com.titan.core.data.repository.InProgressSessionRepositoryImpl
import com.titan.core.data.repository.LoadoutRepositoryImpl
import com.titan.core.data.repository.LocalDataRepositoryImpl
import com.titan.core.data.repository.PantryRepositoryImpl
import com.titan.core.data.repository.PendingRewardsRepositoryImpl
import com.titan.core.data.repository.PersonalRecordRepositoryImpl
import com.titan.core.data.repository.PetRepositoryImpl
import com.titan.core.data.repository.ProgressPhotoRepositoryImpl
import com.titan.core.data.repository.ProgressionRepositoryImpl
import com.titan.core.data.repository.QuestRepositoryImpl
import com.titan.core.data.repository.RoomTransactionRunner
import com.titan.core.data.repository.SessionDeletionRepositoryImpl
import com.titan.core.data.repository.SessionRepositoryImpl
import com.titan.core.data.repository.SessionStateRepositoryImpl
import com.titan.core.data.repository.TemplateDraftRepositoryImpl
import com.titan.core.data.repository.TemplateRepositoryImpl
import com.titan.core.data.repository.TitanLifeRepositoryImpl
import com.titan.core.data.repository.UnlockRepositoryImpl
import com.titan.core.data.repository.UserPreferencesRepositoryImpl
import com.titan.core.domain.repository.AutoBackupRepository
import com.titan.core.domain.repository.BackupRepository
import com.titan.core.domain.repository.BodyMeasurementRepository
import com.titan.core.domain.repository.CollectedItemRepository
import com.titan.core.domain.repository.DefaultTemplateCatalogue
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.HealthConnectSessionRepository
import com.titan.core.domain.repository.HistoryImportRepository
import com.titan.core.domain.repository.InProgressSessionRepository
import com.titan.core.domain.repository.LoadoutRepository
import com.titan.core.domain.repository.LocalDataRepository
import com.titan.core.domain.repository.PantryRepository
import com.titan.core.domain.repository.PendingRewardsRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.ProgressPhotoRepository
import com.titan.core.domain.repository.ProgressionRepository
import com.titan.core.domain.repository.QuestRepository
import com.titan.core.domain.repository.SessionDeletionRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.repository.TemplateDraftRepository
import com.titan.core.domain.repository.TemplateRepository
import com.titan.core.domain.repository.TitanLifeRepository
import com.titan.core.domain.repository.TransactionRunner
import com.titan.core.domain.repository.UnlockRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Binds every repository to its implementation. */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAutoBackupRepository(impl: AutoBackupRepositoryImpl): AutoBackupRepository

    @Binds
    @Singleton
    abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository

    @Binds
    @Singleton
    abstract fun bindBodyMeasurementRepository(impl: BodyMeasurementRepositoryImpl): BodyMeasurementRepository

    @Binds
    @Singleton
    abstract fun bindCollectedItemRepository(impl: CollectedItemRepositoryImpl): CollectedItemRepository

    @Binds
    abstract fun bindDefaultTemplateCatalogue(impl: DefaultTemplateCatalogueImpl): DefaultTemplateCatalogue

    @Binds
    @Singleton
    abstract fun bindExerciseRepository(impl: ExerciseRepositoryImpl): ExerciseRepository

    @Binds
    @Singleton
    abstract fun bindGamificationRepository(impl: GamificationRepositoryImpl): GamificationRepository

    @Binds
    abstract fun bindTransactionRunner(impl: RoomTransactionRunner): TransactionRunner

    @Binds
    abstract fun bindHealthConnectSessionRepository(
        impl: HealthConnectSessionRepositoryImpl,
    ): HealthConnectSessionRepository

    @Binds
    @Singleton
    abstract fun bindHistoryImportRepository(impl: HistoryImportRepositoryImpl): HistoryImportRepository

    @Binds
    @Singleton
    abstract fun bindInProgressSessionRepository(impl: InProgressSessionRepositoryImpl): InProgressSessionRepository

    @Binds
    @Singleton
    abstract fun bindLoadoutRepository(impl: LoadoutRepositoryImpl): LoadoutRepository

    @Binds
    @Singleton
    abstract fun bindLocalDataRepository(impl: LocalDataRepositoryImpl): LocalDataRepository

    @Binds
    @Singleton
    abstract fun bindPantryRepository(impl: PantryRepositoryImpl): PantryRepository

    @Binds
    @Singleton
    abstract fun bindPendingRewardsRepository(impl: PendingRewardsRepositoryImpl): PendingRewardsRepository

    @Binds
    @Singleton
    abstract fun bindPersonalRecordRepository(impl: PersonalRecordRepositoryImpl): PersonalRecordRepository

    @Binds
    @Singleton
    abstract fun bindPetRepository(impl: PetRepositoryImpl): PetRepository

    @Binds
    @Singleton
    abstract fun bindProgressPhotoRepository(impl: ProgressPhotoRepositoryImpl): ProgressPhotoRepository

    @Binds
    @Singleton
    abstract fun bindProgressionRepository(impl: ProgressionRepositoryImpl): ProgressionRepository

    @Binds
    @Singleton
    abstract fun bindQuestRepository(impl: QuestRepositoryImpl): QuestRepository

    @Binds
    @Singleton
    abstract fun bindSessionDeletionRepository(impl: SessionDeletionRepositoryImpl): SessionDeletionRepository

    @Binds
    @Singleton
    abstract fun bindSessionRepository(impl: SessionRepositoryImpl): SessionRepository

    @Binds
    @Singleton
    abstract fun bindSessionStateRepository(impl: SessionStateRepositoryImpl): SessionStateRepository

    @Binds
    @Singleton
    abstract fun bindTemplateDraftRepository(impl: TemplateDraftRepositoryImpl): TemplateDraftRepository

    @Binds
    @Singleton
    abstract fun bindTemplateRepository(impl: TemplateRepositoryImpl): TemplateRepository

    @Binds
    @Singleton
    abstract fun bindTitanLifeRepository(impl: TitanLifeRepositoryImpl): TitanLifeRepository

    @Binds
    @Singleton
    abstract fun bindUnlockRepository(impl: UnlockRepositoryImpl): UnlockRepository

    @Binds
    @Singleton
    abstract fun bindUserPreferencesRepository(impl: UserPreferencesRepositoryImpl): UserPreferencesRepository
}
