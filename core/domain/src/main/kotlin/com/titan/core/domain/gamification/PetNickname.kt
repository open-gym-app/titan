package com.titan.core.domain.gamification

/** What a pet may be called. */
object PetNickname {

    /** The longest a nickname can be, in Unicode code points. */
    const val MAX_LENGTH = 24

    /** Checks [raw] and answers with the name to store. */
    fun validate(raw: String): PetNicknameResult {
        val trimmed = raw.trim()
        return when {
            trimmed.isEmpty() -> PetNicknameResult.Blank
            trimmed.hasRefusedCodePoint() -> PetNicknameResult.ControlCharacters
            trimmed.codePointCount(0, trimmed.length) > MAX_LENGTH -> PetNicknameResult.TooLong
            else -> PetNicknameResult.Valid(trimmed)
        }
    }

    /** [raw] as a stored nickname, or null if it fails the rule. */
    fun orNull(raw: String?): String? = raw?.let { (validate(it) as? PetNicknameResult.Valid)?.nickname }

    /** Whether this holds an ISO control character, a line or paragraph separator, or half of a surrogate pair. */
    private fun String.hasRefusedCodePoint(): Boolean {
        var index = 0
        while (index < length) {
            val codePoint = codePointAt(index)
            if (Character.isISOControl(codePoint) || Character.getType(codePoint) in REFUSED_TYPES) return true
            index += Character.charCount(codePoint)
        }
        return false
    }

    private val REFUSED_TYPES = setOf(
        Character.LINE_SEPARATOR.toInt(),
        Character.PARAGRAPH_SEPARATOR.toInt(),
        Character.SURROGATE.toInt(),
    )
}

/** The answer to "may a pet be called this". */
sealed interface PetNicknameResult {

    /** Yes, as [nickname] — the input with its surrounding whitespace removed. */
    data class Valid(val nickname: String) : PetNicknameResult

    /** Nothing but whitespace. */
    data object Blank : PetNicknameResult

    /** Longer than [PetNickname.MAX_LENGTH]. */
    data object TooLong : PetNicknameResult

    /** Holds a character that breaks or corrupts a one-line name. */
    data object ControlCharacters : PetNicknameResult
}
