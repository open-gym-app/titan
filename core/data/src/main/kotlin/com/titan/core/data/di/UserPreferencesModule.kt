package com.titan.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.titan.core.data.repository.UserPreferencesRepositoryImpl
import com.titan.core.domain.notification.NotificationPermission
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.usecase.RequestNotificationPermissionUseCase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

/** Marks the [DataStore] holding the user's settings. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class UserPreferencesStore

/** The directory DataStore uses under `filesDir`. */
const val DATASTORE_DIRECTORY = "datastore"

/** The settings store and its repository. */
@Module
@InstallIn(SingletonComponent::class)
abstract class UserPreferencesModule {

    @Binds
    @Singleton
    abstract fun bindUserPreferencesRepository(impl: UserPreferencesRepositoryImpl): UserPreferencesRepository

    companion object {

        /** Renaming it abandons every install's settings. */
        private const val STORE_NAME = "user-preferences"

        @Provides
        fun provideRequestNotificationPermissionUseCase(
            userPreferencesRepository: UserPreferencesRepository,
            permission: NotificationPermission,
        ): RequestNotificationPermissionUseCase =
            RequestNotificationPermissionUseCase(userPreferencesRepository, permission)

        /** The settings store. An unreadable file starts over with defaults. */
        @Provides
        @Singleton
        @UserPreferencesStore
        fun provideUserPreferencesDataStore(
            @ApplicationContext context: Context,
            @IoDispatcher ioDispatcher: CoroutineDispatcher,
        ): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = CoroutineScope(ioDispatcher + SupervisorJob()),
                produceFile = { context.preferencesDataStoreFile(STORE_NAME) },
            )
    }
}
