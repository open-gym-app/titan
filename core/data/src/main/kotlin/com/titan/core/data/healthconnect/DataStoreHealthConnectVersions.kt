package com.titan.core.data.healthconnect

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import com.titan.core.data.di.HealthConnectVersionStore
import com.titan.core.domain.healthconnect.HealthConnectVersions
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The last version written to Health Connect, in a Preferences DataStore of its own.
 *
 * One edit per version: DataStore runs a store's edits one after the other and has the file on
 * disk before [edit] returns, so two syncs asking at once get two different versions, and a
 * process killed straight after the write that used one cannot hand it out again.
 *
 * Under `no_backup/` (see `HealthConnectModule`), because the versions it beats are the ones in
 * this phone's Health Connect. A store that is lost or unreadable starts over at the clock, which
 * is no worse than versions read off the clock alone: only a write made after the clock was set
 * back can be ignored then.
 */
@Singleton
class DataStoreHealthConnectVersions @Inject constructor(
    @param:HealthConnectVersionStore private val dataStore: DataStore<Preferences>,
) : HealthConnectVersions {

    override suspend fun next(atLeast: Long): Long {
        val stored = dataStore.edit { preferences ->
            val last = preferences[LAST_VERSION]
            preferences[LAST_VERSION] = if (last == null) atLeast else maxOf(atLeast, last + 1)
        }
        return checkNotNull(stored[LAST_VERSION])
    }

    private companion object {
        /** As persisted as the file's path: renaming it starts the sequence over at the clock. */
        val LAST_VERSION = longPreferencesKey("health_connect_last_version")
    }
}
