package com.example.securedialer.contacts

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.securedialer.settings.DeletedContactRecord
import com.example.securedialer.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ContactsUiState(
    val loading: Boolean = true,
    val permissionMissing: Boolean = false,
    val all: List<Contact> = emptyList(),
    val query: String = "",
    val accounts: List<ContactAccount> = emptyList(),
    val groups: List<ContactGroup> = emptyList(),
)

class ContactsViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = ContactsRepository(app)
    private val groupsRepository = GroupsRepository(app)
    private val settingsRepository = SettingsRepository(app)

    private val _state = MutableStateFlow(ContactsUiState())
    val state: StateFlow<ContactsUiState> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun refresh() {
        viewModelScope.launch {
            val (result, accounts, groups) = withContext(Dispatchers.IO) {
                Triple(repository.load(), repository.loadAccounts(), groupsRepository.load())
            }
            _state.update {
                if (result == null) {
                    it.copy(loading = false, permissionMissing = true, all = emptyList(), accounts = accounts, groups = emptyList())
                } else {
                    it.copy(loading = false, permissionMissing = false, all = result, accounts = accounts, groups = groups)
                }
            }
        }
    }

    fun onQueryChange(query: String) = _state.update { it.copy(query = query.take(MAX_QUERY)) }

    fun toggleStar(contact: Contact) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { repository.setStarred(contact.id, !contact.starred) }
            if (ok) refresh() else _messages.trySend("Couldn't update favourite. Allow Contacts permission.")
        }
    }

    fun applyFavourites(selectedIds: Set<Long>) {
        viewModelScope.launch {
            val changes = _state.value.all.filter { (it.id in selectedIds) != it.starred }
            val ok = withContext(Dispatchers.IO) {
                changes.all { repository.setStarred(it.id, it.id in selectedIds) }
            }
            if (!ok) _messages.trySend("Couldn't update favourites. Allow Contacts permission.")
            refresh()
        }
    }

    fun delete(contact: Contact) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { repository.delete(contact) }
            if (ok) {
                settingsRepository.addRecentlyDeleted(
                    DeletedContactRecord(
                        id = contact.id,
                        name = contact.name,
                        phones = contact.phones.map { it.raw },
                        deletedAtMs = System.currentTimeMillis(),
                    )
                )
                _messages.trySend("Deleted ${contact.name}")
                refresh()
            } else {
                _messages.trySend("Couldn't delete contact. Allow Contacts permission.")
            }
        }
    }

    fun deleteBatch(contactIds: Set<Long>) {
        if (contactIds.isEmpty()) return
        val targets = _state.value.all.filter { it.id in contactIds }
        viewModelScope.launch {
            var count = 0
            for (c in targets) {
                val ok = withContext(Dispatchers.IO) { repository.delete(c) }
                if (ok) {
                    count++
                    settingsRepository.addRecentlyDeleted(
                        DeletedContactRecord(c.id, c.name, c.phones.map { it.raw }, System.currentTimeMillis())
                    )
                }
            }
            _messages.trySend("Deleted $count contacts")
            refresh()
        }
    }

    fun restoreDeleted(record: DeletedContactRecord) {
        viewModelScope.launch {
            val draft = ContactDetailsDraft(
                displayName = record.name,
                phones = record.phones.map { ContactPhone(it, ContactNumber.dialable(it), "Mobile") },
            )
            val ok = withContext(Dispatchers.IO) { repository.saveContact(draft) }
            if (ok) {
                settingsRepository.removeRecentlyDeleted(record.id)
                _messages.trySend("Restored ${record.name}")
                refresh()
            } else {
                _messages.trySend("Couldn't restore contact")
            }
        }
    }

    suspend fun loadDraft(contactId: Long): ContactDetailsDraft? =
        withContext(Dispatchers.IO) { repository.loadDraft(contactId) }

    fun saveContact(draft: ContactDetailsDraft, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { repository.saveContact(draft) }
            if (ok) {
                _messages.trySend(if (draft.contactId == null) "Contact saved" else "Contact updated")
                refresh()
            } else {
                _messages.trySend("Couldn't save contact. Allow Contacts permission.")
            }
            onDone(ok)
        }
    }

    fun mergeDuplicates() {
        val current = _state.value.all
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) { repository.mergeDuplicates(current) }
            _messages.trySend(if (count > 0) "Merged $count duplicate contacts" else "No duplicate contacts found")
            if (count > 0) refresh()
        }
    }

    fun copyContactsToAccount(contactIds: Set<Long>, target: ContactAccount) {
        val targets = _state.value.all.filter { it.id in contactIds }
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) { repository.copyToAccount(targets, target) }
            _messages.trySend("Copied $count contacts to ${target.displayLabel}")
            if (count > 0) refresh()
        }
    }

    fun importVcf(uri: Uri, targetAccount: ContactAccount? = null) {
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) { repository.importVcf(uri, targetAccount) }
            _messages.trySend(if (count > 0) "Imported $count contacts" else "No valid contacts found in file")
            if (count > 0) refresh()
        }
    }

    private companion object {
        const val MAX_QUERY = 60
    }
}
