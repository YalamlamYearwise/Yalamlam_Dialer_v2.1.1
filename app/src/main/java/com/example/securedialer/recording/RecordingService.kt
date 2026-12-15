package com.example.securedialer.recording

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.securedialer.incall.Notifications
import com.example.securedialer.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Microphone foreground service that owns the [CallRecorder] while a call is active. */
class RecordingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recorder: CallRecorder? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            finishRecording()
            return START_NOT_STICKY
        }
        Notifications.ensureChannels(this)
        try {
            ServiceCompat.startForeground(
                this, Notifications.ID_RECORDING, notification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } catch (e: Exception) {
            // Not allowed to start a microphone service from here right now.
            running = false
            stopSelf()
            return START_NOT_STICKY
        }
        running = true
        val number = intent?.getStringExtra(EXTRA_NUMBER)
        val appContext = applicationContext
        scope.launch {
            val settings = SettingsRepository(appContext).current()
            val r = recorder ?: CallRecorder(appContext).also { recorder = it }
            if (!r.start(settings, number)) {
                running = false
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun finishRecording() {
        scope.launch {
            recorder?.stop()
            recorder = null
            running = false
            ServiceCompat.stopForeground(this@RecordingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        recorder?.stop()
        recorder = null
        running = false
        scope.cancel()
        super.onDestroy()
    }

    private fun notification(): Notification =
        NotificationCompat.Builder(this, Notifications.CHANNEL_RECORDING)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Recording call")
            .setContentText("Saved on this device only")
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()

    companion object {
        private const val ACTION_STOP = "com.example.securedialer.action.STOP_RECORDING"
        private const val EXTRA_NUMBER = "number"

        @Volatile
        var running: Boolean = false
            private set

        /** Best effort: Android may refuse a microphone service started from the background. */
        fun start(context: Context, number: String?): Boolean = try {
            val i = Intent(context, RecordingService::class.java).putExtra(EXTRA_NUMBER, number)
            ContextCompat.startForegroundService(context, i)
            true
        } catch (e: Exception) {
            false
        }

        fun stop(context: Context) {
            if (!running) return
            runCatching {
                context.startService(Intent(context, RecordingService::class.java).setAction(ACTION_STOP))
            }
        }
    }
}
