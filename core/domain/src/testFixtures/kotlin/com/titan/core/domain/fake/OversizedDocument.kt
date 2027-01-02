package com.titan.core.domain.fake

import com.titan.core.domain.backup.ExportFormat
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.WorkoutSessionRow
import com.titan.core.domain.backup.toPayload
import com.titan.core.domain.model.UserPreferences

/** A document whose file is just over [ExportFormat.MAX_DOCUMENT_BYTES], held as one note shared by every session. */
fun oversizedDocument(): ExportDocument {
    val note = "n".repeat(NOTE_LENGTH)
    val sessions = ExportFormat.MAX_DOCUMENT_BYTES / NOTE_LENGTH
    return ExportDocument(
        exportedAt = 0,
        appVersion = "",
        preferences = UserPreferences().toPayload(),
        workoutSession = (1..sessions).map { id ->
            WorkoutSessionRow(
                id = id,
                notes = note,
                isInProgress = false,
                lastActiveAt = 1,
                completedAt = 1,
                createdAt = 1,
                updatedAt = 1,
            )
        },
    )
}

private const val NOTE_LENGTH = 1024 * 1024
