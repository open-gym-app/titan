package com.titan.core.domain.usecase

import com.titan.core.domain.fake.FakeHealthConnectSessionRepository
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.HealthConnectSessionRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.SessionRepository

/** The growth step over these stores, reading its history through them as the app's graph does. */
fun growPetUseCase(
    sessionRepository: SessionRepository,
    exerciseRepository: ExerciseRepository,
    petRepository: PetRepository,
    gamificationRepository: GamificationRepository,
    healthConnectSessionRepository: HealthConnectSessionRepository = FakeHealthConnectSessionRepository(),
): GrowPetUseCase {
    val history = ReadTrainingHistoryUseCase(sessionRepository, exerciseRepository, healthConnectSessionRepository)
    return GrowPetUseCase(petRepository, gamificationRepository, history, DecidePetEvolutionUseCase(history))
}
