package com.titan.core.data.di

import com.titan.core.data.importer.WorkManagerHistoryImportRunner
import com.titan.core.domain.importer.HistoryImportRunner
import com.titan.core.domain.importer.HistoryParsers
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class HistoryImportRunnerModule {

    @Binds
    @Singleton
    abstract fun bindHistoryImportRunner(impl: WorkManagerHistoryImportRunner): HistoryImportRunner

    companion object {

        @Provides
        fun provideHistoryParsers(): HistoryParsers = HistoryParsers.SUPPORTED
    }
}
