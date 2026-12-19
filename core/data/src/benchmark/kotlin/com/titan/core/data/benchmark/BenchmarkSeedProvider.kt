package com.titan.core.data.benchmark

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import com.titan.core.data.db.HistoryScales
import com.titan.core.data.db.TitanDatabase
import com.titan.core.domain.repository.UserPreferencesRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking

/** How `:benchmark` asks the app to put a 1,000-session history behind itself. */
class BenchmarkSeedProvider : ContentProvider() {

    /** The app's own graph. */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface SeedEntryPoint {
        fun database(): TitanDatabase

        fun userPreferences(): UserPreferencesRepository
    }

    override fun onCreate(): Boolean = true

    override fun call(
        method: String,
        arg: String?,
        extras: Bundle?,
    ): Bundle? {
        val context = requireNotNull(context) { "BenchmarkSeedProvider was called before it was attached" }
        context.enforceCallingPermission(
            context.packageName + PERMISSION_SUFFIX,
            "Only :benchmark, signed with this build's key, may seed the database",
        )
        if (method != METHOD_SEED) return null

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            SeedEntryPoint::class.java,
        )
        val seeder = BenchmarkHistorySeeder(entryPoint.database(), entryPoint.userPreferences())

        val setCount = runBlocking { seeder.seed(HistoryScales.TARGET) }

        return Bundle().apply { putInt(RESULT_SET_COUNT, setCount) }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    companion object {
        /** The authority suffix, appended to the app's `applicationId` — see this build type's `AndroidManifest.xml`. */
        const val AUTHORITY_SUFFIX = ".benchmark.seed"

        /**
         * The suffix of the `signature` permission a caller must hold, appended to the app's `applicationId` like
         * [AUTHORITY_SUFFIX].
         */
        const val PERMISSION_SUFFIX = ".permission.BENCHMARK_SEED"

        /** Seeds [HistoryScales.TARGET] and answers with [RESULT_SET_COUNT]. */
        const val METHOD_SEED = "seed"

        /** `workout_set` rows in the database when the call returned. */
        const val RESULT_SET_COUNT = "setCount"
    }
}
