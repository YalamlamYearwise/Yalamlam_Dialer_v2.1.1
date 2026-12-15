package com.example.securedialer.calllog

import android.Manifest
import android.app.Application
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.securedialer.blocking.BlockedNumbersRepository
import com.example.securedialer.permissions.PermissionHandler
import com.example.securedialer.settings.MergeCallLogMode
import com.example.securedialer.settings.SettingsRepository
import com.example.securedialer.sim.SimRepository
import com.example.securedialer.util.BdNumberUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RecentsUiState(
    val filter: CallFilter = CallFilter.ALL,
    val groups: List<CallGroup> = emptyList(),
    val loading: Boolean = true,
    val permissionMissing: Boolean = false,
    val blockedKeys: Set<String> = emptySet(),
    val voicemailKeys: Set<String> = emptySet(),
    val selectionMode: Boolean = false,
    val selectedGroupIds: Set<Long> = emptySet(),
)

class RecentsViewModel(app: Application) : AndroidViewModel(app) {

    private val simRepository = SimRepository(app)
    private val repository = CallLogRepository(app, simRepository)
    private val blocklist = BlockedNumbersRepository(app)
    private val settingsRepo = SettingsRepository(app)

    private var all: List<CallLogEntry> = emptyList()
    private var mergeMode: MergeCallLogMode = MergeCallLogMode.BY_TIME
    private var hiddenKeys: Set<String> = emptySet()
    private var observerRegistered = false
    private var publishJob: Job? = null

    private val _state = MutableStateFlow(RecentsUiState())
    val state: StateFlow<RecentsUiState> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val callLogObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refresh()
        }
    }

    init {
        viewModelScope.launch {
            blocklist.config.collect { cfg ->
                val keys = cfg.blocklist.filter { !it.isPrefix }.map { callKey(it.value) }.filter { it.isNotEmpty() }.toSet()
                _state.update { it.copy(blockedKeys = keys, voicemailKeys = cfg.voicemailKeys) }
            }
        }
        viewModelScope.launch {
            settingsRepo.settings.collect { s ->
                val changed = s.mergeCallLog != mergeMode || s.hiddenContactKeys != hiddenKeys
                mergeMode = s.mergeCallLog
                hiddenKeys = s.hiddenContactKeys
                if (changed && all.isNotEmpty()) {
                    publish(permissionMissing = _state.value.permissionMissing)
                }
            }
        }
        tryRegisterObserver()
    }

    fun tryRegisterObserver() {
        val ctx = getApplication<Application>()
        if (!observerRegistered && PermissionHandler.isGranted(ctx, Manifest.permission.READ_CALL_LOG)) {
            runCatching {
                ctx.contentResolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, callLogObserver)
                observerRegistered = true
            }
        }
    }

    override fun onCleared() {
        if (observerRegistered) {
            runCatching { getApplication<Application>().contentResolver.unregisterContentObserver(callLogObserver) }
            observerRegistered = false
        }
        super.onCleared()
    }

    fun refresh() {
        tryRegisterObserver()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { repository.load() }
            if (result == null) {
                all = emptyList()
                _state.update { it.copy(groups = emptyList(), loading = false, permissionMissing = true) }
            } else {
                all = result
                publish(permissionMissing = false)
            }
        }
    }

    fun historyForNumbers(rawNumbers: List<String>): List<CallLogEntry> {
        val keys = rawNumbers.map(::callKey).filter { it.isNotEmpty() }.toSet()
        if (keys.isEmpty()) return emptyList()
        return all.filter { callKey(it.number) in keys }.take(30)
    }

    fun hiddenEntries(keys: Set<String>): List<CallLogEntry> {
        if (keys.isEmpty()) return emptyList()
        return all.filter { callKey(it.number) in keys }
    }

    fun setFilter(filter: CallFilter) {
        _state.update { it.copy(filter = filter) }
        publish(permissionMissing = _state.value.permissionMissing)
    }

    fun enterSelectionMode() {
        _state.update { it.copy(selectionMode = true, selectedGroupIds = emptySet()) }
    }

    fun exitSelectionMode() {
        _state.update { it.copy(selectionMode = false, selectedGroupIds = emptySet()) }
    }

    fun toggleSelect(groupId: Long) {
        _state.update { s ->
            val next = if (groupId in s.selectedGroupIds) s.selectedGroupIds - groupId else s.selectedGroupIds + groupId
            s.copy(selectedGroupIds = next)
        }
    }

    fun toggleSelectAll() {
        _state.update { s ->
            val allIds = s.groups.map { it.latest.id }.toSet()
            val next = if (s.selectedGroupIds.size == allIds.size) emptySet() else allIds
            s.copy(selectedGroupIds = next)
        }
    }

    fun deleteSelected() {
        val chosenIds = _state.value.selectedGroupIds
        if (chosenIds.isEmpty()) return
        val rowIds = _state.value.groups
            .filter { it.latest.id in chosenIds }
            .flatMap { it.entries }
            .map { it.id }

        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { repository.delete(rowIds) }
            exitSelectionMode()
            _messages.trySend(if (ok) "Deleted selected entries" else "Couldn't delete. Allow Call log permission.")
            refresh()
        }
    }

    fun clearHistoryForNumbers(rawNumbers: List<String>) {
        val keys = rawNumbers.map(::callKey).filter { it.isNotEmpty() }.toSet()
        val ids = all.filter { callKey(it.number) in keys }.map { it.id }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { repository.delete(ids) }
            _messages.trySend(if (ok) "Call history cleared" else "Couldn't clear call history")
            refresh()
        }
    }

    fun toggleBlock(number: String, name: String? = null) {
        val key = callKey(number)
        if (key.isEmpty()) return
        viewModelScope.launch {
            val blocked = key in _state.value.blockedKeys
            if (blocked) {
                blocklist.unblock(number)
                _messages.trySend("Unblocked ${name ?: number}")
            } else {
                blocklist.block(number, name)
                _messages.trySend("Blocked ${name ?: number}")
            }
        }
    }

    fun toggleVoicemailBlock(number: String) {
        val key = callKey(number)
        if (key.isEmpty()) return
        viewModelScope.launch {
            val currentlyOn = key in _state.value.voicemailKeys
            blocklist.setSendToVoicemail(number, !currentlyOn)
            _messages.trySend(if (!currentlyOn) "All calls will be rejected automatically" else "Removed auto-reject")
        }
    }

    private fun publish(permissionMissing: Boolean) {
        val snapshotAll = all
        val filter = _state.value.filter
        val curMerge = mergeMode
        val curHidden = hiddenKeys
        publishJob?.cancel()
        publishJob = viewModelScope.launch {
            val groups = withContext(Dispatchers.Default) {
                val nonHidden = if (curHidden.isEmpty()) snapshotAll else snapshotAll.filter { callKey(it.number) !in curHidden }
                val visible = when (filter) {
                    CallFilter.ALL -> nonHidden
                    CallFilter.MISSED -> nonHidden.filter { it.kind == CallKind.MISSED }
                    CallFilter.RECEIVED -> nonHidden.filter { it.kind == CallKind.INCOMING }
                    CallFilter.DIALLED -> nonHidden.filter { it.kind == CallKind.OUTGOING }
                }
                group(visible, curMerge)
            }
            _state.update {
                it.copy(groups = groups, loading = false, permissionMissing = permissionMissing)
            }
        }
    }

    private fun group(entries: List<CallLogEntry>, mode: MergeCallLogMode): List<CallGroup> {
        if (mode == MergeCallLogMode.BY_CONTACT) {
            val byKey = LinkedHashMap<String, MutableList<CallLogEntry>>()
            entries.forEachIndexed { idx, entry ->
                val k = callKey(entry.number).ifEmpty { "private_$idx" }
                byKey.getOrPut(k) { ArrayList() }.add(entry)
            }
            return byKey.values.map { buildGroup(it) }
        }

        val buckets = ArrayList<MutableList<CallLogEntry>>()
        var lastKey: String? = null
        for (entry in entries) {
            val key = callKey(entry.number)
            if (key.isNotEmpty() && key == lastKey) buckets.last().add(entry) else buckets.add(mutableListOf(entry))
            lastKey = key
        }
        return buckets.map { buildGroup(it) }
    }

    private fun buildGroup(b: List<CallLogEntry>): CallGroup {
        val ctx = getApplication<Application>()
        val latest = b[0]
        val fmtNum = BdNumberUtils.formatDisplay(latest.number)
        val timeStr = formatCallTime(ctx, latest.timestamp)
        val durStr = if (latest.durationSec > 0) " \u00B7 ${formatDuration(latest.durationSec)}" else ""
        val opLabel = if (latest.number.isNotEmpty()) BdNumberUtils.identifyOperator(latest.number) else null
        return CallGroup(
            key = callKey(latest.number),
            number = latest.number,
            name = b.firstNotNullOfOrNull { it.name },
            entries = b,
            formattedNumber = fmtNum,
            formattedTime = "$timeStr$durStr",
            operatorLabel = opLabel,
        )
    }
}
