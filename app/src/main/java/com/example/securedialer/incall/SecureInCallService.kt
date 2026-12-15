package com.example.securedialer.incall

import android.app.KeyguardManager
import android.content.Intent
import android.content.res.Configuration
import android.os.PowerManager
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import androidx.core.content.getSystemService
import com.example.securedialer.settings.CallNotifMode
import com.example.securedialer.settings.SettingsRepository
import com.example.securedialer.settings.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SecureInCallService : InCallService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var bannerMode = true
    private var autoAnswerSec = 0
    private var themeMode = ThemeMode.SYSTEM
    private var autoAnswerJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        CallManager.attach(this)
        Notifications.ensureChannels(this)
        val settings = SettingsRepository(applicationContext)
        scope.launch {
            settings.settings.collect {
                CallRecordingController.autoRecord = it.autoRecord
                CallManager.vibrateOnCallEnd = it.vibrateOnCallEnd
                bannerMode = it.callNotifMode == CallNotifMode.BANNER
                autoAnswerSec = it.autoAnswerSec
                themeMode = it.themeMode
                render(CallManager.state.value)
            }
        }
        scope.launch { CallManager.state.collect { render(it) } }
    }

    override fun onDestroy() {
        autoAnswerJob?.cancel()
        scope.cancel()
        CallRecordingController.sync(this, InCallSnapshot())
        CallNotificationService.sync(this, InCallSnapshot(), bannerWhenUnlocked = true, darkTheme = isDarkNow())
        CallManager.detach(this)
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        CallManager.onCallAdded(call)
        val snapshot = CallManager.state.value
        if (call.state != Call.STATE_RINGING) {
            runCatching { startActivity(callScreenIntent()) }
        } else if (snapshot.calls.size == 1) {
            val unlocked = isDeviceUnlocked()
            if (!unlocked) {
                wakeScreenBriefly()
            }
            // Show Full Screen InCallActivity when screen is off/locked OR user chose Full Screen mode
            if (!bannerMode || !unlocked) {
                runCatching { startActivity(callScreenIntent()) }
            }
            if (autoAnswerSec > 0) {
                autoAnswerJob?.cancel()
                autoAnswerJob = scope.launch {
                    delay(autoAnswerSec * 1000L)
                    CallManager.answer()
                }
            }
        }
    }

    override fun onCallRemoved(call: Call) {
        autoAnswerJob?.cancel()
        CallManager.onCallRemoved(call)
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        CallManager.onAudioState(audioState.isMuted, audioState.route, audioState.supportedRouteMask)
    }

    private fun isDeviceUnlocked(): Boolean {
        val pm = getSystemService<PowerManager>()
        val km = getSystemService<KeyguardManager>()
        return (pm?.isInteractive ?: true) && !(km?.isKeyguardLocked ?: false)
    }

    private fun isDarkNow(): Boolean = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    @Suppress("DEPRECATION")
    private fun wakeScreenBriefly() {
        runCatching {
            val pm = getSystemService<PowerManager>() ?: return
            val wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "SecureDialer:IncomingWake",
            )
            wl.acquire(4000L)
        }
    }

    private fun render(snapshot: InCallSnapshot) {
        CallRecordingController.sync(this, snapshot)
        val bannerActive = bannerMode && isDeviceUnlocked()
        CallNotificationService.sync(
            context = this,
            snapshot = snapshot,
            bannerWhenUnlocked = bannerActive,
            darkTheme = isDarkNow(),
        )
    }

    private fun callScreenIntent(): Intent =
        Intent(this, InCallActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}
