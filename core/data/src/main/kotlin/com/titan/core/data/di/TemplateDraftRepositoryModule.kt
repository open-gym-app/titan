package com.titan.core.data.di

import com.titan.core.data.repository.TemplateDraftRepositoryImpl
import com.titan.core.domain.repository.TemplateDraftRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TemplateDraftRepositoryModule {

    @Binds
    @Singleton
    abstract fun bindTemplateDraftRepository(impl: TemplateDraftRepositoryImpl): TemplateDraftRepository
}
