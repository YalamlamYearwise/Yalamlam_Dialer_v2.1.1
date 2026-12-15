package com.example.securedialer.contacts

import android.Manifest
import android.accounts.AccountManager
import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.GroupMembership
import android.provider.ContactsContract.CommonDataKinds.Im
import android.provider.ContactsContract.CommonDataKinds.Nickname
import android.provider.ContactsContract.CommonDataKinds.Note
import android.provider.ContactsContract.CommonDataKinds.Organization
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.Photo
import android.provider.ContactsContract.CommonDataKinds.Relation
import android.provider.ContactsContract.CommonDataKinds.SipAddress
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import android.provider.ContactsContract.CommonDataKinds.Website
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import com.example.securedialer.calllog.callKey
import com.example.securedialer.permissions.PermissionHandler
import com.example.securedialer.sim.SimRepository
import com.example.securedialer.util.BdNumberUtils

class ContactsRepository(context: Context) {

    private val appContext = context.applicationContext

    fun load(): List<Contact>? {
        if (!PermissionHandler.isGranted(appContext, Manifest.permission.READ_CONTACTS)) return null
        return try {
            loadInternal()
        } catch (_: SecurityException) {
            null
        }
    }

    private fun loadInternal(): List<Contact> {
        val resolver = appContext.contentResolver
        val phonesByContact = HashMap<Long, MutableList<ContactPhone>>()
        resolver.query(
            Phone.CONTENT_URI,
            arrayOf(Phone.CONTACT_ID, Phone.NUMBER, Phone.TYPE, Phone.LABEL),
            null, null, "${Phone.IS_PRIMARY} DESC",
        )?.use { c ->
            val idI = c.getColumnIndexOrThrow(Phone.CONTACT_ID)
            val numI = c.getColumnIndexOrThrow(Phone.NUMBER)
            val typeI = c.getColumnIndexOrThrow(Phone.TYPE)
            val labelI = c.getColumnIndexOrThrow(Phone.LABEL)
            while (c.moveToNext()) {
                val raw = c.getString(numI) ?: continue
                val type = c.getInt(typeI)
                val label = Phone.getTypeLabel(appContext.resources, type, c.getString(labelI)).toString()
                phonesByContact.getOrPut(c.getLong(idI)) { ArrayList() }
                    .add(ContactPhone(raw = raw, dialable = ContactNumber.dialable(raw), label = label, type = type, formatted = BdNumberUtils.formatDisplay(raw)))
            }
        }

        val orgByContact = HashMap<Long, Pair<String, String>>()
        runCatching {
            resolver.query(
                Data.CONTENT_URI,
                arrayOf(Data.CONTACT_ID, Organization.COMPANY, Organization.TITLE),
                "${Data.MIMETYPE}=?",
                arrayOf(Organization.CONTENT_ITEM_TYPE),
                null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val cid = c.getLong(0)
                    val comp = c.getString(1).orEmpty().trim()
                    val ttl = c.getString(2).orEmpty().trim()
                    if (cid !in orgByContact && (comp.isNotEmpty() || ttl.isNotEmpty())) {
                        orgByContact[cid] = comp to ttl
                    }
                }
            }
        }

        val accountByContact = HashMap<Long, Pair<String?, String?>>()
        runCatching {
            resolver.query(
                RawContacts.CONTENT_URI,
                arrayOf(RawContacts.CONTACT_ID, RawContacts.ACCOUNT_NAME, RawContacts.ACCOUNT_TYPE),
                "${RawContacts.DELETED}=0",
                null, null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val cid = c.getLong(0)
                    if (cid !in accountByContact) {
                        accountByContact[cid] = c.getString(1) to c.getString(2)
                    }
                }
            }
        }

        val out = ArrayList<Contact>()
        resolver.query(
            Contacts.CONTENT_URI,
            arrayOf(
                Contacts._ID,
                Contacts.LOOKUP_KEY,
                Contacts.DISPLAY_NAME_PRIMARY,
                Contacts.DISPLAY_NAME_ALTERNATIVE,
                Contacts.STARRED,
                Contacts.TIMES_CONTACTED,
                Contacts.PHOTO_THUMBNAIL_URI,
            ),
            null, null, "${Contacts.SORT_KEY_PRIMARY} ASC",
        )?.use { c ->
            val idI = c.getColumnIndexOrThrow(Contacts._ID)
            val keyI = c.getColumnIndexOrThrow(Contacts.LOOKUP_KEY)
            val nameI = c.getColumnIndexOrThrow(Contacts.DISPLAY_NAME_PRIMARY)
            val altI = c.getColumnIndexOrThrow(Contacts.DISPLAY_NAME_ALTERNATIVE)
            val starI = c.getColumnIndexOrThrow(Contacts.STARRED)
            val timesI = c.getColumnIndexOrThrow(Contacts.TIMES_CONTACTED)
            val photoI = c.getColumnIndexOrThrow(Contacts.PHOTO_THUMBNAIL_URI)
            while (c.moveToNext()) {
                val id = c.getLong(idI)
                val key = c.getString(keyI) ?: continue
                val phones = phonesByContact[id].orEmpty().distinctBy { it.dialable ?: it.raw }
                val displayName = c.getString(nameI).orEmpty().ifBlank { phones.firstOrNull()?.raw ?: "Unknown" }
                val altName = c.getString(altI).orEmpty().ifBlank { displayName }
                val acc = accountByContact[id]
                val org = orgByContact[id]
                out.add(
                    Contact(
                        id = id,
                        lookupKey = key,
                        name = displayName,
                        sortKeyLast = altName,
                        organization = org?.first.orEmpty(),
                        title = org?.second.orEmpty(),
                        starred = c.getInt(starI) == 1,
                        timesContacted = c.getInt(timesI),
                        photoUri = c.getString(photoI),
                        accountName = acc?.first,
                        accountType = acc?.second,
                        phones = phones,
                    )
                )
            }
        }
        return out
    }

    /** Discovers Phone, SIM 1/2, Google accounts, AND messaging/sync accounts (WhatsApp, imo, Telegram, Messenger). */
    fun loadAccounts(): List<ContactAccount> {
        val accounts = LinkedHashMap<String, ContactAccount>()
        accounts["local"] = ContactAccount(null, null, "Phone (phone contacts)", isDefaultEligible = true)

        val sims = SimRepository(appContext).getActiveSims()
        if (sims.isEmpty()) {
            accounts["sim1"] = ContactAccount("SIM 1", "sim", "SIM 1 (SIM contacts)", isDefaultEligible = true)
            accounts["sim2"] = ContactAccount("SIM 2", "sim", "SIM 2 (SIM contacts)", isDefaultEligible = true)
        } else {
            sims.forEach { s ->
                val simName = "SIM ${s.slotIndex + 1}"
                accounts["sim_${s.slotIndex}"] = ContactAccount(simName, "sim", "$simName (${s.carrierName})", isDefaultEligible = true)
            }
        }

        fun addAccount(accName: String?, accType: String?) {
            if (accName.isNullOrBlank() && accType.isNullOrBlank()) return
            val safeType = accType.orEmpty()
            val safeName = accName.orEmpty()
            val key = "$safeType::$safeName"
            if (key in accounts) return
            val isGoogle = safeType.contains("google", ignoreCase = true)
            val label = when {
                isGoogle -> "Google \u00B7 $safeName"
                safeName.isNotBlank() && !safeName.equals(friendlyType(safeType), true) -> "${friendlyType(safeType)} \u00B7 $safeName"
                else -> friendlyType(safeType).ifBlank { safeName }
            }
            accounts[key] = ContactAccount(accName, accType, label, isDefaultEligible = isGoogle)
        }

        if (PermissionHandler.isGranted(appContext, Manifest.permission.READ_CONTACTS)) {
            runCatching {
                appContext.contentResolver.query(
                    RawContacts.CONTENT_URI,
                    arrayOf(RawContacts.ACCOUNT_NAME, RawContacts.ACCOUNT_TYPE),
                    "${RawContacts.DELETED}=0",
                    null, null,
                )?.use { c ->
                    while (c.moveToNext()) addAccount(c.getString(0), c.getString(1))
                }
            }
        }

        runCatching {
            AccountManager.get(appContext).accounts.forEach { acc ->
                addAccount(acc.name, acc.type)
            }
        }

        runCatching {
            val pm = appContext.packageManager
            ContentResolver.getSyncAdapterTypes()
                .filter { it.authority == ContactsContract.AUTHORITY }
                .forEach { adapter ->
                    val alreadyHasType = accounts.values.any { it.type.equals(adapter.accountType, ignoreCase = true) }
                    if (!alreadyHasType) {
                        val name = friendlyType(adapter.accountType)
                        if (name.isNotBlank() && pm != null) {
                            addAccount(name, adapter.accountType)
                        }
                    }
                }
        }

        return accounts.values.toList()
    }

    private fun friendlyType(type: String): String = when {
        type.contains("google", true) -> "Google"
        type.contains("whatsapp", true) -> "WhatsApp"
        type.contains("imo", true) -> "imo"
        type.contains("telegram", true) -> "Telegram"
        type.contains("facebook.orca", true) -> "Messenger"
        type.contains("viber", true) -> "Viber"
        else -> type.substringAfterLast('.').replaceFirstChar { it.uppercaseChar() }
    }

    fun loadDraft(contactId: Long): ContactDetailsDraft? {
        if (!PermissionHandler.isGranted(appContext, Manifest.permission.READ_CONTACTS)) return null
        val resolver = appContext.contentResolver
        var rawId: Long? = null
        var accName: String? = null
        var accType: String? = null
        resolver.query(
            RawContacts.CONTENT_URI,
            arrayOf(RawContacts._ID, RawContacts.ACCOUNT_NAME, RawContacts.ACCOUNT_TYPE),
            "${RawContacts.CONTACT_ID}=? AND ${RawContacts.DELETED}=0",
            arrayOf(contactId.toString()),
            null,
        )?.use { c ->
            if (c.moveToFirst()) {
                rawId = c.getLong(0)
                accName = c.getString(1)
                accType = c.getString(2)
            }
        }
        if (rawId == null) return null

        val customRingtone = runCatching {
            resolver.query(
                ContentUris.withAppendedId(Contacts.CONTENT_URI, contactId),
                arrayOf(Contacts.CUSTOM_RINGTONE),
                null, null, null,
            )?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull()

        var display = ""
        var prefix = ""
        var first = ""
        var middle = ""
        var last = ""
        var suffix = ""
        var phonetic = ""
        var phoneticMid = ""
        var phoneticLast = ""
        var org = ""
        var title = ""
        var im = ""
        var imLabel = "AIM"
        var nickname = ""
        var note = ""
        var groupId: Long? = null
        val phones = ArrayList<ContactPhone>()
        val emails = ArrayList<ContactEmail>()
        val addresses = ArrayList<ContactLabeledValue>()
        val websites = ArrayList<String>()
        val internetCalls = ArrayList<String>()
        val dates = ArrayList<ContactLabeledValue>()
        val relationships = ArrayList<ContactLabeledValue>()

        resolver.query(Data.CONTENT_URI, null, "${Data.RAW_CONTACT_ID}=?", arrayOf(rawId.toString()), null)?.use { c ->
            val mimeI = c.getColumnIndexOrThrow(Data.MIMETYPE)
            while (c.moveToNext()) {
                when (c.getString(mimeI)) {
                    StructuredName.CONTENT_ITEM_TYPE -> {
                        display = c.getString(c.getColumnIndexOrThrow(StructuredName.DISPLAY_NAME)).orEmpty()
                        prefix = c.getString(c.getColumnIndexOrThrow(StructuredName.PREFIX)).orEmpty()
                        first = c.getString(c.getColumnIndexOrThrow(StructuredName.GIVEN_NAME)).orEmpty()
                        middle = c.getString(c.getColumnIndexOrThrow(StructuredName.MIDDLE_NAME)).orEmpty()
                        last = c.getString(c.getColumnIndexOrThrow(StructuredName.FAMILY_NAME)).orEmpty()
                        suffix = c.getString(c.getColumnIndexOrThrow(StructuredName.SUFFIX)).orEmpty()
                        phonetic = c.getString(c.getColumnIndexOrThrow(StructuredName.PHONETIC_GIVEN_NAME)).orEmpty()
                        phoneticMid = c.getString(c.getColumnIndexOrThrow(StructuredName.PHONETIC_MIDDLE_NAME)).orEmpty()
                        phoneticLast = c.getString(c.getColumnIndexOrThrow(StructuredName.PHONETIC_FAMILY_NAME)).orEmpty()
                    }
                    Phone.CONTENT_ITEM_TYPE -> {
                        val raw = c.getString(c.getColumnIndexOrThrow(Phone.NUMBER)).orEmpty()
                        val type = c.getInt(c.getColumnIndexOrThrow(Phone.TYPE))
                        val label = Phone.getTypeLabel(appContext.resources, type, c.getString(c.getColumnIndexOrThrow(Phone.LABEL))).toString()
                        phones += ContactPhone(raw, ContactNumber.dialable(raw), label, type)
                    }
                    Email.CONTENT_ITEM_TYPE -> {
                        val addr = c.getString(c.getColumnIndexOrThrow(Email.ADDRESS)).orEmpty()
                        val type = c.getInt(c.getColumnIndexOrThrow(Email.TYPE))
                        val label = Email.getTypeLabel(appContext.resources, type, c.getString(c.getColumnIndexOrThrow(Email.LABEL))).toString()
                        if (addr.isNotBlank()) emails += ContactEmail(addr, label, type)
                    }
                    Organization.CONTENT_ITEM_TYPE -> {
                        org = c.getString(c.getColumnIndexOrThrow(Organization.COMPANY)).orEmpty()
                        title = c.getString(c.getColumnIndexOrThrow(Organization.TITLE)).orEmpty()
                    }
                    Im.CONTENT_ITEM_TYPE -> {
                        im = c.getString(c.getColumnIndexOrThrow(Im.DATA)).orEmpty()
                        val proto = c.getInt(c.getColumnIndexOrThrow(Im.PROTOCOL))
                        imLabel = Im.getProtocolLabel(appContext.resources, proto, c.getString(c.getColumnIndexOrThrow(Im.CUSTOM_PROTOCOL))).toString()
                    }
                    StructuredPostal.CONTENT_ITEM_TYPE -> {
                        val adr = c.getString(c.getColumnIndexOrThrow(StructuredPostal.FORMATTED_ADDRESS)).orEmpty()
                        val type = c.getInt(c.getColumnIndexOrThrow(StructuredPostal.TYPE))
                        val label = StructuredPostal.getTypeLabel(appContext.resources, type, c.getString(c.getColumnIndexOrThrow(StructuredPostal.LABEL))).toString()
                        if (adr.isNotBlank()) addresses += ContactLabeledValue(adr, label, type)
                    }
                    Website.CONTENT_ITEM_TYPE -> {
                        val u = c.getString(c.getColumnIndexOrThrow(Website.URL)).orEmpty()
                        if (u.isNotBlank()) websites += u
                    }
                    SipAddress.CONTENT_ITEM_TYPE -> {
                        val sip = c.getString(c.getColumnIndexOrThrow(SipAddress.SIP_ADDRESS)).orEmpty()
                        if (sip.isNotBlank()) internetCalls += sip
                    }
                    Event.CONTENT_ITEM_TYPE -> {
                        val dt = c.getString(c.getColumnIndexOrThrow(Event.START_DATE)).orEmpty()
                        val type = c.getInt(c.getColumnIndexOrThrow(Event.TYPE))
                        val customLbl = c.getString(c.getColumnIndexOrThrow(Event.LABEL)).orEmpty()
                        val label = when (type) {
                            Event.TYPE_BIRTHDAY -> "Birthday"
                            Event.TYPE_ANNIVERSARY -> "Anniversary"
                            Event.TYPE_OTHER -> "Important date"
                            Event.TYPE_CUSTOM -> customLbl.ifBlank { "Custom" }
                            else -> "Birthday"
                        }
                        if (dt.isNotBlank()) dates += ContactLabeledValue(dt, label, type)
                    }
                    Relation.CONTENT_ITEM_TYPE -> {
                        val rel = c.getString(c.getColumnIndexOrThrow(Relation.NAME)).orEmpty()
                        val type = c.getInt(c.getColumnIndexOrThrow(Relation.TYPE))
                        val label = Relation.getTypeLabel(appContext.resources, type, c.getString(c.getColumnIndexOrThrow(Relation.LABEL))).toString()
                        if (rel.isNotBlank()) relationships += ContactLabeledValue(rel, label, type)
                    }
                    Nickname.CONTENT_ITEM_TYPE -> nickname = c.getString(c.getColumnIndexOrThrow(Nickname.NAME)).orEmpty()
                    Note.CONTENT_ITEM_TYPE -> note = c.getString(c.getColumnIndexOrThrow(Note.NOTE)).orEmpty()
                    GroupMembership.CONTENT_ITEM_TYPE -> groupId = c.getLong(c.getColumnIndexOrThrow(GroupMembership.GROUP_ROW_ID))
                }
            }
        }

        return ContactDetailsDraft(
            contactId = contactId,
            rawContactId = rawId,
            accountName = accName,
            accountType = accType,
            displayName = display,
            prefix = prefix,
            firstName = first,
            middleName = middle,
            lastName = last,
            suffix = suffix,
            phoneticName = phonetic,
            phoneticMiddle = phoneticMid,
            phoneticLast = phoneticLast,
            organization = org,
            title = title,
            phones = if (phones.isEmpty()) listOf(ContactPhone("", null, "Mobile")) else phones,
            emails = emails,
            im = im,
            imLabel = imLabel,
            address = addresses.firstOrNull()?.value.orEmpty(),
            addressLabel = addresses.firstOrNull()?.label ?: "Home",
            addresses = addresses,
            website = websites.firstOrNull().orEmpty(),
            websites = websites,
            internetCall = internetCalls.firstOrNull().orEmpty(),
            internetCalls = internetCalls,
            birthday = dates.firstOrNull()?.value.orEmpty(),
            dateLabel = dates.firstOrNull()?.label ?: "Birthday",
            dates = dates,
            relationship = relationships.firstOrNull()?.value.orEmpty(),
            relationshipLabel = relationships.firstOrNull()?.label ?: "Assistant",
            relationships = relationships,
            nickname = nickname,
            note = note,
            groupId = groupId,
            ringtoneUri = customRingtone,
        )
    }

    fun saveContact(draft: ContactDetailsDraft): Boolean {
        if (!PermissionHandler.isGranted(appContext, Manifest.permission.WRITE_CONTACTS)) return false
        val ops = ArrayList<ContentProviderOperation>()
        val rawId = draft.rawContactId
        val accType = if (draft.accountType == "sim") null else draft.accountType
        val accName = if (draft.accountType == "sim") null else draft.accountName

        if (rawId == null) {
            ops += ContentProviderOperation.newInsert(RawContacts.CONTENT_URI)
                .withValue(RawContacts.ACCOUNT_TYPE, accType)
                .withValue(RawContacts.ACCOUNT_NAME, accName)
                .build()
        } else {
            ops += ContentProviderOperation.newDelete(Data.CONTENT_URI)
                .withSelection(
                    "${Data.RAW_CONTACT_ID}=? AND ${Data.MIMETYPE} IN (?,?,?,?,?,?,?,?,?,?,?,?)",
                    arrayOf(
                        rawId.toString(),
                        StructuredName.CONTENT_ITEM_TYPE,
                        Phone.CONTENT_ITEM_TYPE,
                        Email.CONTENT_ITEM_TYPE,
                        Organization.CONTENT_ITEM_TYPE,
                        Im.CONTENT_ITEM_TYPE,
                        StructuredPostal.CONTENT_ITEM_TYPE,
                        Website.CONTENT_ITEM_TYPE,
                        SipAddress.CONTENT_ITEM_TYPE,
                        Event.CONTENT_ITEM_TYPE,
                        Relation.CONTENT_ITEM_TYPE,
                        Nickname.CONTENT_ITEM_TYPE,
                        Note.CONTENT_ITEM_TYPE,
                    ),
                )
                .build()
            if (draft.groupId != null) {
                ops += ContentProviderOperation.newDelete(Data.CONTENT_URI)
                    .withSelection("${Data.RAW_CONTACT_ID}=? AND ${Data.MIMETYPE}=?", arrayOf(rawId.toString(), GroupMembership.CONTENT_ITEM_TYPE))
                    .build()
            }
            if (draft.photoBytes != null) {
                ops += ContentProviderOperation.newDelete(Data.CONTENT_URI)
                    .withSelection("${Data.RAW_CONTACT_ID}=? AND ${Data.MIMETYPE}=?", arrayOf(rawId.toString(), Photo.CONTENT_ITEM_TYPE))
                    .build()
            }
        }

        fun insertDataOp(): ContentProviderOperation.Builder {
            val b = ContentProviderOperation.newInsert(Data.CONTENT_URI)
            return if (rawId == null) b.withValueBackReference(Data.RAW_CONTACT_ID, 0)
            else b.withValue(Data.RAW_CONTACT_ID, rawId)
        }

        val combinedName = listOf(draft.prefix, draft.firstName, draft.middleName, draft.lastName, draft.suffix)
            .filter { it.isNotBlank() }.joinToString(" ")
        val finalDisplayName = draft.displayName.ifBlank { combinedName }

        if (finalDisplayName.isNotBlank() || draft.phoneticName.isNotBlank() || draft.phoneticMiddle.isNotBlank() || draft.phoneticLast.isNotBlank()) {
            ops += insertDataOp()
                .withValue(Data.MIMETYPE, StructuredName.CONTENT_ITEM_TYPE)
                .withValue(StructuredName.DISPLAY_NAME, finalDisplayName.trim())
                .withValue(StructuredName.PREFIX, draft.prefix.trim().ifBlank { null })
                .withValue(StructuredName.GIVEN_NAME, draft.firstName.trim().ifBlank { null })
                .withValue(StructuredName.MIDDLE_NAME, draft.middleName.trim().ifBlank { null })
                .withValue(StructuredName.FAMILY_NAME, draft.lastName.trim().ifBlank { null })
                .withValue(StructuredName.SUFFIX, draft.suffix.trim().ifBlank { null })
                .withValue(StructuredName.PHONETIC_GIVEN_NAME, draft.phoneticName.trim().ifBlank { null })
                .withValue(StructuredName.PHONETIC_MIDDLE_NAME, draft.phoneticMiddle.trim().ifBlank { null })
                .withValue(StructuredName.PHONETIC_FAMILY_NAME, draft.phoneticLast.trim().ifBlank { null })
                .build()
        }

        draft.phones.filter { it.raw.isNotBlank() }.forEach { phone ->
            ops += insertDataOp()
                .withValue(Data.MIMETYPE, Phone.CONTENT_ITEM_TYPE)
                .withValue(Phone.NUMBER, phone.raw.trim())
                .withValue(Phone.TYPE, phone.type)
                .withValue(Phone.LABEL, if (phone.type == Phone.TYPE_CUSTOM) phone.label else null)
                .build()
        }

        draft.emails.filter { it.address.isNotBlank() }.forEach { email ->
            ops += insertDataOp()
                .withValue(Data.MIMETYPE, Email.CONTENT_ITEM_TYPE)
                .withValue(Email.ADDRESS, email.address.trim())
                .withValue(Email.TYPE, email.type)
                .withValue(Email.LABEL, if (email.type == Email.TYPE_CUSTOM) email.label else null)
                .build()
        }

        if (draft.organization.isNotBlank() || draft.title.isNotBlank()) {
            ops += insertDataOp()
                .withValue(Data.MIMETYPE, Organization.CONTENT_ITEM_TYPE)
                .withValue(Organization.COMPANY, draft.organization.trim())
                .withValue(Organization.TITLE, draft.title.trim())
                .withValue(Organization.TYPE, Organization.TYPE_WORK)
                .build()
        }

        if (draft.im.isNotBlank()) {
            val proto = when (draft.imLabel.lowercase()) {
                "aim" -> Im.PROTOCOL_AIM
                "windows live" -> Im.PROTOCOL_MSN
                "yahoo" -> Im.PROTOCOL_YAHOO
                "skype" -> Im.PROTOCOL_SKYPE
                "qq" -> Im.PROTOCOL_QQ
                "hangouts" -> Im.PROTOCOL_GOOGLE_TALK
                "icq" -> Im.PROTOCOL_ICQ
                "jabber" -> Im.PROTOCOL_JABBER
                else -> Im.PROTOCOL_CUSTOM
            }
            ops += insertDataOp()
                .withValue(Data.MIMETYPE, Im.CONTENT_ITEM_TYPE)
                .withValue(Im.DATA, draft.im.trim())
                .withValue(Im.PROTOCOL, proto)
                .withValue(Im.CUSTOM_PROTOCOL, if (proto == Im.PROTOCOL_CUSTOM) draft.imLabel else null)
                .build()
        }

        val addrList = draft.addresses.filter { it.value.isNotBlank() }
            .ifEmpty { listOfNotNull(draft.address.takeIf { it.isNotBlank() }?.let { ContactLabeledValue(it, draft.addressLabel) }) }
        addrList.forEach { entry ->
            val type = when (entry.label.lowercase()) {
                "home" -> StructuredPostal.TYPE_HOME
                "work" -> StructuredPostal.TYPE_WORK
                "other" -> StructuredPostal.TYPE_OTHER
                else -> StructuredPostal.TYPE_CUSTOM
            }
            ops += insertDataOp()
                .withValue(Data.MIMETYPE, StructuredPostal.CONTENT_ITEM_TYPE)
                .withValue(StructuredPostal.FORMATTED_ADDRESS, entry.value.trim())
                .withValue(StructuredPostal.TYPE, type)
                .withValue(StructuredPostal.LABEL, if (type == StructuredPostal.TYPE_CUSTOM) entry.label else null)
                .build()
        }

        val webList = draft.websites.filter { it.isNotBlank() }
            .ifEmpty { listOfNotNull(draft.website.takeIf { it.isNotBlank() }) }
        webList.forEach { url ->
            ops += insertDataOp().withValue(Data.MIMETYPE, Website.CONTENT_ITEM_TYPE).withValue(Website.URL, url.trim()).build()
        }

        val sipList = draft.internetCalls.filter { it.isNotBlank() }
            .ifEmpty { listOfNotNull(draft.internetCall.takeIf { it.isNotBlank() }) }
        sipList.forEach { sip ->
            ops += insertDataOp().withValue(Data.MIMETYPE, SipAddress.CONTENT_ITEM_TYPE).withValue(SipAddress.SIP_ADDRESS, sip.trim()).build()
        }

        val dateList = draft.dates.filter { it.value.isNotBlank() }
            .ifEmpty { listOfNotNull(draft.birthday.takeIf { it.isNotBlank() }?.let { ContactLabeledValue(it, draft.dateLabel) }) }
        dateList.forEach { entry ->
            val type = when (entry.label.lowercase()) {
                "birthday" -> Event.TYPE_BIRTHDAY
                "anniversary" -> Event.TYPE_ANNIVERSARY
                "important date", "other" -> Event.TYPE_OTHER
                else -> Event.TYPE_CUSTOM
            }
            ops += insertDataOp()
                .withValue(Data.MIMETYPE, Event.CONTENT_ITEM_TYPE)
                .withValue(Event.START_DATE, entry.value.trim())
                .withValue(Event.TYPE, type)
                .withValue(Event.LABEL, if (type == Event.TYPE_CUSTOM) entry.label else null)
                .build()
        }

        val relList = draft.relationships.filter { it.value.isNotBlank() }
            .ifEmpty { listOfNotNull(draft.relationship.takeIf { it.isNotBlank() }?.let { ContactLabeledValue(it, draft.relationshipLabel) }) }
        relList.forEach { entry ->
            val type = when (entry.label.lowercase()) {
                "assistant" -> Relation.TYPE_ASSISTANT
                "brother" -> Relation.TYPE_BROTHER
                "child" -> Relation.TYPE_CHILD
                "domestic partner" -> Relation.TYPE_DOMESTIC_PARTNER
                "father" -> Relation.TYPE_FATHER
                "friend" -> Relation.TYPE_FRIEND
                "manager" -> Relation.TYPE_MANAGER
                "mother" -> Relation.TYPE_MOTHER
                "parent" -> Relation.TYPE_PARENT
                "partner" -> Relation.TYPE_PARTNER
                "referred by" -> Relation.TYPE_REFERRED_BY
                "relative" -> Relation.TYPE_RELATIVE
                "sister" -> Relation.TYPE_SISTER
                "spouse" -> Relation.TYPE_SPOUSE
                else -> Relation.TYPE_CUSTOM
            }
            ops += insertDataOp()
                .withValue(Data.MIMETYPE, Relation.CONTENT_ITEM_TYPE)
                .withValue(Relation.NAME, entry.value.trim())
                .withValue(Relation.TYPE, type)
                .withValue(Relation.LABEL, if (type == Relation.TYPE_CUSTOM) entry.label else null)
                .build()
        }

        if (draft.nickname.isNotBlank()) {
            ops += insertDataOp().withValue(Data.MIMETYPE, Nickname.CONTENT_ITEM_TYPE).withValue(Nickname.NAME, draft.nickname.trim()).build()
        }
        if (draft.note.isNotBlank()) {
            ops += insertDataOp().withValue(Data.MIMETYPE, Note.CONTENT_ITEM_TYPE).withValue(Note.NOTE, draft.note.trim()).build()
        }
        if (draft.groupId != null) {
            ops += insertDataOp().withValue(Data.MIMETYPE, GroupMembership.CONTENT_ITEM_TYPE).withValue(GroupMembership.GROUP_ROW_ID, draft.groupId).build()
        }
        if (draft.photoBytes != null) {
            ops += insertDataOp().withValue(Data.MIMETYPE, Photo.CONTENT_ITEM_TYPE).withValue(Photo.PHOTO, draft.photoBytes).build()
        }

        return runCatching {
            val res = appContext.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            if (draft.ringtoneUri != null) {
                val targetContactId = draft.contactId ?: res.firstOrNull()?.uri?.let { ContentUris.parseId(it) }?.let { newRawId ->
                    appContext.contentResolver.query(
                        RawContacts.CONTENT_URI,
                        arrayOf(RawContacts.CONTACT_ID),
                        "${RawContacts._ID}=?",
                        arrayOf(newRawId.toString()),
                        null,
                    )?.use { c -> if (c.moveToFirst()) c.getLong(0) else null }
                }
                if (targetContactId != null) {
                    val cv = ContentValues().apply { put(Contacts.CUSTOM_RINGTONE, draft.ringtoneUri.ifBlank { null }) }
                    appContext.contentResolver.update(ContentUris.withAppendedId(Contacts.CONTENT_URI, targetContactId), cv, null, null)
                }
            }
            true
        }.getOrDefault(false)
    }

    fun setStarred(contactId: Long, starred: Boolean): Boolean = try {
        val values = ContentValues().apply { put(Contacts.STARRED, if (starred) 1 else 0) }
        appContext.contentResolver.update(ContentUris.withAppendedId(Contacts.CONTENT_URI, contactId), values, null, null) > 0
    } catch (_: Exception) {
        false
    }

    fun delete(contact: Contact): Boolean = try {
        appContext.contentResolver.delete(contact.lookupUri, null, null) > 0
    } catch (_: Exception) {
        false
    }

    fun mergeDuplicates(contacts: List<Contact>): Int {
        if (!PermissionHandler.isGranted(appContext, Manifest.permission.WRITE_CONTACTS)) return 0
        val seenByKey = HashMap<String, Contact>()
        var merged = 0
        for (c in contacts) {
            val primaryKey = c.primary?.dialable?.let(::callKey)?.takeIf { it.isNotEmpty() } ?: continue
            val existing = seenByKey[primaryKey]
            if (existing == null) {
                seenByKey[primaryKey] = c
            } else if (existing.id != c.id && existing.name.equals(c.name, ignoreCase = true)) {
                val baseDraft = loadDraft(existing.id) ?: continue
                val existingNumbers = baseDraft.phones.mapNotNull { it.dialable ?: it.raw }.toSet()
                val extraPhones = c.phones.filter { (it.dialable ?: it.raw) !in existingNumbers }
                if (extraPhones.isEmpty() || saveContact(baseDraft.copy(phones = baseDraft.phones + extraPhones))) {
                    if (delete(c)) merged++
                }
            }
        }
        return merged
    }

    fun copyToAccount(contacts: List<Contact>, targetAccount: ContactAccount): Int {
        if (!PermissionHandler.isGranted(appContext, Manifest.permission.WRITE_CONTACTS)) return 0
        var copied = 0
        for (c in contacts) {
            val draft = loadDraft(c.id) ?: ContactDetailsDraft(displayName = c.name, phones = c.phones)
            val newDraft = draft.copy(
                contactId = null, rawContactId = null,
                accountName = targetAccount.name, accountType = targetAccount.type, groupId = null,
            )
            if (saveContact(newDraft)) copied++
        }
        return copied
    }

    fun importVcf(uri: Uri, targetAccount: ContactAccount? = null): Int {
        if (!PermissionHandler.isGranted(appContext, Manifest.permission.WRITE_CONTACTS)) return 0
        var imported = 0
        fun unescapeVcard(s: String): String = s
            .replace("\\n", "\n")
            .replace("\\N", "\n")
            .replace("\\,", ",")
            .replace("\\;", ";")
            .replace("\\\\", "\\")
            .trim()
        runCatching {
            val raw = appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
            val unfolded = raw.replace(Regex("\r?\n[ \t]"), "")
            val blocks = unfolded.split("BEGIN:VCARD", ignoreCase = true)
            for (block in blocks) {
                if (!block.contains("END:VCARD", ignoreCase = true)) continue
                val lines = block.lines().map { it.trim() }
                val fn = lines.firstOrNull { it.startsWith("FN", ignoreCase = true) && ":" in it }
                    ?.substringAfter(":")?.let(::unescapeVcard).orEmpty()
                val nParts = lines.firstOrNull { it.startsWith("N:", ignoreCase = true) || it.startsWith("N;", ignoreCase = true) }
                    ?.substringAfter(":")?.split(";")?.map(::unescapeVcard).orEmpty()
                val family = nParts.getOrNull(0).orEmpty()
                val given = nParts.getOrNull(1).orEmpty()
                val middle = nParts.getOrNull(2).orEmpty()
                val prefix = nParts.getOrNull(3).orEmpty()
                val suffix = nParts.getOrNull(4).orEmpty()
                val org = lines.firstOrNull { it.startsWith("ORG", ignoreCase = true) && ":" in it }
                    ?.substringAfter(":")?.substringBefore(";")?.let(::unescapeVcard).orEmpty()
                val title = lines.firstOrNull { it.startsWith("TITLE", ignoreCase = true) && ":" in it }
                    ?.substringAfter(":")?.let(::unescapeVcard).orEmpty()
                val note = lines.firstOrNull { it.startsWith("NOTE", ignoreCase = true) && ":" in it }
                    ?.substringAfter(":")?.let(::unescapeVcard).orEmpty()
                val url = lines.firstOrNull { it.startsWith("URL", ignoreCase = true) && ":" in it }
                    ?.substringAfter(":")?.let(::unescapeVcard).orEmpty()
                val adr = lines.firstOrNull { it.startsWith("ADR", ignoreCase = true) && ":" in it }
                    ?.substringAfter(":")?.split(";")?.filter { it.isNotBlank() }?.joinToString(", ") { unescapeVcard(it) }.orEmpty()
                val bday = lines.firstOrNull { it.startsWith("BDAY", ignoreCase = true) && ":" in it }
                    ?.substringAfter(":")?.trim().orEmpty()
                val tels = lines.filter { it.startsWith("TEL", ignoreCase = true) && ":" in it }
                    .map { line ->
                        val header = line.substringBefore(":").lowercase()
                        val value = unescapeVcard(line.substringAfter(":")).removePrefix("tel:").trim()
                        val (typeInt, lbl) = when {
                            "work" in header -> Phone.TYPE_WORK to "Work"
                            "home" in header -> Phone.TYPE_HOME to "Home"
                            else -> Phone.TYPE_MOBILE to "Mobile"
                        }
                        ContactPhone(value, ContactNumber.dialable(value), lbl, typeInt)
                    }
                    .filter { it.raw.isNotEmpty() }
                val emails = lines.filter { it.startsWith("EMAIL", ignoreCase = true) && ":" in it }
                    .map { line ->
                        val header = line.substringBefore(":").lowercase()
                        val value = unescapeVcard(line.substringAfter(":")).removePrefix("mailto:").trim()
                        val (typeInt, lbl) = when {
                            "work" in header -> Email.TYPE_WORK to "Work"
                            "home" in header -> Email.TYPE_HOME to "Home"
                            else -> Email.TYPE_OTHER to "Other"
                        }
                        ContactEmail(value, lbl, typeInt)
                    }
                    .filter { it.address.isNotEmpty() }
                if (fn.isNotBlank() || given.isNotBlank() || tels.isNotEmpty()) {
                    val resolvedName = fn.ifBlank { listOf(prefix, given, middle, family, suffix).filter { it.isNotBlank() }.joinToString(" ") }
                        .ifBlank { tels.firstOrNull()?.raw.orEmpty() }
                    val draft = ContactDetailsDraft(
                        accountName = targetAccount?.name,
                        accountType = targetAccount?.type,
                        displayName = resolvedName,
                        prefix = prefix,
                        firstName = given,
                        middleName = middle,
                        lastName = family,
                        suffix = suffix,
                        organization = org,
                        title = title,
                        phones = tels.ifEmpty { listOf(ContactPhone("", null, "Mobile")) },
                        emails = emails,
                        address = adr,
                        website = url,
                        birthday = bday,
                        note = note,
                    )
                    if (saveContact(draft)) imported++
                }
            }
        }
        return imported
    }
}
