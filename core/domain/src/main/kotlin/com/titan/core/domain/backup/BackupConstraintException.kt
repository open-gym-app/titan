package com.titan.core.domain.backup

import com.titan.core.domain.backup.model.ImportError

/**
 * The database refused a row of an import, after the transaction was rolled back.
 *
 * @param message what SQLite said, forwarded into [ImportError.ConstraintViolation.reason].
 * @param cause the underlying storage exception, kept for the log.
 */
class BackupConstraintException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
