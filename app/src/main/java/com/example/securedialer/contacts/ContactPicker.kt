package com.example.securedialer.contacts

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * Returns a launcher lambda. [onPicked] receives a strictly validated number,
 * or null if the contact's number was unreadable/invalid. Cancel is a no-op.
 */
@Composable
fun rememberContactPicker(onPicked: (String?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            onPicked(readValidNumber(context, uri))
        }
    }
    return {
        try {
            launcher.launch(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI))
        } catch (e: ActivityNotFoundException) {
            onPicked(null)
        }
    }
}

private fun readValidNumber(context: Context, uri: Uri): String? {
    if (uri.authority != ContactsContract.AUTHORITY) return null // only trust the Contacts provider

    val raw = try {
        context.contentResolver.query(uri, arrayOf(Phone.NUMBER), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (e: SecurityException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    return ContactNumber.dialable(raw)
}
