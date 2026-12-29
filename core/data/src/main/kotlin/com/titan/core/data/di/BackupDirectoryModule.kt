package com.titan.core.data.di

import com.titan.core.data.backup.AppBackupDirectory
import com.titan.core.domain.backup.BackupDirectory
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class BackupDirectoryModule {

    @Binds
    abstract fun bindBackupDirectory(impl: AppBackupDirectory): BackupDirectory
}
