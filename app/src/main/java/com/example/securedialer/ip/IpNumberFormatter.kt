package com.example.securedialer.ip

import com.example.securedialer.security.PhoneInput
import com.example.securedialer.security.PhoneNumberSanitizer

/** Strict validation + Bangladesh-aware normalization for IP calls (digits and leading '+' only). */
object IpNumberFormatter {

    data class Formatted(val value: String) {
        val isInternational: Boolean get() = value.startsWith("+")
        val digits: String get() = value.filter { it in '0'..'9' }
    }

    sealed interface Result {
        data class Valid(val number: Formatted) : Result
        data class Invalid(val message: String) : Result
    }

    fun format(raw: String?): Result {
        if (raw.isNullOrEmpty()) return Result.Invalid("Enter a number first")

        val valid = PhoneNumberSanitizer.validate(raw) as? PhoneInput.Valid
            ?: return Result.Invalid("Invalid phone number")

        val n = valid.number
        if ('*' in n || '#' in n) return Result.Invalid("IP calls support digits and + only")

        val normalized = when {
            n.startsWith("00") -> "+" + n.drop(2)                 // 00880... -> +880...
            n.startsWith("01") && n.length == 11 -> "+88$n"       // 017XXXXXXXX -> +8801XXXXXXXXX
            n.startsWith("8801") && n.length == 13 -> "+$n"       // 8801XXXXXXXXX -> +8801XXXXXXXXX
            else -> n
        }

        val digitCount = normalized.count { it in '0'..'9' }
        if (digitCount !in 7..15) return Result.Invalid("Invalid phone number length")

        return Result.Valid(Formatted(normalized))
    }
}
