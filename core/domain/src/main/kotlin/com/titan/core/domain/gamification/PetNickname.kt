package com.titan.core.domain.gamification

/**
 * What a pet may be called.
 *
 * One pure rule, read by the rename dialog (to say why a name is refused), by the repository (to
 * refuse it anyway) and by the reader of a restored row (to drop a name that fails it).
 */
object PetNickname {

    /**
     * The longest a nickname can be, in Unicode code points.
     *
     * Code points rather than UTF-16 units, so an emoji outside the basic plane counts once.
     * Not grapheme clusters: a flag or a skin-toned emoji is two or more code points and counts
     * as that many, because a grapheme count depends on the platform's Unicode tables and this
     * rule has to give the same answer on every build that reads a restored row.
     */
    const val MAX_LENGTH = 24

    /**
     * Checks [raw] and answers with the name to store.
     *
     * Surrounding whitespace is trimmed first and is not a reason to refuse: a trailing space
     * from a keyboard's autocomplete is not something the user typed on purpose.
     */
    fun validate(raw: String): PetNicknameResult {
        val trimmed = raw.trim()
        return when {
            trimmed.isEmpty() -> PetNicknameResult.Blank
            trimmed.hasRefusedCodePoint() -> PetNicknameResult.ControlCharacters
            trimmed.codePointCount(0, trimmed.length) > MAX_LENGTH -> PetNicknameResult.TooLong
            else -> PetNicknameResult.Valid(trimmed)
        }
    }

    /** [raw] as a stored nickname, or null if it fails the rule — the reader's degrade. */
    fun orNull(raw: String?): String? = raw?.let { (validate(it) as? PetNicknameResult.Valid)?.nickname }

    /**
     * Whether this holds a code point a one-line name cannot: an ISO control character, a line
     * or paragraph separator (each of which breaks the line as a newline does without being a
     * control character), or half of a surrogate pair, which no encoding stores faithfully.
     */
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

    /**
     * Holds a character that breaks or corrupts a one-line name — a newline, a tab, a NUL, a
     * Unicode line or paragraph separator, or an unpaired surrogate.
     */
    data object ControlCharacters : PetNicknameResult
}
