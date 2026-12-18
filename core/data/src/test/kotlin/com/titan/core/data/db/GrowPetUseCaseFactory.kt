package com.titan.core.data.db

import com.titan.core.data.mapper.SessionMapper
import com.titan.core.data.mapper.WorkoutSetMapper
import com.titan.core.data.repository.HealthConnectSessionRepositoryImpl
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.usecase.DecidePetEvolutionUseCase
import com.titan.core.domain.usecase.GrowPetUseCase
import com.titan.core.domain.usecase.ReadTrainingHistoryUseCase

/** The growth step over [db], reading its history from the same database as the app's graph does. */
internal fun growPetUseCase(
    db: TitanDatabase,
    sessionRepository: SessionRepository,
    exerciseRepository: ExerciseRepository,
    petRepository: PetRepository,
    gamificationRepository: GamificationRepository,
): GrowPetUseCase {
    val history = ReadTrainingHistoryUseCase(
        sessionRepository,
        exerciseRepository,
        HealthConnectSessionRepositoryImpl(
            db.workoutSessionDao(),
            db.workoutSetDao(),
            db.deletedHealthConnectSessionDao(),
            SessionMapper(),
            WorkoutSetMapper(),
        ),
    )
    return GrowPetUseCase(petRepository, gamificationRepository, history, DecidePetEvolutionUseCase(history))
}
