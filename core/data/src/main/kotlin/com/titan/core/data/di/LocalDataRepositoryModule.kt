package com.titan.core.data.di

import com.titan.core.data.repository.LocalDataRepositoryImpl
import com.titan.core.domain.repository.LocalDataRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class LocalDataRepositoryModule {

    @Binds
    @Singleton
    abstract fun bindLocalDataRepository(impl: LocalDataRepositoryImpl): LocalDataRepository
}
