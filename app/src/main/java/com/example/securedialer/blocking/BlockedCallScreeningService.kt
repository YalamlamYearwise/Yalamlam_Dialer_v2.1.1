package com.example.securedialer.blocking

import android.Manifest
import android.os.Build
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService
import androidx.annotation.RequiresApi
import com.example.securedialer.calllog.callKey
import com.example.securedialer.permissions.PermissionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

@RequiresApi(Build.VERSION_CODES.Q)
class BlockedCallScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }
        val number = callDetails.handle?.schemeSpecificPart.orEmpty()
        val cfg = runCatching {
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(1500) { BlockedNumbersRepository(applicationContext).currentConfig() }
            }
        }.getOrNull()

        if (cfg == null) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val key = callKey(number)
        val digits = number.filter { it in '0'..'9' }

        // 1. Trustlist always passes through
        if (key.isNotEmpty() && cfg.trustlist.any { callKey(it.value) == key }) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val inBlocklist = (key.isNotEmpty() && key in cfg.voicemailKeys) || cfg.blocklist.any { entry ->
            if (entry.isPrefix) {
                val pDigits = entry.value.filter { it in '0'..'9' }
                pDigits.isNotEmpty() && (digits.startsWith(pDigits) || number.startsWith(entry.value))
            } else {
                key.isNotEmpty() && callKey(entry.value) == key
            }
        }

        val rules = cfg.sim1Rules
        val isPrivate = digits.isEmpty()
        val blockedByRule = (isPrivate && rules.blockPrivate) ||
            rules.blockAllIncoming ||
            (!isPrivate && rules.blockUnknown && !isSavedContact(number))

        val shouldReject = inBlocklist || blockedByRule
        val skipNotif = when (cfg.notifyMode) {
            BlockNotifyMode.NEVER -> true
            BlockNotifyMode.NON_BLACKLIST -> inBlocklist
            BlockNotifyMode.ALL -> false
        }

        val response = if (shouldReject) {
            CallResponse.Builder()
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSilenceCall(true)
                .setSkipNotification(skipNotif)
                .setSkipCallLog(false)
                .build()
        } else {
            CallResponse.Builder().build()
        }
        respondToCall(callDetails, response)
    }

    private fun isSavedContact(number: String): Boolean {
        if (!PermissionHandler.isGranted(applicationContext, Manifest.permission.READ_CONTACTS)) return true
        return try {
            val uri = ContactsContract.PhoneLookup.CONTENT_FILTER_URI.buildUpon().appendPath(number).build()
            applicationContext.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
                ?.use { it.moveToFirst() } == true
        } catch (_: Exception) {
            true
        }
    }
}
