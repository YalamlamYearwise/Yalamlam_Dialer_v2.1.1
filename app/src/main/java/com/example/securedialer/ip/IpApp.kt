package com.example.securedialer.ip

import android.content.Context

/**
 * The five supported calling apps, always listed in the IP Call sheet.
 * Package names must match the <queries> entries in AndroidManifest.xml.
 */
enum class IpApp(val label: String, val packageName: String) {
    ALAAP("Alaap", "com.alaap.app"),
    BRILLIANT("Brilliant Connect", "com.brilliant.connect.com.bd"),
    ORBITALK("OrbiTalk", "com.orbitalk.app"),
    WHATSAPP("WhatsApp", "com.whatsapp"),
    IMO("Imo", "com.imo.android.imoim"),
}

class IpAppRepository(context: Context) {

    private val pm = context.applicationContext.packageManager

    /** Installed, enabled and launchable. Visibility on Android 11+ comes from the manifest <queries>. */
    fun isInstalled(app: IpApp): Boolean =
        runCatching { pm.getLaunchIntentForPackage(app.packageName) != null }.getOrDefault(false)
}
