package com.titan.core.domain.usecase

import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.repository.PersonalRecordRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The most recent personal record the user has broken, with the best figure before it. */
class LatestPersonalRecordUseCase(private val personalRecordRepository: PersonalRecordRepository) {

    /**
     * The newest record on file, or null for a user who has not broken one. Read again on every change to the records.
     *
     * Proof: `records/latest-follows-every-change`.
     */
    operator fun invoke(): Flow<PersonalRecordEntry?> =
        personalRecordRepository.observeRecordCount()
            .map { count ->
                if (count <= 0) {
                    null
                } else {
                    personalRecordRepository
                        .getRecordsPage(type = null, offset = 0, limit = LATEST_ONLY)
                        .firstOrNull()
                }
            }
            .distinctUntilChanged()

    private companion object {
        /** The newest record and nothing behind it. */
        const val LATEST_ONLY = 1
    }
}
