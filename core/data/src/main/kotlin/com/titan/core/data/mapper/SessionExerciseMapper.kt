package com.titan.core.data.mapper

import com.titan.core.data.db.entity.SessionExerciseEntity
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionExerciseDraft
import javax.inject.Inject

class SessionExerciseMapper @Inject constructor() {

    fun toDomain(entity: SessionExerciseEntity): SessionExercise =
        SessionExercise(
            id = entity.id,
            sessionId = entity.sessionId,
            exerciseId = entity.exerciseId,
            position = entity.position,
            supersetGroup = entity.supersetGroup,
            templateExerciseId = entity.templateExerciseId,
            notes = entity.notes,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt,
        )

    fun toEntity(sessionExercise: SessionExercise): SessionExerciseEntity =
        SessionExerciseEntity(
            id = sessionExercise.id,
            sessionId = sessionExercise.sessionId,
            exerciseId = sessionExercise.exerciseId,
            position = sessionExercise.position,
            supersetGroup = sessionExercise.supersetGroup,
            templateExerciseId = sessionExercise.templateExerciseId,
            notes = sessionExercise.notes,
            createdAt = sessionExercise.createdAt,
            updatedAt = sessionExercise.updatedAt,
        )

    /**
     * [drafts] as rows of [sessionId], in order, stamped with [createdAt]. Positions are provisional:
     * `SessionExerciseDao.appendAll` replaces them.
     */
    fun toEntities(
        sessionId: Long,
        drafts: List<SessionExerciseDraft>,
        createdAt: Long,
    ): List<SessionExerciseEntity> =
        drafts.mapIndexed { position, draft ->
            SessionExerciseEntity(
                sessionId = sessionId,
                exerciseId = draft.exerciseId,
                position = position,
                supersetGroup = draft.supersetGroup,
                templateExerciseId = draft.templateExerciseId,
                notes = draft.notes,
                createdAt = createdAt,
                updatedAt = createdAt,
            )
        }
}
