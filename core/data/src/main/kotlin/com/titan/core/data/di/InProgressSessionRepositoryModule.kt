package com.titan.core.data.di

import com.titan.core.data.repository.InProgressSessionRepositoryImpl
import com.titan.core.domain.repository.InProgressSessionRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class InProgressSessionRepositoryModule {

    @Binds
    @Singleton
    abstract fun bindInProgressSessionRepository(impl: InProgressSessionRepositoryImpl): InProgressSessionRepository
}
