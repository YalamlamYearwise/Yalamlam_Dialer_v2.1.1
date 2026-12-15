package com.example.securedialer.incall

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.content.getSystemService

object Notifications {
    const val CHANNEL_CALLS = "calls_ongoing"
    const val CHANNEL_INCOMING = "calls_incoming"
    const val CHANNEL_RECORDING = "recording"
    const val ID_CALL = 1001
    const val ID_RECORDING = 1002

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService<NotificationManager>() ?: return
        val incoming = NotificationChannel(CHANNEL_INCOMING, "Incoming calls", NotificationManager.IMPORTANCE_HIGH).apply {
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
        }
        val ongoing = NotificationChannel(CHANNEL_CALLS, "Ongoing calls", NotificationManager.IMPORTANCE_HIGH).apply {
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
        }
        val rec = NotificationChannel(CHANNEL_RECORDING, "Call recording", NotificationManager.IMPORTANCE_LOW)
        nm.createNotificationChannel(incoming)
        nm.createNotificationChannel(ongoing)
        nm.createNotificationChannel(rec)
    }
}
