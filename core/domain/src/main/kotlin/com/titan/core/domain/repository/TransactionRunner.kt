package com.titan.core.domain.repository

/** Runs work as one transaction over the whole store. */
interface TransactionRunner {

    /** Runs [block] in a transaction, which is rolled back if it throws. Nested transactions join it. */
    suspend fun <T> run(block: suspend () -> T): T
}
