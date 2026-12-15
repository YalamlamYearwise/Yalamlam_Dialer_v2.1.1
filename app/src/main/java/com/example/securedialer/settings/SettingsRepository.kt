package com.example.securedialer.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.securedialer.contacts.ContactEmail
import com.example.securedialer.contacts.ContactLabeledValue
import com.example.securedialer.contacts.ContactNumber
import com.example.securedialer.contacts.ContactPhone
import com.example.securedialer.data.appDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest

enum class StorageMode(val label: String) {
    INTERNAL("Internal storage"),
    SD_CARD("External SD card"),
    GOOGLE_DRIVE("Google Drive"),
}

enum class ThemeMode(val label: String) {
    SYSTEM("System default"),
    DARK("Dark Obsidian Glass"),
    LIGHT("Light Ivory Glass"),
}

enum class MergeCallLogMode(val label: String) {
    BY_TIME("By time"),
    BY_CONTACT("By contact"),
}

enum class CallNotifMode(val label: String) {
    BANNER("Banner"),
    FULL_SCREEN("Full screen"),
}

enum class ContactSortOrder(val label: String) {
    FIRST_NAME("First name"),
    LAST_NAME("Last name"),
}

enum class ContactNameFormat(val label: String) {
    FIRST_LAST("First, Last"),
    LAST_FIRST("Last, First"),
}

data class MyCardData(
    val name: String = "My card",
    val phonePrimary: String = "",
    val phoneSecondary: String = "",
    val emailPrimary: String = "",
    val emailSecondary: String = "",
    val organization: String = "",
    val address: String = "",
    val website: String = "",
    val note: String = "",
    val prefix: String = "",
    val firstName: String = "",
    val middleName: String = "",
    val lastName: String = "",
    val suffix: String = "",
    val phoneticFirst: String = "",
    val phoneticMiddle: String = "",
    val phoneticLast: String = "",
    val title: String = "",
    val phones: List<ContactPhone> = emptyList(),
    val emails: List<ContactEmail> = emptyList(),
    val im: String = "",
    val imLabel: String = "AIM",
    val addresses: List<ContactLabeledValue> = emptyList(),
    val nickname: String = "",
    val websites: List<String> = emptyList(),
    val internetCalls: List<String> = emptyList(),
    val dates: List<ContactLabeledValue> = emptyList(),
    val relationships: List<ContactLabeledValue> = emptyList(),
    val ringtoneUri: String? = null,
)

data class DeletedContactRecord(
    val id: Long,
    val name: String,
    val phones: List<String>,
    val deletedAtMs: Long,
)

data class RecordingSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultSimSlot: Int = -1,
    val autoRecord: Boolean = false,
    val mode: StorageMode = StorageMode.INTERNAL,
    val sdTreeUri: String? = null,
    val mergeCallLog: MergeCallLogMode = MergeCallLogMode.BY_TIME,
    val callNotifMode: CallNotifMode = CallNotifMode.BANNER,
    val escalatingRingtone: Boolean = false,
    val autoAnswerSec: Int = 0,
    val powerButtonEndsCall: Boolean = false,
    val dialpadTones: Boolean = true,
    val vibrateOnKeypress: Boolean = true,
    val vibrateOnCallEnd: Boolean = true,
    val speedDials: Map<Int, String> = emptyMap(),
    val quickRejectMessages: List<String> = DEFAULT_REJECT_MESSAGES,
    val simpleView: Boolean = false,
    val contactAccountFilter: String = "ALL",
    val sortOrder: ContactSortOrder = ContactSortOrder.FIRST_NAME,
    val nameFormat: ContactNameFormat = ContactNameFormat.FIRST_LAST,
    val defaultContactAccountName: String? = null,
    val defaultContactAccountType: String? = null,
    val favouriteOrder: List<Long> = emptyList(),
    val myCard: MyCardData = MyCardData(),
    val callerNotes: Map<String, String> = emptyMap(),
    val recentlyDeleted: List<DeletedContactRecord> = emptyList(),
    val hiddenContactKeys: Set<String> = emptySet(),
    val vaultPinHash: String? = null,
    val vaultRecoveryQuestion: String = "",
    val vaultRecoveryAnswerHash: String? = null,
) {
    val hasVaultPin: Boolean get() = !vaultPinHash.isNullOrBlank()

    companion object {
        val DEFAULT_REJECT_MESSAGES = listOf(
            "Sorry, I can't talk right now.",
            "I'll call you back shortly.",
            "In a meeting. Please send a message.",
        )

        fun hashSecret(raw: String): String {
            val bytes = MessageDigest.getInstance("SHA-256")
                .digest(("yalamlam_vault_" + raw.trim().lowercase()).toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}

class SettingsRepository(context: Context) {

    private val store = context.applicationContext.appDataStore

    val settings: Flow<RecordingSettings> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { p ->
            RecordingSettings(
                themeMode = p[THEME]?.let { m -> ThemeMode.entries.firstOrNull { it.name == m } } ?: ThemeMode.SYSTEM,
                defaultSimSlot = p[DEFAULT_SIM] ?: -1,
                autoRecord = p[AUTO] ?: false,
                mode = p[MODE]?.let { m -> StorageMode.entries.firstOrNull { it.name == m } } ?: StorageMode.INTERNAL,
                sdTreeUri = p[SD_TREE],
                mergeCallLog = p[MERGE_LOG]?.let { m -> MergeCallLogMode.entries.firstOrNull { it.name == m } } ?: MergeCallLogMode.BY_TIME,
                callNotifMode = p[NOTIF_MODE]?.let { m -> CallNotifMode.entries.firstOrNull { it.name == m } } ?: CallNotifMode.BANNER,
                escalatingRingtone = p[ESCALATING] ?: false,
                autoAnswerSec = p[AUTO_ANSWER] ?: 0,
                powerButtonEndsCall = p[POWER_ENDS] ?: false,
                dialpadTones = p[TONES] ?: true,
                vibrateOnKeypress = p[VIBRATE] ?: true,
                vibrateOnCallEnd = p[VIBRATE_END] ?: true,
                speedDials = decodeSpeedDials(p[SPEED_DIALS]),
                quickRejectMessages = decodeStrings(p[REJECT_SMS]) ?: RecordingSettings.DEFAULT_REJECT_MESSAGES,
                simpleView = p[SIMPLE_VIEW] ?: false,
                contactAccountFilter = p[ACCOUNT_FILTER] ?: "ALL",
                sortOrder = p[SORT_ORDER]?.let { s -> ContactSortOrder.entries.firstOrNull { it.name == s } } ?: ContactSortOrder.FIRST_NAME,
                nameFormat = p[NAME_FORMAT]?.let { s -> ContactNameFormat.entries.firstOrNull { it.name == s } } ?: ContactNameFormat.FIRST_LAST,
                defaultContactAccountName = p[DEF_ACC_NAME],
                defaultContactAccountType = p[DEF_ACC_TYPE],
                favouriteOrder = decodeLongs(p[FAV_ORDER]),
                myCard = decodeMyCard(p[MY_CARD]),
                callerNotes = decodeNotes(p[CALLER_NOTES]),
                recentlyDeleted = decodeDeleted(p[RECENT_DELETED]),
                hiddenContactKeys = p[HIDDEN_KEYS].orEmpty(),
                vaultPinHash = p[VAULT_PIN_HASH],
                vaultRecoveryQuestion = p[VAULT_REC_Q].orEmpty(),
                vaultRecoveryAnswerHash = p[VAULT_REC_A_HASH],
            )
        }

    suspend fun current(): RecordingSettings = settings.first()

    suspend fun setAutoRecord(value: Boolean) = store.edit { it[AUTO] = value }.let { }
    suspend fun setTheme(mode: ThemeMode) = store.edit { it[THEME] = mode.name }.let { }
    suspend fun setDefaultSim(slot: Int) = store.edit { it[DEFAULT_SIM] = slot }.let { }
    suspend fun setMode(mode: StorageMode) = store.edit { it[MODE] = mode.name }.let { }
    suspend fun setSdTree(uri: String?) = store.edit { p -> if (uri == null) p.remove(SD_TREE) else p[SD_TREE] = uri }.let { }

    suspend fun setMergeCallLog(mode: MergeCallLogMode) = store.edit { it[MERGE_LOG] = mode.name }.let { }
    suspend fun setCallNotifMode(mode: CallNotifMode) = store.edit { it[NOTIF_MODE] = mode.name }.let { }
    suspend fun setEscalatingRingtone(value: Boolean) = store.edit { it[ESCALATING] = value }.let { }
    suspend fun setAutoAnswerSec(sec: Int) = store.edit { it[AUTO_ANSWER] = sec }.let { }
    suspend fun setPowerButtonEndsCall(value: Boolean) = store.edit { it[POWER_ENDS] = value }.let { }
    suspend fun setDialpadTones(value: Boolean) = store.edit { it[TONES] = value }.let { }
    suspend fun setVibrateOnKeypress(value: Boolean) = store.edit { it[VIBRATE] = value }.let { }
    suspend fun setVibrateOnCallEnd(value: Boolean) = store.edit { it[VIBRATE_END] = value }.let { }

    suspend fun setSimpleView(value: Boolean) = store.edit { it[SIMPLE_VIEW] = value }.let { }
    suspend fun setContactAccountFilter(filter: String) = store.edit { it[ACCOUNT_FILTER] = filter }.let { }
    suspend fun setSortOrder(order: ContactSortOrder) = store.edit { it[SORT_ORDER] = order.name }.let { }
    suspend fun setNameFormat(format: ContactNameFormat) = store.edit { it[NAME_FORMAT] = format.name }.let { }

    suspend fun setDefaultContactAccount(name: String?, type: String?) = store.edit { p ->
        if (name == null) p.remove(DEF_ACC_NAME) else p[DEF_ACC_NAME] = name
        if (type == null) p.remove(DEF_ACC_TYPE) else p[DEF_ACC_TYPE] = type
    }.let { }

    suspend fun setFavouriteOrder(ids: List<Long>) = store.edit { p ->
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        p[FAV_ORDER] = arr.toString()
    }.let { }

    suspend fun setSpeedDial(digit: Int, raw: String?): Boolean {
        if (digit !in 2..9) return false
        val valid = if (raw.isNullOrBlank()) null else ContactNumber.dialable(raw) ?: return false
        store.edit { p ->
            val map = decodeSpeedDials(p[SPEED_DIALS]).toMutableMap()
            if (valid == null) map.remove(digit) else map[digit] = valid
            val obj = JSONObject()
            map.forEach { (k, v) -> obj.put(k.toString(), v) }
            p[SPEED_DIALS] = obj.toString()
        }
        return true
    }

    suspend fun setQuickRejectMessages(msgs: List<String>) = store.edit { p ->
        val arr = JSONArray()
        msgs.filter { it.isNotBlank() }.forEach { arr.put(it.trim()) }
        p[REJECT_SMS] = arr.toString()
    }.let { }

    suspend fun setMyCard(card: MyCardData) = store.edit { p ->
        val phonesList = card.phones.filter { it.raw.isNotBlank() }.ifEmpty {
            listOfNotNull(
                card.phonePrimary.takeIf { it.isNotBlank() }?.let { ContactPhone(it, ContactNumber.dialable(it), "Mobile") },
                card.phoneSecondary.takeIf { it.isNotBlank() }?.let { ContactPhone(it, ContactNumber.dialable(it), "Work") },
            )
        }
        val emailsList = card.emails.filter { it.address.isNotBlank() }.ifEmpty {
            listOfNotNull(
                card.emailPrimary.takeIf { it.isNotBlank() }?.let { ContactEmail(it, "Home") },
                card.emailSecondary.takeIf { it.isNotBlank() }?.let { ContactEmail(it, "Work") },
            )
        }
        val addrList = card.addresses.filter { it.value.isNotBlank() }.ifEmpty {
            listOfNotNull(card.address.takeIf { it.isNotBlank() }?.let { ContactLabeledValue(it, "Home") })
        }
        val webList = card.websites.filter { it.isNotBlank() }.ifEmpty {
            listOfNotNull(card.website.takeIf { it.isNotBlank() })
        }
        val obj = JSONObject().apply {
            put("name", card.name.ifBlank { "My card" })
            put("p1", phonesList.getOrNull(0)?.raw.orEmpty())
            put("p2", phonesList.getOrNull(1)?.raw.orEmpty())
            put("e1", emailsList.getOrNull(0)?.address.orEmpty())
            put("e2", emailsList.getOrNull(1)?.address.orEmpty())
            put("org", card.organization)
            put("addr", addrList.firstOrNull()?.value.orEmpty())
            put("web", webList.firstOrNull().orEmpty())
            put("note", card.note)
            put("prefix", card.prefix)
            put("first", card.firstName)
            put("middle", card.middleName)
            put("last", card.lastName)
            put("suffix", card.suffix)
            put("phF", card.phoneticFirst)
            put("phM", card.phoneticMiddle)
            put("phL", card.phoneticLast)
            put("title", card.title)
            put("im", card.im)
            put("imLbl", card.imLabel)
            put("nick", card.nickname)
            if (card.ringtoneUri != null) put("ring", card.ringtoneUri)
            put("phonesArr", JSONArray().apply {
                phonesList.forEach { ph ->
                    put(JSONObject().apply { put("v", ph.raw); put("l", ph.label); put("t", ph.type) })
                }
            })
            put("emailsArr", JSONArray().apply {
                emailsList.forEach { em ->
                    put(JSONObject().apply { put("v", em.address); put("l", em.label); put("t", em.type) })
                }
            })
            put("addrsArr", JSONArray().apply {
                addrList.forEach { a -> put(JSONObject().apply { put("v", a.value); put("l", a.label) }) }
            })
            put("websArr", JSONArray().apply { webList.forEach { put(it) } })
            put("sipsArr", JSONArray().apply { card.internetCalls.filter { it.isNotBlank() }.forEach { put(it) } })
            put("datesArr", JSONArray().apply {
                card.dates.filter { it.value.isNotBlank() }.forEach { d ->
                    put(JSONObject().apply { put("v", d.value); put("l", d.label) })
                }
            })
            put("relsArr", JSONArray().apply {
                card.relationships.filter { it.value.isNotBlank() }.forEach { r ->
                    put(JSONObject().apply { put("v", r.value); put("l", r.label) })
                }
            })
        }
        p[MY_CARD] = obj.toString()
    }.let { }

    suspend fun setCallerNote(key: String, note: String) = store.edit { p ->
        val map = decodeNotes(p[CALLER_NOTES]).toMutableMap()
        if (note.isBlank()) map.remove(key) else map[key] = note.trim()
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        p[CALLER_NOTES] = obj.toString()
    }.let { }

    suspend fun setHiddenKey(key: String, hidden: Boolean) = store.edit { p ->
        val cur = p[HIDDEN_KEYS].orEmpty()
        p[HIDDEN_KEYS] = if (hidden) cur + key else cur - key
    }.let { }

    suspend fun setVaultCredentials(pin: String, question: String, answer: String) = store.edit { p ->
        p[VAULT_PIN_HASH] = RecordingSettings.hashSecret(pin)
        if (question.isNotBlank() && answer.isNotBlank()) {
            p[VAULT_REC_Q] = question.trim()
            p[VAULT_REC_A_HASH] = RecordingSettings.hashSecret(answer)
        }
    }.let { }

    suspend fun resetVaultPinOnly(newPin: String) = store.edit { p ->
        p[VAULT_PIN_HASH] = RecordingSettings.hashSecret(newPin)
    }.let { }

    suspend fun clearVaultLock() = store.edit { p ->
        p.remove(VAULT_PIN_HASH)
        p.remove(VAULT_REC_Q)
        p.remove(VAULT_REC_A_HASH)
        p.remove(HIDDEN_KEYS)
    }.let { }

    suspend fun addRecentlyDeleted(record: DeletedContactRecord) = store.edit { p ->
        val cutoff = System.currentTimeMillis() - 30L * 24L * 3600L * 1000L
        val list = (listOf(record) + decodeDeleted(p[RECENT_DELETED])).filter { it.deletedAtMs >= cutoff }.take(50)
        p[RECENT_DELETED] = encodeDeleted(list)
    }.let { }

    suspend fun removeRecentlyDeleted(id: Long) = store.edit { p ->
        p[RECENT_DELETED] = encodeDeleted(decodeDeleted(p[RECENT_DELETED]).filterNot { it.id == id })
    }.let { }

    suspend fun clearRecentlyDeleted() = store.edit { it.remove(RECENT_DELETED) }.let { }

    private fun decodeSpeedDials(raw: String?): Map<Int, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                for (d in 2..9) {
                    val v = obj.optString(d.toString())
                    if (v.isNotBlank()) put(d, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun decodeStrings(raw: String?): List<String>? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getString(it) }.filter { it.isNotBlank() }
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun decodeLongs(raw: String?): List<Long> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getLong(it) }
        }.getOrDefault(emptyList())
    }

    private fun decodeMyCard(raw: String?): MyCardData {
        if (raw.isNullOrBlank()) return MyCardData()
        return runCatching {
            val o = JSONObject(raw)
            val p1 = o.optString("p1")
            val p2 = o.optString("p2")
            val e1 = o.optString("e1")
            val e2 = o.optString("e2")
            val addrLegacy = o.optString("addr")
            val webLegacy = o.optString("web")

            val phonesArr = o.optJSONArray("phonesArr")?.let { arr ->
                List(arr.length()) { i ->
                    val po = arr.getJSONObject(i)
                    val v = po.optString("v")
                    ContactPhone(v, ContactNumber.dialable(v), po.optString("l", "Mobile"), po.optInt("t", 2))
                }.filter { it.raw.isNotBlank() }
            }?.takeIf { it.isNotEmpty() } ?: listOfNotNull(
                p1.takeIf { it.isNotBlank() }?.let { ContactPhone(it, ContactNumber.dialable(it), "Mobile") },
                p2.takeIf { it.isNotBlank() }?.let { ContactPhone(it, ContactNumber.dialable(it), "Work") },
            )

            val emailsArr = o.optJSONArray("emailsArr")?.let { arr ->
                List(arr.length()) { i ->
                    val eo = arr.getJSONObject(i)
                    ContactEmail(eo.optString("v"), eo.optString("l", "Home"), eo.optInt("t", 1))
                }.filter { it.address.isNotBlank() }
            }?.takeIf { it.isNotEmpty() } ?: listOfNotNull(
                e1.takeIf { it.isNotBlank() }?.let { ContactEmail(it, "Home") },
                e2.takeIf { it.isNotBlank() }?.let { ContactEmail(it, "Work") },
            )

            val addrsArr = o.optJSONArray("addrsArr")?.let { arr ->
                List(arr.length()) { i ->
                    val ao = arr.getJSONObject(i)
                    ContactLabeledValue(ao.optString("v"), ao.optString("l", "Home"))
                }.filter { it.value.isNotBlank() }
            }?.takeIf { it.isNotEmpty() } ?: listOfNotNull(
                addrLegacy.takeIf { it.isNotBlank() }?.let { ContactLabeledValue(it, "Home") }
            )

            val websArr = o.optJSONArray("websArr")?.let { arr ->
                List(arr.length()) { arr.getString(it) }.filter { it.isNotBlank() }
            }?.takeIf { it.isNotEmpty() } ?: listOfNotNull(webLegacy.takeIf { it.isNotBlank() })

            val sipsArr = o.optJSONArray("sipsArr")?.let { arr ->
                List(arr.length()) { arr.getString(it) }.filter { it.isNotBlank() }
            }.orEmpty()

            val datesArr = o.optJSONArray("datesArr")?.let { arr ->
                List(arr.length()) { i ->
                    val doj = arr.getJSONObject(i)
                    ContactLabeledValue(doj.optString("v"), doj.optString("l", "Birthday"))
                }.filter { it.value.isNotBlank() }
            }.orEmpty()

            val relsArr = o.optJSONArray("relsArr")?.let { arr ->
                List(arr.length()) { i ->
                    val ro = arr.getJSONObject(i)
                    ContactLabeledValue(ro.optString("v"), ro.optString("l", "Assistant"))
                }.filter { it.value.isNotBlank() }
            }.orEmpty()

            MyCardData(
                name = o.optString("name", "My card").ifBlank { "My card" },
                phonePrimary = phonesArr.getOrNull(0)?.raw ?: p1,
                phoneSecondary = phonesArr.getOrNull(1)?.raw ?: p2,
                emailPrimary = emailsArr.getOrNull(0)?.address ?: e1,
                emailSecondary = emailsArr.getOrNull(1)?.address ?: e2,
                organization = o.optString("org"),
                address = addrsArr.firstOrNull()?.value ?: addrLegacy,
                website = websArr.firstOrNull() ?: webLegacy,
                note = o.optString("note"),
                prefix = o.optString("prefix"),
                firstName = o.optString("first"),
                middleName = o.optString("middle"),
                lastName = o.optString("last"),
                suffix = o.optString("suffix"),
                phoneticFirst = o.optString("phF"),
                phoneticMiddle = o.optString("phM"),
                phoneticLast = o.optString("phL"),
                title = o.optString("title"),
                phones = phonesArr,
                emails = emailsArr,
                im = o.optString("im"),
                imLabel = o.optString("imLbl", "AIM"),
                addresses = addrsArr,
                nickname = o.optString("nick"),
                websites = websArr,
                internetCalls = sipsArr,
                dates = datesArr,
                relationships = relsArr,
                ringtoneUri = o.optString("ring").takeIf { it.isNotBlank() },
            )
        }.getOrDefault(MyCardData())
    }

    private fun decodeNotes(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val o = JSONObject(raw)
            buildMap { o.keys().forEach { k -> put(k, o.optString(k)) } }
        }.getOrDefault(emptyMap())
    }

    private fun decodeDeleted(raw: String?): List<DeletedContactRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val pArr = o.optJSONArray("phones") ?: JSONArray()
                DeletedContactRecord(
                    id = o.getLong("id"),
                    name = o.optString("name", "Unknown"),
                    phones = List(pArr.length()) { pArr.getString(it) },
                    deletedAtMs = o.optLong("ts", System.currentTimeMillis()),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeDeleted(list: List<DeletedContactRecord>): String {
        val arr = JSONArray()
        list.forEach { r ->
            val pArr = JSONArray()
            r.phones.forEach { pArr.put(it) }
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("name", r.name)
                put("phones", pArr)
                put("ts", r.deletedAtMs)
            })
        }
        return arr.toString()
    }

    private companion object {
        val THEME = stringPreferencesKey("theme_mode")
        val DEFAULT_SIM = intPreferencesKey("default_sim_slot")
        val AUTO = booleanPreferencesKey("auto_record")
        val MODE = stringPreferencesKey("storage_mode")
        val SD_TREE = stringPreferencesKey("sd_tree_uri")
        val MERGE_LOG = stringPreferencesKey("merge_call_log")
        val NOTIF_MODE = stringPreferencesKey("call_notif_mode")
        val ESCALATING = booleanPreferencesKey("escalating_ringtone")
        val AUTO_ANSWER = intPreferencesKey("auto_answer_sec")
        val POWER_ENDS = booleanPreferencesKey("power_ends_call")
        val TONES = booleanPreferencesKey("dialpad_tones")
        val VIBRATE = booleanPreferencesKey("vibrate_keypress")
        val VIBRATE_END = booleanPreferencesKey("vibrate_call_end")
        val SPEED_DIALS = stringPreferencesKey("speed_dials")
        val REJECT_SMS = stringPreferencesKey("quick_reject_sms")
        val SIMPLE_VIEW = booleanPreferencesKey("simple_view")
        val ACCOUNT_FILTER = stringPreferencesKey("contact_account_filter")
        val SORT_ORDER = stringPreferencesKey("contact_sort_order")
        val NAME_FORMAT = stringPreferencesKey("contact_name_format")
        val DEF_ACC_NAME = stringPreferencesKey("default_acc_name")
        val DEF_ACC_TYPE = stringPreferencesKey("default_acc_type")
        val FAV_ORDER = stringPreferencesKey("favourite_order")
        val MY_CARD = stringPreferencesKey("my_card_json")
        val CALLER_NOTES = stringPreferencesKey("caller_notes_json")
        val RECENT_DELETED = stringPreferencesKey("recently_deleted_json")
        val HIDDEN_KEYS = stringSetPreferencesKey("hidden_contact_keys")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_REC_Q = stringPreferencesKey("vault_rec_q")
        val VAULT_REC_A_HASH = stringPreferencesKey("vault_rec_a_hash")
    }
}
