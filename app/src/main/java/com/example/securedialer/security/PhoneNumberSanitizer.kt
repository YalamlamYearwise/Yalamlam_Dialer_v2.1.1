package com.example.securedialer.security

/** Outcome of validating a raw phone/USSD string. */
sealed interface PhoneInput {
    data class Valid(val number: String) : PhoneInput
    data class Invalid(val reason: Reason) : PhoneInput

    enum class Reason { EMPTY, TOO_LONG, ILLEGAL_CHARACTER, MISPLACED_PLUS }
}

/**
 * Strict allow-list validation: ASCII digits, '*', '#', and a single leading '+'.
 * Rejects (never silently "repairs") anything else, so no separators, whitespace,
 * control chars, Unicode digits, or URI/Intent metacharacters (':', '/', '?', '%', ';', ',') get through.
 */
object PhoneNumberSanitizer {

    /** Hard cap for dialed/validated numbers (digits, '+', '*', '#'). The UI and validation share it. */
    const val MAX_LENGTH = 20

    // Explicit ASCII check: Char.isDigit() accepts Unicode digits (e.g. Arabic-Indic), so don't use it.
    private fun Char.isAllowedBody() = this in '0'..'9' || this == '*' || this == '#'

    /** Validate for dialing. Input is NOT trimmed or normalized. */
    fun validate(raw: String?): PhoneInput {
        if (raw.isNullOrEmpty()) return PhoneInput.Invalid(PhoneInput.Reason.EMPTY)
        if (raw.length > MAX_LENGTH) return PhoneInput.Invalid(PhoneInput.Reason.TOO_LONG)

        raw.forEachIndexed { i, c ->
            when {
                c == '+' -> if (i != 0) return PhoneInput.Invalid(PhoneInput.Reason.MISPLACED_PLUS)
                !c.isAllowedBody() -> return PhoneInput.Invalid(PhoneInput.Reason.ILLEGAL_CHARACTER)
            }
        }
        if (raw == "+") return PhoneInput.Invalid(PhoneInput.Reason.EMPTY)
        return PhoneInput.Valid(raw)
    }

    /** Live keypad/text-field filter: drops disallowed chars, keeps '+' only at index 0, caps length. */
    fun filterTyping(raw: String): String = buildString {
        for (c in raw) {
            if (length >= MAX_LENGTH) break
            if (c.isAllowedBody() || (c == '+' && isEmpty())) append(c)
        }
    }

    fun isValid(raw: String?): Boolean = validate(raw) is PhoneInput.Valid
}
