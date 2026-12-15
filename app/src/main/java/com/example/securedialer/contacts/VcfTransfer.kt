package com.example.securedialer.contacts

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.Note
import android.provider.ContactsContract.CommonDataKinds.Organization
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import android.provider.ContactsContract.CommonDataKinds.Website

/** .vcf export in RFC 6350 (vCard 4.0) format directly from local contacts. */
object VcfTransfer {

    private data class ExportBucket(
        var fn: String = "",
        var prefix: String = "",
        var given: String = "",
        var middle: String = "",
        var family: String = "",
        var suffix: String = "",
        var org: String = "",
        var title: String = "",
        val phones: MutableList<Pair<String, String>> = ArrayList(),
        val emails: MutableList<Pair<String, String>> = ArrayList(),
        var address: String = "",
        var url: String = "",
        var note: String = "",
        var birthday: String = "",
    )

    /** Writes every contact into [destination] as RFC 6350 vCard 4.0. Returns count, or -1 on failure. */
    fun export(context: Context, destination: Uri): Int = try {
        val resolver = context.contentResolver
        val buckets = LinkedHashMap<Long, ExportBucket>()

        resolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME_PRIMARY),
            null, null, "${ContactsContract.Contacts.SORT_KEY_PRIMARY} ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val name = c.getString(1).orEmpty()
                buckets[id] = ExportBucket(fn = name)
            }
        }

        resolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(
                ContactsContract.Data.CONTACT_ID,
                ContactsContract.Data.MIMETYPE,
                ContactsContract.Data.DATA1,
                ContactsContract.Data.DATA2,
                ContactsContract.Data.DATA3,
                ContactsContract.Data.DATA4,
                ContactsContract.Data.DATA5,
                ContactsContract.Data.DATA6,
            ),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val cid = c.getLong(0)
                val bucket = buckets[cid] ?: continue
                val mime = c.getString(1) ?: continue
                val d1 = c.getString(2).orEmpty()
                val d2 = c.getString(3).orEmpty()
                val d3 = c.getString(4).orEmpty()
                val d4 = c.getString(5).orEmpty()
                val d5 = c.getString(6).orEmpty()
                val d6 = c.getString(7).orEmpty()
                when (mime) {
                    StructuredName.CONTENT_ITEM_TYPE -> {
                        if (d1.isNotBlank() && bucket.fn.isBlank()) bucket.fn = d1
                        bucket.given = d2
                        bucket.family = d3
                        bucket.prefix = d4
                        bucket.middle = d5
                        bucket.suffix = d6
                    }
                    Phone.CONTENT_ITEM_TYPE -> if (d1.isNotBlank()) {
                        val typeInt = d2.toIntOrNull() ?: Phone.TYPE_MOBILE
                        val lbl = Phone.getTypeLabel(context.resources, typeInt, d3).toString()
                        bucket.phones += lbl to d1.trim()
                    }
                    Email.CONTENT_ITEM_TYPE -> if (d1.isNotBlank()) {
                        val typeInt = d2.toIntOrNull() ?: Email.TYPE_HOME
                        val lbl = Email.getTypeLabel(context.resources, typeInt, d3).toString()
                        bucket.emails += lbl to d1.trim()
                    }
                    Organization.CONTENT_ITEM_TYPE -> {
                        if (bucket.org.isBlank()) bucket.org = d1
                        if (bucket.title.isBlank()) bucket.title = d4
                    }
                    StructuredPostal.CONTENT_ITEM_TYPE -> if (bucket.address.isBlank()) bucket.address = d1
                    Website.CONTENT_ITEM_TYPE -> if (bucket.url.isBlank()) bucket.url = d1
                    Note.CONTENT_ITEM_TYPE -> if (bucket.note.isBlank()) bucket.note = d1
                    Event.CONTENT_ITEM_TYPE -> if (bucket.birthday.isBlank() && d2.toIntOrNull() == Event.TYPE_BIRTHDAY) {
                        bucket.birthday = d1
                    }
                }
            }
        }

        resolver.openOutputStream(destination, "w")?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
            buckets.values.forEach { b ->
                writer.write(
                    QrCode.vCard4(
                        fn = b.fn,
                        family = b.family,
                        given = b.given,
                        middle = b.middle,
                        prefix = b.prefix,
                        suffix = b.suffix,
                        phones = b.phones,
                        emails = b.emails,
                        org = b.org,
                        title = b.title,
                        address = b.address,
                        url = b.url,
                        note = b.note,
                        birthday = b.birthday,
                    )
                )
            }
            writer.flush()
        } ?: error("cannot open destination")

        buckets.size
    } catch (_: Exception) {
        -1
    }
}