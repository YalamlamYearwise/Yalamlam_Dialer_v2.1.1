package com.example.securedialer.ip

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.core.content.getSystemService

object ClipboardHelper {

    /** Copies plain text; flagged sensitive on Android 13+ (hidden from clipboard previews). Never throws. */
    fun copySensitive(context: Context, label: String, text: String): Boolean {
        val clipboard = context.getSystemService<ClipboardManager>() ?: return false

        val description = ClipDescription(label, arrayOf(ClipDescription.MIMETYPE_TEXT_PLAIN))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }

        return try {
            clipboard.setPrimaryClip(ClipData(description, ClipData.Item(text)))
            true
        } catch (e: RuntimeException) {
            false
        }
    }
}
