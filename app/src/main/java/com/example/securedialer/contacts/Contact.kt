package com.example.securedialer.contacts

import android.net.Uri
import android.provider.ContactsContract

data class ContactPhone(
    val raw: String,
    val dialable: String?,
    val label: String,
    val type: Int = ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE,
    val formatted: String = raw,
)

data class ContactEmail(
    val address: String,
    val label: String,
    val type: Int = ContactsContract.CommonDataKinds.Email.TYPE_HOME,
)

data class ContactLabeledValue(
    val value: String,
    val label: String,
    val type: Int = 0,
)

data class ContactAccount(
    val name: String?,
    val type: String?,
    val displayLabel: String,
    val isDefaultEligible: Boolean = true,
)

data class ContactDetailsDraft(
    val contactId: Long? = null,
    val rawContactId: Long? = null,
    val accountName: String? = null,
    val accountType: String? = null,
    val displayName: String = "",
    val prefix: String = "",
    val firstName: String = "",
    val middleName: String = "",
    val lastName: String = "",
    val suffix: String = "",
    val phoneticName: String = "",
    val phoneticMiddle: String = "",
    val phoneticLast: String = "",
    val organization: String = "",
    val title: String = "",
    val phones: List<ContactPhone> = listOf(ContactPhone("", null, "Mobile")),
    val emails: List<ContactEmail> = emptyList(),
    val im: String = "",
    val imLabel: String = "AIM",
    val address: String = "",
    val addressLabel: String = "Home",
    val addresses: List<ContactLabeledValue> = emptyList(),
    val website: String = "",
    val websites: List<String> = emptyList(),
    val internetCall: String = "",
    val internetCalls: List<String> = emptyList(),
    val birthday: String = "",
    val dateLabel: String = "Birthday",
    val dates: List<ContactLabeledValue> = emptyList(),
    val relationship: String = "",
    val relationshipLabel: String = "Assistant",
    val relationships: List<ContactLabeledValue> = emptyList(),
    val nickname: String = "",
    val note: String = "",
    val groupId: Long? = null,
    val ringtoneUri: String? = null,
    val photoBytes: ByteArray? = null,
)

data class Contact(
    val id: Long,
    val lookupKey: String,
    val name: String,
    val sortKeyLast: String,
    val organization: String = "",
    val title: String = "",
    val starred: Boolean,
    val timesContacted: Int,
    val photoUri: String?,
    val accountName: String? = null,
    val accountType: String? = null,
    val phones: List<ContactPhone>,
) {
    val primary: ContactPhone? get() = phones.firstOrNull { it.dialable != null }
    val lookupUri: Uri get() = ContactsContract.Contacts.getLookupUri(id, lookupKey)
}