package com.titan.core.domain.validation

/** Outcome of a domain validation rule. */
sealed class ValidationResult {

    /** The value satisfies every rule. */
    data object Valid : ValidationResult()

    /** The value was refused. */
    data class Invalid(val reason: String) : ValidationResult() {
        init {
            require(reason.isNotBlank()) { "an Invalid result must carry a reason" }
        }
    }

    /** True when this is [Valid]. */
    val isValid: Boolean get() = this is Valid

    /** The refusal reason, or null when [Valid]. */
    fun reasonOrNull(): String? = (this as? Invalid)?.reason
}
