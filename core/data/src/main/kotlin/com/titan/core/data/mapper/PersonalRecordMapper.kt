package com.titan.core.data.mapper

import com.titan.core.data.db.entity.PersonalRecordEntity
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import javax.inject.Inject

/** [PersonalRecordEntity] to and from [PersonalRecord]. A row of unknown `pr_type` is dropped. */
class PersonalRecordMapper @Inject constructor() {

    fun toDomainOrNull(entity: PersonalRecordEntity): PersonalRecord? {
        val type = decodeEnum<PrType>(entity.prType) ?: return null
        return PersonalRecord(
            id = entity.id,
            exerciseId = entity.exerciseId,
            workoutSetId = entity.workoutSetId,
            type = type,
            weight = entity.weight,
            reps = entity.reps,
            distance = entity.distance,
            duration = entity.duration,
            estimated1Rm = entity.estimated1Rm,
            achievedAt = entity.achievedAt,
        )
    }

    fun toEntity(record: PersonalRecord): PersonalRecordEntity =
        PersonalRecordEntity(
            id = record.id,
            exerciseId = record.exerciseId,
            workoutSetId = record.workoutSetId,
            prType = record.type.name,
            weight = record.weight,
            reps = record.reps,
            distance = record.distance,
            duration = record.duration,
            estimated1Rm = record.estimated1Rm,
            achievedAt = record.achievedAt,
        )
}
