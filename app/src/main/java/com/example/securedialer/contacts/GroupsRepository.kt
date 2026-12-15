package com.example.securedialer.contacts

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.ContactsContract
import com.example.securedialer.permissions.PermissionHandler

data class ContactGroup(
    val id: Long,
    val title: String,
    val account: String?,
    val accountType: String?,
    val count: Int,
)

class GroupsRepository(context: Context) {

    private val ctx = context.applicationContext

    fun load(): List<ContactGroup> {
        if (!PermissionHandler.isGranted(ctx, Manifest.permission.READ_CONTACTS)) return emptyList()
        val out = ArrayList<ContactGroup>()
        try {
            ctx.contentResolver.query(
                ContactsContract.Groups.CONTENT_SUMMARY_URI,
                arrayOf(
                    ContactsContract.Groups._ID,
                    ContactsContract.Groups.TITLE,
                    ContactsContract.Groups.ACCOUNT_NAME,
                    ContactsContract.Groups.ACCOUNT_TYPE,
                    ContactsContract.Groups.SUMMARY_COUNT,
                ),
                "${ContactsContract.Groups.DELETED}=0",
                null,
                "${ContactsContract.Groups.TITLE} COLLATE LOCALIZED ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val title = c.getString(1).orEmpty()
                    if (title.isBlank()) continue
                    out += ContactGroup(c.getLong(0), title, c.getString(2), c.getString(3), c.getInt(4))
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun memberIds(groupId: Long): Set<Long> {
        val ids = HashSet<Long>()
        try {
            ctx.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data.CONTACT_ID),
                "${ContactsContract.Data.MIMETYPE}=? AND ${ContactsContract.CommonDataKinds.GroupMembership.GROUP_ROW_ID}=?",
                arrayOf(ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE, groupId.toString()),
                null,
            )?.use { c -> while (c.moveToNext()) ids += c.getLong(0) }
        } catch (_: Exception) {
        }
        return ids
    }

    fun create(title: String, account: ContactAccount): Boolean {
        if (!PermissionHandler.isGranted(ctx, Manifest.permission.WRITE_CONTACTS)) return false
        if (title.isBlank()) return false
        return runCatching {
            val values = ContentValues().apply {
                put(ContactsContract.Groups.TITLE, title.trim())
                put(ContactsContract.Groups.ACCOUNT_NAME, account.name)
                put(ContactsContract.Groups.ACCOUNT_TYPE, account.type)
            }
            ctx.contentResolver.insert(ContactsContract.Groups.CONTENT_URI, values) != null
        }.getOrDefault(false)
    }

    fun rename(groupId: Long, newTitle: String): Boolean {
        if (!PermissionHandler.isGranted(ctx, Manifest.permission.WRITE_CONTACTS)) return false
        if (newTitle.isBlank()) return false
        return runCatching {
            val values = ContentValues().apply { put(ContactsContract.Groups.TITLE, newTitle.trim()) }
            ctx.contentResolver.update(
                ContentUris.withAppendedId(ContactsContract.Groups.CONTENT_URI, groupId),
                values,
                null,
                null,
            ) > 0
        }.getOrDefault(false)
    }

    fun deleteGroups(ids: Set<Long>): Boolean {
        if (!PermissionHandler.isGranted(ctx, Manifest.permission.WRITE_CONTACTS)) return false
        var ok = false
        ids.forEach { id ->
            runCatching {
                val uri = ContentUris.withAppendedId(ContactsContract.Groups.CONTENT_URI, id)
                if (ctx.contentResolver.delete(uri, null, null) > 0) ok = true
            }
        }
        return ok
    }

    fun addMembers(groupId: Long, contactIds: Set<Long>): Int {
        if (!PermissionHandler.isGranted(ctx, Manifest.permission.WRITE_CONTACTS)) return 0
        var added = 0
        for (cid in contactIds) {
            val rawId = firstRawContactId(cid) ?: continue
            runCatching {
                val values = ContentValues().apply {
                    put(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                    put(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE)
                    put(ContactsContract.CommonDataKinds.GroupMembership.GROUP_ROW_ID, groupId)
                }
                if (ctx.contentResolver.insert(ContactsContract.Data.CONTENT_URI, values) != null) added++
            }
        }
        return added
    }

    fun removeMembers(groupId: Long, contactIds: Set<Long>): Boolean {
        if (!PermissionHandler.isGranted(ctx, Manifest.permission.WRITE_CONTACTS)) return false
        var removed = false
        for (cid in contactIds) {
            runCatching {
                val count = ctx.contentResolver.delete(
                    ContactsContract.Data.CONTENT_URI,
                    "${ContactsContract.Data.CONTACT_ID}=? AND ${ContactsContract.Data.MIMETYPE}=? AND ${ContactsContract.CommonDataKinds.GroupMembership.GROUP_ROW_ID}=?",
                    arrayOf(cid.toString(), ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE, groupId.toString()),
                )
                if (count > 0) removed = true
            }
        }
        return removed
    }

    private fun firstRawContactId(contactId: Long): Long? {
        return runCatching {
            ctx.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts._ID),
                "${ContactsContract.RawContacts.CONTACT_ID}=? AND ${ContactsContract.RawContacts.DELETED}=0",
                arrayOf(contactId.toString()),
                null,
            )?.use { c -> if (c.moveToFirst()) c.getLong(0) else null }
        }.getOrNull()
    }
}
