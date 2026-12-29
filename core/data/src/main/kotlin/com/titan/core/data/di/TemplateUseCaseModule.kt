package com.titan.core.data.di

import com.titan.core.domain.repository.DefaultTemplateCatalogue
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.TemplateRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.usecase.ApplyTemplateUseCase
import com.titan.core.domain.usecase.CreateTemplateUseCase
import com.titan.core.domain.usecase.DeleteTemplateUseCase
import com.titan.core.domain.usecase.GetTemplateSummariesUseCase
import com.titan.core.domain.usecase.RestoreDefaultTemplatesUseCase
import com.titan.core.domain.usecase.UpdateTemplateUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object TemplateUseCaseModule {

    @Provides
    fun provideApplyTemplateUseCase(templateRepository: TemplateRepository): ApplyTemplateUseCase =
        ApplyTemplateUseCase(templateRepository)

    @Provides
    fun provideCreateTemplateUseCase(templateRepository: TemplateRepository): CreateTemplateUseCase =
        CreateTemplateUseCase(templateRepository)

    @Provides
    fun provideUpdateTemplateUseCase(templateRepository: TemplateRepository): UpdateTemplateUseCase =
        UpdateTemplateUseCase(templateRepository)

    @Provides
    fun provideDeleteTemplateUseCase(templateRepository: TemplateRepository): DeleteTemplateUseCase =
        DeleteTemplateUseCase(templateRepository)

    @Provides
    fun provideGetTemplateSummariesUseCase(
        templateRepository: TemplateRepository,
        userPreferencesRepository: UserPreferencesRepository,
        exerciseRepository: ExerciseRepository,
    ): GetTemplateSummariesUseCase =
        GetTemplateSummariesUseCase(
            templateRepository = templateRepository,
            userPreferencesRepository = userPreferencesRepository,
            exerciseRepository = exerciseRepository,
        )

    @Provides
    fun provideRestoreDefaultTemplatesUseCase(
        catalogue: DefaultTemplateCatalogue,
        templateRepository: TemplateRepository,
        createTemplate: CreateTemplateUseCase,
    ): RestoreDefaultTemplatesUseCase =
        RestoreDefaultTemplatesUseCase(
            catalogue = catalogue,
            templateRepository = templateRepository,
            createTemplate = createTemplate,
        )
}
