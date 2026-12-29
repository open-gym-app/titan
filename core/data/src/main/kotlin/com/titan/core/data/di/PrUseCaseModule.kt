package com.titan.core.data.di

import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.usecase.LatestPersonalRecordUseCase
import com.titan.core.domain.usecase.PrDetectionUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object PrUseCaseModule {

    @Provides
    fun provideLatestPersonalRecordUseCase(
        personalRecordRepository: PersonalRecordRepository,
    ): LatestPersonalRecordUseCase = LatestPersonalRecordUseCase(personalRecordRepository = personalRecordRepository)

    @Provides
    fun providePrDetectionUseCase(
        sessionRepository: SessionRepository,
        exerciseRepository: ExerciseRepository,
        personalRecordRepository: PersonalRecordRepository,
        userPreferencesRepository: UserPreferencesRepository,
    ): PrDetectionUseCase =
        PrDetectionUseCase(
            sessionRepository = sessionRepository,
            exerciseRepository = exerciseRepository,
            personalRecordRepository = personalRecordRepository,
            userPreferencesRepository = userPreferencesRepository,
        )
}
