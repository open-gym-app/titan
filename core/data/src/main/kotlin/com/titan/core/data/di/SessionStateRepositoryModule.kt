package com.titan.core.data.di

import com.titan.core.data.repository.SessionStateRepositoryImpl
import com.titan.core.domain.repository.SessionStateRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SessionStateRepositoryModule {

    @Binds
    @Singleton
    abstract fun bindSessionStateRepository(impl: SessionStateRepositoryImpl): SessionStateRepository
}
