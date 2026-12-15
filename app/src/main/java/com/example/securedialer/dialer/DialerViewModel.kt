package com.example.securedialer.dialer

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.telephony.TelephonyManager
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.securedialer.contacts.Contact
import com.example.securedialer.contacts.ContactNumber
import com.example.securedialer.ip.ClipboardHelper
import com.example.securedialer.ip.IpApp
import com.example.securedialer.ip.IpCallPlacer
import com.example.securedialer.ip.IpNumberFormatter
import com.example.securedialer.permissions.PermissionHandler
import com.example.securedialer.security.PhoneNumberSanitizer
import com.example.securedialer.settings.RecordingSettings
import com.example.securedialer.settings.SettingsRepository
import com.example.securedialer.sim.SimCallLauncher
import com.example.securedialer.sim.SimInfo
import com.example.securedialer.sim.SimRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class T9Match(
    val contact: Contact,
    val matchedNumber: String,
    val label: String,
)

data class DialerUiState(
    val number: String = "",
    val numberSelected: Boolean = false,
    val sims: List<SimInfo> = emptyList(),
    val showSimSheet: Boolean = false,
    val ipApps: List<IpApp> = emptyList(),
    val showIpSheet: Boolean = false,
    val matches: List<T9Match> = emptyList(),
    val showVoicemailSheet: Boolean = false,
    val assignSpeedDialDigit: Int? = null,
)

sealed interface DialerEvent {
    data class ShowMessage(val text: String) : DialerEvent
    data class StartCall(val intent: Intent) : DialerEvent
    data class LaunchIp(val appLabel: String, val intents: List<Intent>, val useNewTask: Boolean = false, val warmUpIntent: Intent? = null) : DialerEvent
    data object RequestPermissions : DialerEvent
}

object T9Matcher {
    private fun charToDigit(c: Char): Char? = when (c.uppercaseChar()) {
        'A', 'B', 'C', '2' -> '2'
        'D', 'E', 'F', '3' -> '3'
        'G', 'H', 'I', '4' -> '4'
        'J', 'K', 'L', '5' -> '5'
        'M', 'N', 'O', '6' -> '6'
        'P', 'Q', 'R', 'S', '7' -> '7'
        'T', 'U', 'V', '8' -> '8'
        'W', 'X', 'Y', 'Z', '9' -> '9'
        '0' -> '0'
        '1' -> '1'
        else -> null
    }

    fun toT9Digits(text: String): String = buildString(text.length) {
        for (c in text) charToDigit(c)?.let(::append)
    }

    fun search(contacts: List<Contact>, rawQuery: String, limit: Int = 25): List<T9Match> {
        val q = rawQuery.filter { it in '0'..'9' }
        if (q.isEmpty()) return emptyList()

        val scored = ArrayList<Pair<Int, T9Match>>()
        for (c in contacts) {
            val primary = c.primary ?: continue
            val nameDigits = toT9Digits(c.name)
            val phoneMatch = c.phones.firstOrNull { p ->
                p.raw.filter { it in '0'..'9' }.contains(q)
            }
            val nameIdx = nameDigits.indexOf(q)
            when {
                phoneMatch != null -> {
                    val pDigits = phoneMatch.raw.filter { it in '0'..'9' }
                    val score = if (pDigits.startsWith(q)) 0 else 2
                    scored += score to T9Match(c, phoneMatch.dialable ?: primary.dialable ?: phoneMatch.raw, phoneMatch.label)
                }
                nameIdx >= 0 -> {
                    val score = if (nameIdx == 0) 1 else 3
                    scored += score to T9Match(c, primary.dialable ?: primary.raw, primary.label)
                }
            }
        }
        return scored.sortedBy { it.first }.take(limit).map { it.second }
    }
}

class DialerViewModel(app: Application) : AndroidViewModel(app) {

    private val simRepository = SimRepository(app)
    private val ipCallPlacer = IpCallPlacer(app)
    private val settingsRepo = SettingsRepository(app)

    private var allContacts: List<Contact> = emptyList()
    private var prefs = RecordingSettings()
    private var toneGenerator: ToneGenerator? = null

    private val _state = MutableStateFlow(DialerUiState())
    val state: StateFlow<DialerUiState> = _state.asStateFlow()

    private val _events = Channel<DialerEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var pendingSimCall = false
    private var simCallTarget: String? = null

    init {
        viewModelScope.launch {
            settingsRepo.settings.collect { prefs = it }
        }
    }

    fun updateContactsForSearch(contacts: List<Contact>) {
        allContacts = contacts
        _state.update { it.copy(matches = T9Matcher.search(allContacts, it.number)) }
    }

    fun onDigit(key: Char) {
        playKeyFeedback(key)
        val base = if (_state.value.numberSelected) "" else _state.value.number
        val next = PhoneNumberSanitizer.filterTyping(base + key)
        _state.update { it.copy(number = next, numberSelected = false, matches = T9Matcher.search(allContacts, next)) }
    }

    fun onBackspace() {
        val next = if (_state.value.numberSelected) "" else _state.value.number.dropLast(1)
        _state.update { it.copy(number = next, numberSelected = false, matches = T9Matcher.search(allContacts, next)) }
    }

    fun onClear() = _state.update { it.copy(number = "", numberSelected = false, matches = emptyList()) }

    fun onSelectAll() {
        if (_state.value.number.isNotEmpty()) {
            _state.update { it.copy(numberSelected = true) }
        }
    }

    fun clearSelection() {
        if (_state.value.numberSelected) {
            _state.update { it.copy(numberSelected = false) }
        }
    }

    fun onCopy() {
        val num = _state.value.number
        if (num.isEmpty()) return
        ClipboardHelper.copySensitive(getApplication(), "Phone number", num)
        _state.update { it.copy(numberSelected = false) }
        showMessage("Copied to clipboard")
    }

    fun onCut() {
        val num = _state.value.number
        if (num.isEmpty()) return
        ClipboardHelper.copySensitive(getApplication(), "Phone number", num)
        _state.update { it.copy(number = "", numberSelected = false, matches = emptyList()) }
        showMessage("Cut to clipboard")
    }

    fun onPaste(rawClipboard: String?) {
        if (rawClipboard.isNullOrBlank()) {
            _state.update { it.copy(numberSelected = false) }
            showMessage("Clipboard is empty")
            return
        }
        val clean = PhoneNumberSanitizer.filterTyping(rawClipboard)
        if (clean.isEmpty()) {
            _state.update { it.copy(numberSelected = false) }
            showMessage("No phone number in clipboard")
            return
        }
        val next = if (_state.value.numberSelected || _state.value.number.isEmpty()) {
            clean
        } else {
            PhoneNumberSanitizer.filterTyping(_state.value.number + clean)
        }
        _state.update { it.copy(number = next, numberSelected = false, matches = T9Matcher.search(allContacts, next)) }
    }

    fun onContactPicked(number: String?) {
        if (number == null) {
            showMessage("Couldn't use that contact's number (max ${PhoneNumberSanitizer.MAX_LENGTH} characters)")
        } else {
            _state.update { it.copy(number = number, numberSelected = false, matches = T9Matcher.search(allContacts, number)) }
        }
    }

    fun onLongPressKey(key: Char) {
        when (key) {
            '0' -> onDigit('+')
            '1' -> {
                val sims = simRepository.getActiveSims()
                if (sims.isEmpty()) showMessage("No active SIM for voicemail")
                else _state.update { it.copy(sims = sims, showVoicemailSheet = true) }
            }
            in '2'..'9' -> {
                val digit = key.digitToInt()
                val assigned = prefs.speedDials[digit]
                if (assigned != null) callNumber(assigned)
                else _state.update { it.copy(assignSpeedDialDigit = digit) }
            }
        }
    }

    fun dismissVoicemailSheet() = _state.update { it.copy(showVoicemailSheet = false) }
    fun dismissSpeedDialPrompt() = _state.update { it.copy(assignSpeedDialDigit = null) }

    fun assignSpeedDial(digit: Int, rawNumber: String) {
        viewModelScope.launch {
            val ok = settingsRepo.setSpeedDial(digit, rawNumber)
            _state.update { it.copy(assignSpeedDialDigit = null) }
            showMessage(if (ok) "Assigned speed dial $digit" else "Invalid number")
        }
    }

    @SuppressLint("MissingPermission")
    fun callVoicemail(sim: SimInfo) {
        dismissVoicemailSheet()
        val ctx = getApplication<Application>()
        if (!PermissionHandler.isGranted(ctx, Manifest.permission.READ_PHONE_STATE)) {
            send(DialerEvent.RequestPermissions)
            return
        }
        val tm = ctx.getSystemService(TelephonyManager::class.java)
        val vmNumber = runCatching { tm?.voiceMailNumber }.getOrNull()
        val dialable = ContactNumber.dialable(vmNumber)
        if (dialable != null) startCall(dialable, sim)
        else showMessage("Voicemail number is not configured on ${sim.label}")
    }

    fun onSimCallClicked() = callNumber(_state.value.number)

    fun callNumber(raw: String) {
        if (raw.isEmpty()) {
            showMessage("Enter a number first")
            return
        }
        val number = ContactNumber.dialable(raw)
        if (number == null) {
            showMessage("Invalid phone number")
            return
        }
        simCallTarget = number

        if (!hasSimCallPermissions()) {
            pendingSimCall = true
            send(DialerEvent.RequestPermissions)
            return
        }
        pendingSimCall = false

        val sims = simRepository.getActiveSims()
        when (sims.size) {
            0 -> showMessage("No active SIM card detected")
            1 -> startCall(number, sims.first())
            else -> {
                val preferred = sims.firstOrNull { it.slotIndex == prefs.defaultSimSlot }
                if (preferred != null) startCall(number, preferred)
                else _state.update { it.copy(sims = sims, showSimSheet = true) }
            }
        }
    }

    fun callWithSim(raw: String, sim: SimInfo) {
        val number = ContactNumber.dialable(raw)
        if (number == null) {
            showMessage("Invalid phone number")
            return
        }
        if (!hasSimCallPermissions()) {
            simCallTarget = number
            pendingSimCall = true
            send(DialerEvent.RequestPermissions)
            return
        }
        startCall(number, sim)
    }

    fun onSimSelected(sim: SimInfo) {
        dismissSimSheet()
        val number = simCallTarget ?: return
        startCall(number, sim)
    }

    fun dismissSimSheet() = _state.update { it.copy(showSimSheet = false) }

    fun onPermissionsResult() {
        if (!pendingSimCall) return
        val target = simCallTarget
        if (target != null && hasSimCallPermissions()) {
            callNumber(target)
        } else {
            pendingSimCall = false
            showMessage("Phone permission is required to place SIM calls")
        }
    }

    fun onIpCallClicked() {
        when (val result = IpNumberFormatter.format(_state.value.number)) {
            is IpNumberFormatter.Result.Invalid -> showMessage(result.message)
            is IpNumberFormatter.Result.Valid ->
                _state.update { it.copy(ipApps = IpApp.entries.toList(), showIpSheet = true) }
        }
    }

    fun onIpAppSelected(ipApp: IpApp) {
        dismissIpSheet()
        launchIp(_state.value.number, ipApp)
    }

    fun placeIpCall(raw: String, ipApp: IpApp) = launchIp(ContactNumber.dialable(raw) ?: raw, ipApp)

    private fun launchIp(raw: String, ipApp: IpApp) {
        val number = (IpNumberFormatter.format(raw) as? IpNumberFormatter.Result.Valid)?.number
        if (number == null) {
            showMessage("Invalid phone number")
            return
        }
        val plan = ipCallPlacer.plan(ipApp, number)
        if (plan.intents.isEmpty()) {
            showMessage("Invalid phone number")
            return
        }
        if (plan.copyNumber) {
            ClipboardHelper.copySensitive(getApplication<Application>(), "Phone number", number.value)
        }
        plan.toast?.let { Toast.makeText(getApplication<Application>(), it, Toast.LENGTH_LONG).show() }
        send(DialerEvent.LaunchIp(ipApp.label, plan.intents, plan.useNewTask, plan.warmUpIntent))
    }

    fun dismissIpSheet() = _state.update { it.copy(showIpSheet = false) }

    private fun playKeyFeedback(key: Char) {
        val ctx = getApplication<Application>()
        if (prefs.vibrateOnKeypress) {
            runCatching {
                val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    ctx.getSystemService(Vibrator::class.java)
                }
                vib?.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
        if (prefs.dialpadTones) {
            runCatching {
                val tg = toneGenerator ?: ToneGenerator(AudioManager.STREAM_DTMF, 50).also { toneGenerator = it }
                val tone = when (key) {
                    '0' -> ToneGenerator.TONE_DTMF_0
                    '1' -> ToneGenerator.TONE_DTMF_1
                    '2' -> ToneGenerator.TONE_DTMF_2
                    '3' -> ToneGenerator.TONE_DTMF_3
                    '4' -> ToneGenerator.TONE_DTMF_4
                    '5' -> ToneGenerator.TONE_DTMF_5
                    '6' -> ToneGenerator.TONE_DTMF_6
                    '7' -> ToneGenerator.TONE_DTMF_7
                    '8' -> ToneGenerator.TONE_DTMF_8
                    '9' -> ToneGenerator.TONE_DTMF_9
                    '*' -> ToneGenerator.TONE_DTMF_S
                    '#' -> ToneGenerator.TONE_DTMF_P
                    else -> return
                }
                tg.startTone(tone, 90)
            }
        }
    }

    override fun onCleared() {
        runCatching { toneGenerator?.release() }
        toneGenerator = null
        super.onCleared()
    }

    private fun startCall(number: String, sim: SimInfo) {
        val intent = SimCallLauncher.buildIntent(number, sim)
        if (intent != null) send(DialerEvent.StartCall(intent)) else showMessage("Invalid phone number")
    }

    private fun hasSimCallPermissions(): Boolean {
        val ctx = getApplication<Application>()
        return PermissionHandler.isGranted(ctx, Manifest.permission.CALL_PHONE) &&
            PermissionHandler.isGranted(ctx, Manifest.permission.READ_PHONE_STATE)
    }

    private fun showMessage(text: String) = send(DialerEvent.ShowMessage(text))
    private fun send(event: DialerEvent) {
        _events.trySend(event)
    }
}