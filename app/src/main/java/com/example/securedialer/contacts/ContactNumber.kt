package com.example.securedialer.contacts

import com.example.securedialer.security.PhoneInput
import com.example.securedialer.security.PhoneNumberSanitizer

object ContactNumber {

    // Cosmetic separators/bidi marks commonly present in stored contacts. Everything else must pass strict validation.
    private val FORMATTING = Regex("[\\s\\-().\\u00A0\\u200E\\u200F\\u202A-\\u202E]")

    /** Returns a strictly validated dialable number (<= 20 chars), or null. */
    fun dialable(raw: String?): String? =
        (PhoneNumberSanitizer.validate(raw?.replace(FORMATTING, "")) as? PhoneInput.Valid)?.number
}
