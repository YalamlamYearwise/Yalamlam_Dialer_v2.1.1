package com.example.securedialer.blocking

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.securedialer.calllog.callKey
import com.example.securedialer.contacts.ContactNumber
import com.example.securedialer.data.appDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

enum class BlockNotifyMode(val label: String) {
    ALL("All blocks"),
    NON_BLACKLIST("Non-blocklist blocks"),
    NEVER("Never"),
}

data class SimBlockRules(
    val blockAllIncoming: Boolean = false,
    val blockUnknown: Boolean = false,
    val blockPrivate: Boolean = false,
)

data class BlockListEntry(
    val value: String,
    val label: String? = null,
    val isPrefix: Boolean = false,
)

data class BlockingConfig(
    val blocklist: List<BlockListEntry> = emptyList(),
    val trustlist: List<BlockListEntry> = emptyList(),
    val voicemailKeys: Set<String> = emptySet(),
    val perSimSeparate: Boolean = false,
    val sim1Rules: SimBlockRules = SimBlockRules(),
    val sim2Rules: SimBlockRules = SimBlockRules(),
    val notifyMode: BlockNotifyMode = BlockNotifyMode.ALL,
)

class BlockedNumbersRepository(context: Context) {

    private val store = context.applicationContext.appDataStore

    val config: Flow<BlockingConfig> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { p ->
            val legacy = p[LEGACY_KEY].orEmpty().map { BlockListEntry(it) }
            val jsonList = decodeEntries(p[KEY_BLOCKLIST])
            val merged = (jsonList + legacy).distinctBy { "${it.isPrefix}_${callKey(it.value).ifEmpty { it.value }}" }
            BlockingConfig(
                blocklist = merged,
                trustlist = decodeEntries(p[KEY_TRUSTLIST]),
                voicemailKeys = p[KEY_VOICEMAIL_KEYS].orEmpty(),
                perSimSeparate = p[KEY_PER_SIM] ?: false,
                sim1Rules = SimBlockRules(
                    blockAllIncoming = p[KEY_S1_ALL] ?: false,
                    blockUnknown = p[KEY_S1_UNKNOWN] ?: false,
                    blockPrivate = p[KEY_S1_PRIVATE] ?: false,
                ),
                sim2Rules = SimBlockRules(
                    blockAllIncoming = p[KEY_S2_ALL] ?: false,
                    blockUnknown = p[KEY_S2_UNKNOWN] ?: false,
                    blockPrivate = p[KEY_S2_PRIVATE] ?: false,
                ),
                notifyMode = p[KEY_NOTIFY]?.let { n -> BlockNotifyMode.entries.firstOrNull { it.name == n } }
                    ?: BlockNotifyMode.ALL,
            )
        }

    val blocked: Flow<Set<String>> = config.map { cfg ->
        (cfg.blocklist.map { it.value } + cfg.voicemailKeys).toSet()
    }

    suspend fun currentConfig(): BlockingConfig = config.first()

    suspend fun block(raw: String, label: String? = null, isPrefix: Boolean = false): Boolean {
        val number = ContactNumber.dialable(raw) ?: return false
        val key = if (isPrefix) number else callKey(number)
        if (key.isEmpty()) return false
        store.edit { p ->
            val list = (decodeEntries(p[KEY_BLOCKLIST]) + p[LEGACY_KEY].orEmpty().map { BlockListEntry(it) })
                .filterNot { it.isPrefix == isPrefix && (if (isPrefix) it.value == number else callKey(it.value) == key) }
            p.remove(LEGACY_KEY)
            p[KEY_BLOCKLIST] = encodeEntries(listOf(BlockListEntry(number, label, isPrefix)) + list)
        }
        return true
    }

    suspend fun unblock(raw: String, isPrefix: Boolean = false) {
        val key = callKey(raw)
        store.edit { p ->
            val current = decodeEntries(p[KEY_BLOCKLIST]) + p[LEGACY_KEY].orEmpty().map { BlockListEntry(it) }
            p.remove(LEGACY_KEY)
            val filtered = current.filterNot {
                (isPrefix && it.isPrefix && it.value == raw) ||
                    (!isPrefix && !it.isPrefix && (it.value == raw || (key.isNotEmpty() && callKey(it.value) == key)))
            }
            p[KEY_BLOCKLIST] = encodeEntries(filtered)
            if (key.isNotEmpty()) {
                p[KEY_VOICEMAIL_KEYS] = p[KEY_VOICEMAIL_KEYS].orEmpty() - key
            }
        }
    }

    suspend fun addTrust(raw: String, label: String? = null): Boolean {
        val number = ContactNumber.dialable(raw) ?: return false
        val key = callKey(number)
        if (key.isEmpty()) return false
        store.edit { p ->
            val list = decodeEntries(p[KEY_TRUSTLIST]).filterNot { callKey(it.value) == key }
            p[KEY_TRUSTLIST] = encodeEntries(listOf(BlockListEntry(number, label, false)) + list)
        }
        return true
    }

    suspend fun removeTrust(raw: String) {
        val key = callKey(raw)
        store.edit { p ->
            val filtered = decodeEntries(p[KEY_TRUSTLIST]).filterNot {
                it.value == raw || (key.isNotEmpty() && callKey(it.value) == key)
            }
            p[KEY_TRUSTLIST] = encodeEntries(filtered)
        }
    }

    suspend fun setSendToVoicemail(raw: String, enabled: Boolean) {
        val key = callKey(raw)
        if (key.isEmpty()) return
        store.edit { p ->
            val current = p[KEY_VOICEMAIL_KEYS].orEmpty()
            p[KEY_VOICEMAIL_KEYS] = if (enabled) current + key else current - key
        }
    }

    suspend fun setPerSimSeparate(enabled: Boolean) = store.edit { it[KEY_PER_SIM] = enabled }.let { }

    suspend fun setRules(simIndex: Int, rules: SimBlockRules) = store.edit { p ->
        if (simIndex == 1) {
            p[KEY_S2_ALL] = rules.blockAllIncoming
            p[KEY_S2_UNKNOWN] = rules.blockUnknown
            p[KEY_S2_PRIVATE] = rules.blockPrivate
        } else {
            p[KEY_S1_ALL] = rules.blockAllIncoming
            p[KEY_S1_UNKNOWN] = rules.blockUnknown
            p[KEY_S1_PRIVATE] = rules.blockPrivate
        }
    }.let { }

    suspend fun setNotifyMode(mode: BlockNotifyMode) = store.edit { it[KEY_NOTIFY] = mode.name }.let { }

    suspend fun isBlocked(raw: String?): Boolean {
        val cfg = currentConfig()
        val number = raw.orEmpty()
        val key = callKey(number)
        if (key.isNotEmpty() && cfg.trustlist.any { callKey(it.value) == key }) return false
        if (key.isNotEmpty() && key in cfg.voicemailKeys) return true
        val digits = number.filter { it in '0'..'9' }
        return cfg.blocklist.any { entry ->
            if (entry.isPrefix) {
                val pDigits = entry.value.filter { it in '0'..'9' }
                pDigits.isNotEmpty() && (digits.startsWith(pDigits) || number.startsWith(entry.value))
            } else {
                key.isNotEmpty() && callKey(entry.value) == key
            }
        }
    }

    private fun decodeEntries(raw: String?): List<BlockListEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                BlockListEntry(
                    value = o.getString("v"),
                    label = o.optString("l").takeIf { it.isNotBlank() },
                    isPrefix = o.optBoolean("p", false),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeEntries(list: List<BlockListEntry>): String {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().apply {
                put("v", e.value)
                if (e.label != null) put("l", e.label)
                put("p", e.isPrefix)
            })
        }
        return arr.toString()
    }

    private companion object {
        val LEGACY_KEY = stringSetPreferencesKey("blocked_numbers")
        val KEY_BLOCKLIST = stringPreferencesKey("blocklist_v2")
        val KEY_TRUSTLIST = stringPreferencesKey("trustlist_v2")
        val KEY_VOICEMAIL_KEYS = stringSetPreferencesKey("voicemail_keys")
        val KEY_PER_SIM = booleanPreferencesKey("block_per_sim")
        val KEY_S1_ALL = booleanPreferencesKey("block_s1_all")
        val KEY_S1_UNKNOWN = booleanPreferencesKey("block_s1_unknown")
        val KEY_S1_PRIVATE = booleanPreferencesKey("block_s1_private")
        val KEY_S2_ALL = booleanPreferencesKey("block_s2_all")
        val KEY_S2_UNKNOWN = booleanPreferencesKey("block_s2_unknown")
        val KEY_S2_PRIVATE = booleanPreferencesKey("block_s2_private")
        val KEY_NOTIFY = stringPreferencesKey("block_notify_mode")
    }
}
