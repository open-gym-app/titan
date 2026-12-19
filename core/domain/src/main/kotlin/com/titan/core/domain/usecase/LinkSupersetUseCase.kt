package com.titan.core.domain.usecase

import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.superset.Supersets
import com.titan.core.domain.time.Clock

/** Makes one exercise of a running workout part of a superset with the one after it. */
class LinkSupersetUseCase(
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /**
     * @param sessionExerciseId the `session_exercise` row to link forward, i.e. with whatever is performed next.
     * @return the grouping that was written, one entry per exercise in position order.
     */
    suspend operator fun invoke(sessionExerciseId: Long): Result<List<Int?>> =
        lock.withTransition {
            val target =
                supersetTarget(sessionRepository, sessionStateRepository, sessionExerciseId)
                    .getOrElse { return@withTransition Result.failure(it) }

            val joined = Supersets.join(target.grouping, target.index)
                .getOrElse { return@withTransition Result.failure(it) }

            runCatching {
                sessionRepository.writeGrouping(target, joined, clock.nowMillis())
                joined
            }
        }
}
