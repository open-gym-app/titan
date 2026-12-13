package com.titan.core.data.di

import com.titan.core.data.repository.TitanLifeRepositoryImpl
import com.titan.core.domain.repository.TitanLifeRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TitanLifeRepositoryModule {

    @Binds
    @Singleton
    abstract fun bindTitanLifeRepository(impl: TitanLifeRepositoryImpl): TitanLifeRepository
}
