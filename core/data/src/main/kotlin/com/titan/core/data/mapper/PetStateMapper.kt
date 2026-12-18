package com.titan.core.data.mapper

import com.titan.core.data.db.entity.FoodSeenEntity
import com.titan.core.data.db.entity.PetBackdropEntity
import com.titan.core.data.db.entity.PetFeedEntity
import com.titan.core.data.db.entity.PetLoadoutEntity
import com.titan.core.data.db.entity.PetStateEntity
import com.titan.core.data.db.entity.PetUnlockEntity
import com.titan.core.data.db.entity.UnlockDropEntity
import com.titan.core.domain.backup.model.FoodSeenRow
import com.titan.core.domain.backup.model.PetBackdropRow
import com.titan.core.domain.backup.model.PetFeedRow
import com.titan.core.domain.backup.model.PetLoadoutRow
import com.titan.core.domain.backup.model.PetStateRow
import com.titan.core.domain.backup.model.PetUnlockRow
import com.titan.core.domain.backup.model.UnlockDropRow
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel

/** This row as the checkpoint a pet's life is simulated from. Fuel is clamped by the simulation. */
fun PetStateEntity.toDomain(): TitanCheckpoint = TitanCheckpoint(fuel = fuel, at = updatedAt)

fun TitanCheckpoint.toEntity(petId: Long): PetStateEntity = PetStateEntity(petId = petId, fuel = fuel, updatedAt = at)

fun PetStateEntity.toRow(): PetStateRow = PetStateRow(petId = petId, fuel = fuel, updatedAt = updatedAt)

/** The restore boundary's half of the repair: fuel into range. */
fun PetStateRow.toEntity(): PetStateEntity =
    PetStateEntity(petId = petId, fuel = fuel.coerceIn(0, TitanFuel.MAX), updatedAt = updatedAt)

fun PetFeedEntity.toRow(): PetFeedRow = PetFeedRow(collectedItemId = collectedItemId, petId = petId, fedAt = fedAt)

fun PetFeedRow.toEntity(): PetFeedEntity =
    PetFeedEntity(collectedItemId = collectedItemId, petId = petId, fedAt = fedAt)

fun FoodSeenEntity.toRow(): FoodSeenRow = FoodSeenRow(collectibleId = collectibleId, seenUpTo = seenUpTo)

fun FoodSeenRow.toEntity(): FoodSeenEntity = FoodSeenEntity(collectibleId = collectibleId, seenUpTo = seenUpTo)

fun PetUnlockEntity.toRow(): PetUnlockRow =
    PetUnlockRow(key = key, unlockedAt = unlockedAt, origin = origin, seenAt = seenAt)

fun PetUnlockRow.toEntity(): PetUnlockEntity =
    PetUnlockEntity(key = key, unlockedAt = unlockedAt, origin = origin, seenAt = seenAt)

fun PetLoadoutEntity.toRow(): PetLoadoutRow = PetLoadoutRow(petId = petId, slot = slot, gear = gear)

fun PetLoadoutRow.toEntity(): PetLoadoutEntity = PetLoadoutEntity(petId = petId, slot = slot, gear = gear)

fun PetBackdropEntity.toRow(): PetBackdropRow = PetBackdropRow(petId = petId, habitat = habitat)

fun PetBackdropRow.toEntity(): PetBackdropEntity = PetBackdropEntity(petId = petId, habitat = habitat)

fun UnlockDropEntity.toRow(): UnlockDropRow =
    UnlockDropRow(event = event, itemKey = itemKey, rolledAt = rolledAt, seen = seen)

fun UnlockDropRow.toEntity(): UnlockDropEntity =
    UnlockDropEntity(event = event, itemKey = itemKey, rolledAt = rolledAt, seen = seen)
