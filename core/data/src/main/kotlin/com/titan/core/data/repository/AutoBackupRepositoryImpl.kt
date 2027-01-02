package com.titan.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import com.titan.core.data.di.AutoBackupStore
import com.titan.core.domain.backup.AutoBackupSchedule
import com.titan.core.domain.repository.AutoBackupRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

/**
 * The auto-backup schedule, in its own DataStore. Reads fall back to defaults and retry; writes throw; [read] throws
 * too.
 */
@Singleton
class AutoBackupRepositoryImpl @Inject constructor(
    @param:AutoBackupStore private val dataStore: DataStore<Preferences>,
) : AutoBackupRepository {

    override fun observe(): Flow<AutoBackupSchedule> =
        dataStore.data
            .retryWhen { cause, attempt ->
                if (cause !is IOException) return@retryWhen false
                if (attempt == 0L) emit(emptyPreferences())
                delay(RETRY_DELAY)
                true
            }
            .map(::toSchedule)
            .distinctUntilChanged()
            .conflate()

    /** One read with no fallback: throws [IOException] for an unreadable store. */
    override suspend fun read(): AutoBackupSchedule = toSchedule(dataStore.data.first())

    override suspend fun setEnabled(enabled: Boolean) {
        dataStore.edit { it[AutoBackupKeys.ENABLED] = enabled }
    }

    /** Stamps the success and removes the failure, in one edit. */
    override suspend fun recordSuccess(
        at: Long,
        isRestorable: Boolean,
    ) {
        dataStore.edit { preferences ->
            preferences[AutoBackupKeys.LAST_SUCCESS_AT] = at
            preferences[AutoBackupKeys.LAST_RESTORABLE] = isRestorable
            preferences.remove(AutoBackupKeys.LAST_FAILURE_AT)
        }
    }

    override suspend fun recordFailure(at: Long) {
        dataStore.edit { it[AutoBackupKeys.LAST_FAILURE_AT] = at }
    }

    override suspend fun forgetRuns() {
        dataStore.edit { preferences ->
            preferences.remove(AutoBackupKeys.LAST_SUCCESS_AT)
            preferences.remove(AutoBackupKeys.LAST_RESTORABLE)
            preferences.remove(AutoBackupKeys.LAST_FAILURE_AT)
        }
    }

    /** The schedule [preferences] describe. A non-positive timestamp reads as "never". */
    private fun toSchedule(preferences: Preferences): AutoBackupSchedule =
        AutoBackupSchedule(
            enabled = preferences[AutoBackupKeys.ENABLED] == true,
            lastSuccessAt = preferences[AutoBackupKeys.LAST_SUCCESS_AT]?.takeIf { it > 0 },
            lastFailureAt = preferences[AutoBackupKeys.LAST_FAILURE_AT]?.takeIf { it > 0 },
            isLastRestorable = preferences[AutoBackupKeys.LAST_RESTORABLE] != false,
        )

    private companion object {

        val RETRY_DELAY = 1.seconds
    }
}

/** The store's persisted keys. */
private object AutoBackupKeys {

    val ENABLED = booleanPreferencesKey("auto_backup_enabled")
    val LAST_SUCCESS_AT = longPreferencesKey("auto_backup_last_success_at")
    val LAST_FAILURE_AT = longPreferencesKey("auto_backup_last_failure_at")
    val LAST_RESTORABLE = booleanPreferencesKey("auto_backup_last_restorable")
}
