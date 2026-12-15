package com.example.securedialer.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.securedialer.blocking.BlockNotifyMode
import com.example.securedialer.blocking.BlockedNumbersRepository
import com.example.securedialer.blocking.BlockingConfig
import com.example.securedialer.blocking.SimBlockRules
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(app: Application) : AndroidViewModel(app) {

    private val settingsRepo = SettingsRepository(app)
    private val blocklist = BlockedNumbersRepository(app)

    val settings: StateFlow<RecordingSettings> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, RecordingSettings())

    val blockingConfig: StateFlow<BlockingConfig> =
        blocklist.config.stateIn(viewModelScope, SharingStarted.Eagerly, BlockingConfig())

    val blocked: StateFlow<List<String>> =
        blocklist.blocked.map { it.sorted() }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settingsRepo.setTheme(mode) }
    fun setDefaultSim(slot: Int) = viewModelScope.launch { settingsRepo.setDefaultSim(slot) }
    fun setAutoRecord(on: Boolean) = viewModelScope.launch { settingsRepo.setAutoRecord(on) }
    fun setMode(mode: StorageMode) = viewModelScope.launch { settingsRepo.setMode(mode) }
    fun setSdTree(uri: String) = viewModelScope.launch {
        settingsRepo.setSdTree(uri)
        settingsRepo.setMode(StorageMode.SD_CARD)
    }

    fun setMergeCallLog(mode: MergeCallLogMode) = viewModelScope.launch { settingsRepo.setMergeCallLog(mode) }
    fun setCallNotifMode(mode: CallNotifMode) = viewModelScope.launch { settingsRepo.setCallNotifMode(mode) }
    fun setEscalatingRingtone(on: Boolean) = viewModelScope.launch { settingsRepo.setEscalatingRingtone(on) }
    fun setAutoAnswerSec(sec: Int) = viewModelScope.launch { settingsRepo.setAutoAnswerSec(sec) }
    fun setPowerButtonEndsCall(on: Boolean) = viewModelScope.launch { settingsRepo.setPowerButtonEndsCall(on) }
    fun setDialpadTones(on: Boolean) = viewModelScope.launch { settingsRepo.setDialpadTones(on) }
    fun setVibrateOnKeypress(on: Boolean) = viewModelScope.launch { settingsRepo.setVibrateOnKeypress(on) }
    fun setVibrateOnCallEnd(on: Boolean) = viewModelScope.launch { settingsRepo.setVibrateOnCallEnd(on) }
    fun setQuickRejectMessages(msgs: List<String>) = viewModelScope.launch { settingsRepo.setQuickRejectMessages(msgs) }
    fun setSpeedDial(digit: Int, number: String?, onResult: (Boolean) -> Unit = {}) = viewModelScope.launch {
        onResult(settingsRepo.setSpeedDial(digit, number))
    }

    fun setSimpleView(on: Boolean) = viewModelScope.launch { settingsRepo.setSimpleView(on) }
    fun setContactAccountFilter(filter: String) = viewModelScope.launch { settingsRepo.setContactAccountFilter(filter) }
    fun setSortOrder(order: ContactSortOrder) = viewModelScope.launch { settingsRepo.setSortOrder(order) }
    fun setNameFormat(format: ContactNameFormat) = viewModelScope.launch { settingsRepo.setNameFormat(format) }
    fun setDefaultContactAccount(name: String?, type: String?) = viewModelScope.launch {
        settingsRepo.setDefaultContactAccount(name, type)
    }
    fun setFavouriteOrder(ids: List<Long>) = viewModelScope.launch { settingsRepo.setFavouriteOrder(ids) }
    fun setMyCard(card: MyCardData) = viewModelScope.launch { settingsRepo.setMyCard(card) }
    fun setCallerNote(key: String, note: String) = viewModelScope.launch { settingsRepo.setCallerNote(key, note) }
    fun clearRecentlyDeleted() = viewModelScope.launch { settingsRepo.clearRecentlyDeleted() }

    fun setHiddenKey(key: String, hidden: Boolean) = viewModelScope.launch { settingsRepo.setHiddenKey(key, hidden) }
    fun setVaultCredentials(pin: String, question: String, answer: String) = viewModelScope.launch {
        settingsRepo.setVaultCredentials(pin, question, answer)
    }
    fun resetVaultPin(newPin: String) = viewModelScope.launch { settingsRepo.resetVaultPinOnly(newPin) }
    fun clearVaultLock() = viewModelScope.launch { settingsRepo.clearVaultLock() }

    fun block(raw: String, label: String? = null, isPrefix: Boolean = false, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch { onResult(blocklist.block(raw, label, isPrefix)) }
    }
    fun unblock(raw: String, isPrefix: Boolean = false) = viewModelScope.launch { blocklist.unblock(raw, isPrefix) }
    fun addTrust(raw: String, label: String? = null, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch { onResult(blocklist.addTrust(raw, label)) }
    }
    fun removeTrust(raw: String) = viewModelScope.launch { blocklist.removeTrust(raw) }
    fun setPerSimSeparate(on: Boolean) = viewModelScope.launch { blocklist.setPerSimSeparate(on) }
    fun setSimRules(simIndex: Int, rules: SimBlockRules) = viewModelScope.launch { blocklist.setRules(simIndex, rules) }
    fun setBlockNotifyMode(mode: BlockNotifyMode) = viewModelScope.launch { blocklist.setNotifyMode(mode) }
}
