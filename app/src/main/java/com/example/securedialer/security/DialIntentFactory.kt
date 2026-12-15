package com.example.securedialer.security

import android.content.Intent
import android.net.Uri

/**
 * Builds tel: intents only from validated numbers.
 * Uri.fromParts percent-encodes reserved chars (e.g. '#' -> %23); never concatenate "tel:" + input.
 */
object DialIntentFactory {

    /** Direct call. Requires CALL_PHONE granted. Returns null for invalid input. */
    fun call(raw: String?): Intent? = build(Intent.ACTION_CALL, raw)

    /** Opens dialer pre-filled; no permission needed. Returns null for invalid input. */
    fun dial(raw: String?): Intent? = build(Intent.ACTION_DIAL, raw)

    private fun build(action: String, raw: String?): Intent? {
        val valid = PhoneNumberSanitizer.validate(raw) as? PhoneInput.Valid ?: return null
        return Intent(action, Uri.fromParts("tel", valid.number, null))
    }
}
