package com.example.securedialer.sim

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.telecom.TelecomManager
import com.example.securedialer.security.DialIntentFactory

object SimCallLauncher {

    /** Validated ACTION_CALL intent bound to the SIM's PhoneAccountHandle. Null if the number is invalid. */
    fun buildIntent(number: String, sim: SimInfo): Intent? =
        DialIntentFactory.call(number)
            ?.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, sim.handle)

    /** Returns false instead of throwing (permission revoked, no call handler, ...). */
    fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (e: SecurityException) {
        false
    } catch (e: ActivityNotFoundException) {
        false
    }
}
