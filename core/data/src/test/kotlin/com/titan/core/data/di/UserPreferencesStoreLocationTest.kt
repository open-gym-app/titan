package com.titan.core.data.di

import android.content.Context
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** [DATASTORE_DIRECTORY] against the directory DataStore actually uses. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class UserPreferencesStoreLocationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `DataStore keeps its files in the directory the backup rules exclude`() {
        val store = context.preferencesDataStoreFile("any-store")

        assertEquals(File(context.filesDir, DATASTORE_DIRECTORY), store.parentFile)
    }
}
