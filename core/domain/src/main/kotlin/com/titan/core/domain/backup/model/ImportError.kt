package com.titan.core.domain.backup.model

/** Every way an import can refuse a document, as a closed set. */
sealed interface ImportError {

    /**
     * The document is not JSON, or is not JSON shaped like an [ExportDocument].
     *
     * @property reason the parser's own message, for a bug report.
     */
    data class MalformedJson(val reason: String) : ImportError

    /**
     * The document parses, and says it was written at a schema version this build does not read.
     *
     * @property found what the document claims.
     * @property supported what this build reads.
     */
    data class UnsupportedSchemaVersion(
        val found: Int,
        val supported: Int,
    ) : ImportError

    /**
     * The document parses at a version this build reads, and breaks a constraint of the database or a range of the
     * format.
     *
     * @property reason which rule broke and where — "workout_set.session_exercise_id 42 names a session_exercise the
     *   document does not contain".
     * @property liveStateCleared true when the transaction refused it, after the live session and the drafts were
     *   cleared; false when the validator did, before anything was touched.
     */
    data class ConstraintViolation(
        val reason: String,
        val liveStateCleared: Boolean = false,
    ) : ImportError

    /**
     * The file is larger than any backup this build could hold in memory, and was not read past the limit.
     *
     * @property limitBytes the largest document this build reads — `ExportFormat.MAX_DOCUMENT_BYTES`, for a screen to
     *   name.
     */
    data class DocumentTooLarge(val limitBytes: Long) : ImportError

    /**
     * The document could not be read, or the device could not take the rows it holds.
     *
     * @property reason the underlying message, for a log.
     * @property liveStateCleared true when the transaction failed, after the live session and the drafts were cleared;
     *   false when the file could not be read, before anything was touched.
     */
    data class IoFailure(
        val reason: String,
        val liveStateCleared: Boolean = false,
    ) : ImportError

    /**
     * The live session or one of the two drafts could not be cleared.
     *
     * @property reason the underlying message, for a log.
     */
    data class LiveStateNotCleared(val reason: String) : ImportError

    /**
     * Every row in the document was restored, and the settings write that follows the rows did not land.
     *
     * @property rowsRestored the rows the transaction committed.
     * @property reason the underlying message, for a log.
     */
    data class SettingsNotRestored(
        val rowsRestored: Long,
        val reason: String,
    ) : ImportError

    /**
     * Every row and every setting was restored, and the reminder alarms could not be brought into line with them.
     *
     * @property rowsRestored the rows the transaction committed.
     * @property reason the underlying message, for a log.
     */
    data class RemindersNotRescheduled(
        val rowsRestored: Long,
        val reason: String,
    ) : ImportError
}
