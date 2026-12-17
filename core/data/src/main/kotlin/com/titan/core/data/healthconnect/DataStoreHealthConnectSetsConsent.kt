package com.titan.core.data.healthconnect

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.titan.core.data.di.UserPreferencesStore
import com.titan.core.domain.healthconnect.HealthConnectSetsConsent
import kotlinx.coroutines.flow.first
import java.io.IOException
import javax.inject.Inject

/**
 * [HealthConnectSetsConsent] as one key of the settings store, so that "delete all data", which
 * empties the store, withdraws it with everything else.
 *
 * A store that cannot be read counts as no consent: the sets stay on the phone.
 */
class DataStoreHealthConnectSetsConsent @Inject constructor(
    @param:UserPreferencesStore private val dataStore: DataStore<Preferences>,
) : HealthConnectSetsConsent {

    override suspend fun isGiven(): Boolean =
        try {
            dataStore.data.first()[KEY] == true
        } catch (_: IOException) {
            false
        }

    override suspend fun set(given: Boolean) {
        dataStore.edit { it[KEY] = given }
    }

    private companion object {
        val KEY = booleanPreferencesKey("health_connect_sets_consent")
    }
}
