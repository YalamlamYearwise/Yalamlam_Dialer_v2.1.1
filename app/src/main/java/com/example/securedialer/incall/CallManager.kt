package com.example.securedialer.incall

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.VideoProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CallInfo(
    val id: Int,
    val state: Int,
    val number: String,
    val name: String?,
    val connectTimeMs: Long,
    val canHold: Boolean,
    val canMerge: Boolean,
    val isConference: Boolean,
    val childrenCount: Int,
) {
    val ringing: Boolean get() = state == Call.STATE_RINGING
    val active: Boolean get() = state == Call.STATE_ACTIVE
    val isHold: Boolean get() = state == Call.STATE_HOLDING
    val title: String get() = when {
        isConference && childrenCount > 0 -> "Conference call ($childrenCount)"
        else -> name ?: number.ifEmpty { "Unknown" }
    }
}

data class InCallSnapshot(
    val calls: List<CallInfo> = emptyList(),
    val muted: Boolean = false,
    val audioRoute: Int = CallAudioState.ROUTE_EARPIECE,
    val supportedRouteMask: Int = CallAudioState.ROUTE_EARPIECE or CallAudioState.ROUTE_SPEAKER,
) {
    val speaker: Boolean get() = audioRoute == CallAudioState.ROUTE_SPEAKER
    val bluetooth: Boolean get() = audioRoute == CallAudioState.ROUTE_BLUETOOTH
    val wiredHeadset: Boolean get() = audioRoute == CallAudioState.ROUTE_WIRED_HEADSET
    val hasBluetooth: Boolean get() = (supportedRouteMask and CallAudioState.ROUTE_BLUETOOTH) != 0
    val hasWiredHeadset: Boolean get() = (supportedRouteMask and CallAudioState.ROUTE_WIRED_HEADSET) != 0

    val primary: CallInfo?
        get() = calls.firstOrNull { it.active }
            ?: calls.firstOrNull { it.state == Call.STATE_DIALING || it.state == Call.STATE_CONNECTING }
            ?: calls.firstOrNull { it.ringing }
            ?: calls.firstOrNull()

    val waitingCall: CallInfo?
        get() = if (calls.size >= 2) calls.firstOrNull { it.ringing } else null

    val secondaryCall: CallInfo?
        get() {
            val p = primary ?: return null
            return calls.firstOrNull { it.id != p.id && !it.ringing }
        }
}

object CallManager {

    private val live = ArrayList<Call>()
    private val callbacks = HashMap<Call, Call.Callback>()
    private val nameCache = HashMap<String, String?>()
    private var service: InCallService? = null
    private var appContext: Context? = null

    @Volatile
    var vibrateOnCallEnd: Boolean = true

    private val _state = MutableStateFlow(InCallSnapshot())
    val state: StateFlow<InCallSnapshot> = _state.asStateFlow()

    fun attach(service: InCallService) {
        this.service = service
        appContext = service.applicationContext
    }

    fun detach(service: InCallService) {
        if (this.service === service) this.service = null
    }

    fun onCallAdded(call: Call) {
        if (call in live) return
        live += call
        val cb = object : Call.Callback() {
            override fun onStateChanged(call: Call, state: Int) {
                if (state == Call.STATE_DISCONNECTED) triggerCallEndVibration()
                publish()
            }

            override fun onDetailsChanged(call: Call, details: Call.Details) = publish()
            override fun onConferenceableCallsChanged(call: Call, conferenceableCalls: MutableList<Call>) = publish()
            override fun onChildrenChanged(call: Call, children: MutableList<Call>) = publish()
        }
        callbacks[call] = cb
        call.registerCallback(cb)
        publish()
    }

    fun onCallRemoved(call: Call) {
        callbacks.remove(call)?.let { runCatching { call.unregisterCallback(it) } }
        val wasLive = live.remove(call)
        if (wasLive && live.isEmpty()) triggerCallEndVibration()
        publish()
    }

    fun onAudioState(muted: Boolean, route: Int, supportedMask: Int) {
        _state.value = _state.value.copy(
            muted = muted,
            audioRoute = route,
            supportedRouteMask = supportedMask,
        )
    }

    fun answer() {
        ringingCall()?.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    fun holdAndAnswer() {
        val active = live.firstOrNull { it.state == Call.STATE_ACTIVE }
        val ringing = ringingCall() ?: return
        active?.hold()
        ringing.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    fun endCurrentAndAnswer() {
        val active = live.firstOrNull { it.state == Call.STATE_ACTIVE || it.state == Call.STATE_HOLDING }
        val ringing = ringingCall() ?: return
        active?.disconnect()
        ringing.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    fun declineWaiting() {
        ringingCall()?.reject(false, null)
    }

    fun endPrimary() {
        val call = primaryCall() ?: return
        if (call.state == Call.STATE_RINGING) call.reject(false, null) else call.disconnect()
    }

    fun toggleHold() {
        val call = primaryCall() ?: return
        if (call.state == Call.STATE_HOLDING) call.unhold() else call.hold()
    }

    fun swapCalls() {
        val held = live.firstOrNull { it.state == Call.STATE_HOLDING }
        val active = live.firstOrNull { it.state == Call.STATE_ACTIVE }
        if (held != null) held.unhold() else active?.hold()
    }

    fun mergeCalls() {
        val first = live.firstOrNull { it.state == Call.STATE_ACTIVE } ?: live.getOrNull(0) ?: return
        val partner = first.conferenceableCalls.firstOrNull()
            ?: live.firstOrNull { it !== first && it.state != Call.STATE_RINGING }
            ?: return
        runCatching { first.conference(partner) }
    }

    fun playDtmf(digit: Char) {
        val call = primaryCall() ?: return
        call.playDtmfTone(digit)
        call.stopDtmfTone()
    }

    fun toggleMute() {
        service?.setMuted(!_state.value.muted)
    }

    @Suppress("DEPRECATION")
    fun setAudioRouteMode(route: Int) {
        service?.setAudioRoute(route)
    }

    @Suppress("DEPRECATION")
    fun toggleSpeaker() {
        val next = if (_state.value.speaker) CallAudioState.ROUTE_WIRED_OR_EARPIECE else CallAudioState.ROUTE_SPEAKER
        service?.setAudioRoute(next)
    }

    private fun ringingCall(): Call? = live.firstOrNull { it.state == Call.STATE_RINGING }

    private fun primaryCall(): Call? =
        live.firstOrNull { it.state == Call.STATE_ACTIVE }
            ?: live.firstOrNull { it.state == Call.STATE_DIALING || it.state == Call.STATE_CONNECTING }
            ?: live.firstOrNull { it.state == Call.STATE_RINGING }
            ?: live.firstOrNull()

    private fun publish() {
        val infos = live.map { call ->
            val details = call.details
            val number = details?.handle?.schemeSpecificPart.orEmpty()
            val caps = details?.callCapabilities ?: 0
            val props = details?.callProperties ?: 0
            val isConf = (props and Call.Details.PROPERTY_CONFERENCE) != 0
            val canHold = (caps and Call.Details.CAPABILITY_HOLD) != 0 || (caps and Call.Details.CAPABILITY_SUPPORT_HOLD) != 0
            val canMerge = (caps and Call.Details.CAPABILITY_MERGE_CONFERENCE) != 0 ||
                call.conferenceableCalls.isNotEmpty() ||
                live.count { it.state == Call.STATE_ACTIVE || it.state == Call.STATE_HOLDING } >= 2

            CallInfo(
                id = System.identityHashCode(call),
                state = call.state,
                number = number,
                name = details?.callerDisplayName?.takeIf { it.isNotBlank() } ?: lookupName(number),
                connectTimeMs = details?.connectTimeMillis ?: 0L,
                canHold = canHold,
                canMerge = canMerge,
                isConference = isConf,
                childrenCount = call.children.size,
            )
        }
        _state.value = _state.value.copy(calls = infos)
    }

    private fun triggerCallEndVibration() {
        if (!vibrateOnCallEnd) return
        val ctx = appContext ?: return
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Vibrator::class.java)
            }
            vib?.vibrate(VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun lookupName(number: String): String? {
        if (number.isEmpty()) return null
        return nameCache.getOrPut(number) {
            val ctx = appContext ?: return@getOrPut null
            try {
                val uri = ContactsContract.PhoneLookup.CONTENT_FILTER_URI.buildUpon().appendPath(number).build()
                ctx.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null }
            } catch (_: Exception) {
                null
            }
        }
    }
}
