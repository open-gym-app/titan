package com.titan.core.domain.repository

import com.titan.core.domain.model.DataFootprint
import kotlinx.coroutines.flow.Flow

/** Everything the app has stored on this device, taken as a whole. */
interface LocalDataRepository {

    /** How much of the user's own work is stored, re-emitted as it changes. */
    fun observeFootprint(): Flow<DataFootprint>

    /** Erases every trace of the user from this device and leaves the app as a fresh install. */
    suspend fun deleteAll()

    /** Runs [deleteAll] again if the process died during the last one, and does nothing otherwise. */
    suspend fun finishInterruptedDelete()
}
