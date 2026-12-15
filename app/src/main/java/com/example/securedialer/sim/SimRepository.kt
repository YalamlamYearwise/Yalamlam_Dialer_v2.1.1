package com.example.securedialer.sim

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import androidx.core.content.getSystemService
import com.example.securedialer.permissions.PermissionHandler

class SimRepository(context: Context) {

    private val appContext = context.applicationContext

    fun getActiveSims(): List<SimInfo> =
        runCatching { loadSims() }.getOrDefault(emptyList())

    /**
     * Exact PhoneAccountHandle.id / iccId / subscriptionId lookup.
     * Does NOT blindly map "1" -> slot 0 because Honor/MediaTek store 0-based slot IDs ("0" = SIM 1, "1" = SIM 2).
     */
    @SuppressLint("MissingPermission")
    fun getSimSlotLookup(): Map<String, Int> {
        val map = HashMap<String, Int>()
        val sims = getActiveSims()
        sims.forEach { sim ->
            map[sim.handle.id] = sim.slotIndex
        }
        if (PermissionHandler.isGranted(appContext, Manifest.permission.READ_PHONE_STATE)) {
            val subs = runCatching {
                appContext.getSystemService<SubscriptionManager>()?.activeSubscriptionInfoList.orEmpty()
            }.getOrDefault(emptyList())
            subs.forEach { s ->
                if (s.simSlotIndex >= 0) {
                    if (!s.iccId.isNullOrEmpty()) map[s.iccId] = s.simSlotIndex
                    map.putIfAbsent(s.subscriptionId.toString(), s.simSlotIndex)
                }
            }
        }
        return map
    }

    fun getSimComponentPackages(): Set<String> =
        getActiveSims().map { it.handle.componentName.packageName }.toSet()

    @SuppressLint("MissingPermission")
    private fun loadSims(): List<SimInfo> {
        if (!PermissionHandler.isGranted(appContext, Manifest.permission.READ_PHONE_STATE)) return emptyList()
        if (!appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) return emptyList()

        val telecom = appContext.getSystemService<TelecomManager>() ?: return emptyList()
        val subs: List<SubscriptionInfo> =
            appContext.getSystemService<SubscriptionManager>()?.activeSubscriptionInfoList.orEmpty()

        val entries = telecom.callCapablePhoneAccounts.mapNotNull { handle ->
            val account = runCatching { telecom.getPhoneAccount(handle) }.getOrNull()
            val label = account?.label?.toString()
            val sub = subs.matchFor(handle, label)
            val isSim = account?.hasCapabilities(PhoneAccount.CAPABILITY_SIM_SUBSCRIPTION) == true
            if (!isSim && sub == null) null else Triple(handle, sub, label)
        }

        return entries.mapIndexed { index, (handle, sub, label) ->
            SimInfo(
                handle = handle,
                slotIndex = sub?.simSlotIndex?.takeIf { it >= 0 } ?: index,
                carrierName = sub?.carrierName?.toString()?.takeIf { it.isNotBlank() }
                    ?: sub?.displayName?.toString()?.takeIf { it.isNotBlank() }
                    ?: label?.takeIf { it.isNotBlank() }
                    ?: "SIM ${index + 1}",
            )
        }.sortedBy { it.slotIndex }
    }

    private fun List<SubscriptionInfo>.matchFor(handle: PhoneAccountHandle, label: String?): SubscriptionInfo? =
        firstOrNull { s ->
            s.subscriptionId.toString() == handle.id ||
                (!s.iccId.isNullOrEmpty() && s.iccId == handle.id) ||
                s.simSlotIndex.toString() == handle.id
        } ?: label?.let { l ->
            singleOrNull { s ->
                l.equals(s.displayName?.toString(), ignoreCase = true) ||
                    l.equals(s.carrierName?.toString(), ignoreCase = true)
            }
        }
}
