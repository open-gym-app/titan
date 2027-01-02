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
 * The last version written to Health Connect. DataStore serialises edits and has each on disk before returning. A lost
 * store starts over at the clock.
 */
@Singleton
class DataStoreHealthConnectVersions @Inject constructor(
    @param:HealthConnectVersionStore private val dataStore: DataStore<Preferences>,
) : HealthConnectVersions {

    /** Proof: `healthconnect/versions-increase`. */
    override suspend fun next(atLeast: Long): Long {
        val stored = dataStore.edit { preferences ->
            val last = preferences[LAST_VERSION]
            preferences[LAST_VERSION] = if (last == null) atLeast else maxOf(atLeast, last + 1)
        }
        return checkNotNull(stored[LAST_VERSION])
    }

    private companion object {
        /** Persisted. */
        val LAST_VERSION = longPreferencesKey("health_connect_last_version")
    }
}
