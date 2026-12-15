package com.example.securedialer.calllog

import android.Manifest
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract
import com.example.securedialer.ip.IpApp
import com.example.securedialer.permissions.PermissionHandler
import com.example.securedialer.sim.SimRepository

class CallLogRepository(
    context: Context,
    private val simRepository: SimRepository,
) {
    private val appContext = context.applicationContext

    private data class RawRow(
        val id: Long,
        val number: String,
        val cachedName: String?,
        val kind: CallKind,
        val timestamp: Long,
        val durationSec: Long,
        val accountId: String?,
        val componentName: String?,
    )

    fun load(limit: Int = 500): List<CallLogEntry>? {
        if (!PermissionHandler.isGranted(appContext, Manifest.permission.READ_CALL_LOG)) return null

        val simSlots = simRepository.getSimSlotLookup()
        val simPkgs = simRepository.getSimComponentPackages()
        val names = loadContactNames()

        val args = Bundle().apply {
            putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(CallLog.Calls.DATE))
            putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
            putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
        }

        val rawRows = try {
            appContext.contentResolver.query(CallLog.Calls.CONTENT_URI, PROJECTION, args, null)?.use { c ->
                val idI = c.getColumnIndexOrThrow(CallLog.Calls._ID)
                val numberI = c.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
                val nameI = c.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
                val typeI = c.getColumnIndexOrThrow(CallLog.Calls.TYPE)
                val dateI = c.getColumnIndexOrThrow(CallLog.Calls.DATE)
                val durI = c.getColumnIndexOrThrow(CallLog.Calls.DURATION)
                val accI = c.getColumnIndexOrThrow(CallLog.Calls.PHONE_ACCOUNT_ID)
                val compI = c.getColumnIndexOrThrow(CallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME)

                val list = ArrayList<RawRow>(c.count)
                while (c.moveToNext()) {
                    list.add(
                        RawRow(
                            id = c.getLong(idI),
                            number = cleanNumber(c.getString(numberI)),
                            cachedName = c.getString(nameI)?.takeIf { it.isNotBlank() },
                            kind = callKindOf(c.getInt(typeI)),
                            timestamp = c.getLong(dateI),
                            durationSec = c.getLong(durI),
                            accountId = c.getString(accI),
                            componentName = c.getString(compI),
                        )
                    )
                }
                list
            } ?: emptyList()
        } catch (_: SecurityException) {
            return null
        } catch (_: IllegalArgumentException) {
            return emptyList()
        }

        // Honor / MediaTek store 0-based slot index ("0" = SIM 1, "1" = SIM 2) in PHONE_ACCOUNT_ID
        val usesZeroBasedSlot = rawRows.any { it.accountId?.trim() == "0" }

        val out = ArrayList<CallLogEntry>(rawRows.size)
        for (row in rawRows) {
            val source = classify(row.componentName, row.accountId, simSlots, simPkgs, usesZeroBasedSlot) ?: continue
            out.add(
                CallLogEntry(
                    id = row.id,
                    number = row.number,
                    name = names[callKey(row.number)] ?: row.cachedName,
                    kind = row.kind,
                    timestamp = row.timestamp,
                    durationSec = row.durationSec,
                    source = source,
                )
            )
        }
        return out
    }

    private fun loadContactNames(): Map<String, String> {
        if (!PermissionHandler.isGranted(appContext, Manifest.permission.READ_CONTACTS)) return emptyMap()
        val map = HashMap<String, String>()
        try {
            appContext.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ),
                null, null, null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val key = callKey(c.getString(0).orEmpty())
                    val name = c.getString(1)
                    if (key.isNotEmpty() && !name.isNullOrBlank()) map.putIfAbsent(key, name)
                }
            }
        } catch (_: Exception) {
        }
        return map
    }

    fun delete(ids: List<Long>): Boolean {
        if (ids.isEmpty()) return true
        if (!PermissionHandler.isGranted(appContext, Manifest.permission.WRITE_CALL_LOG)) return false
        return try {
            ids.chunked(200).forEach { chunk ->
                val where = "${CallLog.Calls._ID} IN (${chunk.joinToString(",") { "?" }})"
                appContext.contentResolver.delete(
                    CallLog.Calls.CONTENT_URI,
                    where,
                    chunk.map { it.toString() }.toTypedArray(),
                )
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun classify(
        component: String?,
        accountId: String?,
        simSlots: Map<String, Int>,
        simPkgs: Set<String>,
        usesZeroBasedSlot: Boolean,
    ): CallSource? {
        val comp = component.orEmpty().trim()
        val acc = accountId.orEmpty().trim()
        val pkg = ComponentName.unflattenFromString(comp)?.packageName
            ?: comp.substringBefore('/').trim()

        if (EXCLUDED_PACKAGES.any { ex ->
                pkg.equals(ex, ignoreCase = true) ||
                    comp.contains(ex, ignoreCase = true) ||
                    acc.contains(ex, ignoreCase = true)
            } || pkg.contains("whatsapp", ignoreCase = true) || acc.contains("whatsapp", ignoreCase = true)
        ) {
            return null
        }

        for ((ipPkg, app) in IP_SOURCES) {
            if (pkg.equals(ipPkg, ignoreCase = true) ||
                comp.contains(ipPkg, ignoreCase = true) ||
                acc.contains(ipPkg, ignoreCase = true) ||
                acc.equals(app.label, ignoreCase = true)
            ) {
                return CallSource.Ip(app)
            }
        }

        val slot: Int? = when {
            usesZeroBasedSlot && acc == "0" -> 0
            usesZeroBasedSlot && acc == "1" -> 1
            acc.isNotEmpty() && simSlots.containsKey(acc) -> simSlots[acc]
            acc.equals("sim1", ignoreCase = true) -> 0
            acc.equals("sim2", ignoreCase = true) -> 1
            else -> null
        }

        val isTelephony = pkg.isEmpty() ||
            slot != null ||
            pkg in simPkgs ||
            pkg in TELEPHONY_PACKAGES ||
            TELEPHONY_PREFIXES.any { pkg.startsWith(it, ignoreCase = true) }

        return if (isTelephony) CallSource.Sim(slot) else null
    }

    private fun cleanNumber(raw: String?): String {
        val s = raw.orEmpty()
        return if (s.startsWith("-") || s.none { it in '0'..'9' }) "" else s
    }

    private companion object {
        val IP_SOURCES: Map<String, IpApp> =
            listOf(IpApp.ALAAP, IpApp.BRILLIANT, IpApp.ORBITALK).associateBy { it.packageName }

        val EXCLUDED_PACKAGES: Set<String> = setOf(
            IpApp.WHATSAPP.packageName,
            "com.whatsapp.w4b",
            IpApp.IMO.packageName,
            "com.facebook.orca",
            "org.telegram.messenger",
            "com.viber.voip",
        )

        val TELEPHONY_PACKAGES = setOf(
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.services.telephony",
            "com.android.providers.telephony",
            "com.samsung.android.incallui",
            "com.sec.android.app.telephonyui",
            "com.hihonor.telecom",
            "com.huawei.telecom",
            "com.qualcomm.qti.telephonyservice",
            "com.mediatek.telephony",
        )

        val TELEPHONY_PREFIXES = listOf(
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.services.telephony",
            "com.hihonor.",
            "com.huawei.",
            "com.samsung.android.",
            "com.qualcomm.",
            "com.mediatek.",
        )

        val PROJECTION = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION,
            CallLog.Calls.PHONE_ACCOUNT_ID,
            CallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME,
        )
    }
}
