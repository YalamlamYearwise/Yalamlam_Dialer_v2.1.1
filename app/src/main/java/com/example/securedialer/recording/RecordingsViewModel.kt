package com.example.securedialer.recording

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.securedialer.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RecordingsUiState(
    val items: List<RecordingItem> = emptyList(),
    val loading: Boolean = true,
)

class RecordingsViewModel(app: Application) : AndroidViewModel(app) {

    private val storage = RecordingStorage(app)
    private val settingsRepo = SettingsRepository(app)

    private val _state = MutableStateFlow(RecordingsUiState())
    val state: StateFlow<RecordingsUiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) { storage.list(settingsRepo.current()) }
            _state.value = RecordingsUiState(items, loading = false)
        }
    }

    fun rename(item: RecordingItem, newName: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { storage.rename(item, newName) }
            onDone(ok)
            refresh()
        }
    }

    fun delete(item: RecordingItem, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { storage.delete(item) }
            onDone(ok)
            refresh()
        }
    }

    fun export(item: RecordingItem, destination: Uri, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                val copied = storage.exportTo(item, destination)
                if (copied && item.origin == RecordingOrigin.APP_PRIVATE) storage.delete(item)
                copied
            }
            onDone(ok)
            refresh()
        }
    }
}
