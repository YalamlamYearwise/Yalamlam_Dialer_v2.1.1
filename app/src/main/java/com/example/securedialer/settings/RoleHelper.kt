package com.example.securedialer.settings

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telecom.TelecomManager
import androidx.core.content.getSystemService

/** Default-phone-app and call-screening role checks / request intents. */
object RoleHelper {

    fun isDefaultDialer(context: Context): Boolean =
        runCatching { context.getSystemService<TelecomManager>()?.defaultDialerPackage == context.packageName }
            .getOrDefault(false)

    /** Intent that asks the user to make this app the default phone app, or null if impossible. */
    fun dialerRequestIntent(context: Context): Intent? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService<RoleManager>()
                ?.takeIf { it.isRoleAvailable(RoleManager.ROLE_DIALER) }
                ?.createRequestRoleIntent(RoleManager.ROLE_DIALER)
        } else {
            Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER)
                .putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
        }
    }.getOrNull()

    fun isScreeningApp(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            runCatching { context.getSystemService<RoleManager>()?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true }
                .getOrDefault(false)

    fun screeningRequestIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            context.getSystemService<RoleManager>()
                ?.takeIf { it.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) }
                ?.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
        }.getOrNull()
    }
}
