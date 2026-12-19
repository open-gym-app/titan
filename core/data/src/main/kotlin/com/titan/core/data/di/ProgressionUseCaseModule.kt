package com.titan.core.data.di

import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.ProgressionRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.usecase.ConsistencyUseCase
import com.titan.core.domain.usecase.ExerciseProgressionUseCase
import com.titan.core.domain.usecase.NextLoadUseCase
import com.titan.core.domain.usecase.SuggestWarmupUseCase
import com.titan.core.domain.usecase.VolumeTrendUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object ProgressionUseCaseModule {

    @Provides
    fun provideVolumeTrendUseCase(progressionRepository: ProgressionRepository): VolumeTrendUseCase =
        VolumeTrendUseCase(progressionRepository = progressionRepository)

    @Provides
    fun provideConsistencyUseCase(progressionRepository: ProgressionRepository): ConsistencyUseCase =
        ConsistencyUseCase(progressionRepository = progressionRepository)

    @Provides
    fun provideExerciseProgressionUseCase(
        progressionRepository: ProgressionRepository,
        personalRecordRepository: PersonalRecordRepository,
        userPreferencesRepository: UserPreferencesRepository,
    ): ExerciseProgressionUseCase =
        ExerciseProgressionUseCase(
            progressionRepository = progressionRepository,
            personalRecordRepository = personalRecordRepository,
            userPreferencesRepository = userPreferencesRepository,
        )

    @Provides
    fun provideNextLoadUseCase(
        progressionRepository: ProgressionRepository,
        exerciseRepository: ExerciseRepository,
        userPreferencesRepository: UserPreferencesRepository,
    ): NextLoadUseCase =
        NextLoadUseCase(
            progressionRepository = progressionRepository,
            exerciseRepository = exerciseRepository,
            userPreferencesRepository = userPreferencesRepository,
        )

    @Provides
    fun provideSuggestWarmupUseCase(
        exerciseRepository: ExerciseRepository,
        userPreferencesRepository: UserPreferencesRepository,
    ): SuggestWarmupUseCase =
        SuggestWarmupUseCase(
            exerciseRepository = exerciseRepository,
            userPreferencesRepository = userPreferencesRepository,
        )
}
