package com.example.securedialer.incall

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Foreground phoneCall service required by Android 12-15 so CallStyle notifications,
 * Magic Capsule / status-bar call chips, and Hang-up notification actions stay alive reliably.
 */
class CallNotificationService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == ACTION_STOP) {
            stopCleanly()
            return START_NOT_STICKY
        }

        Notifications.ensureChannels(this)

        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Unknown" }
        val subtitle = intent.getStringExtra(EXTRA_SUBTITLE).orEmpty()
        val isRinging = intent.getBooleanExtra(EXTRA_RINGING, false)
        val isWaiting = intent.getBooleanExtra(EXTRA_WAITING, false)
        val isActive = intent.getBooleanExtra(EXTRA_ACTIVE, false)
        val isMuted = intent.getBooleanExtra(EXTRA_MUTED, false)
        val connectTime = intent.getLongExtra(EXTRA_CONNECT_TIME, 0L)
        val bannerWhenUnlocked = intent.getBooleanExtra(EXTRA_BANNER_MODE, true)
        val darkTheme = intent.getBooleanExtra(EXTRA_DARK_THEME, false)

        val notification = buildNotification(
            title = title,
            subtitle = subtitle,
            isRinging = isRinging,
            isWaiting = isWaiting,
            isActive = isActive,
            isMuted = isMuted,
            connectTime = connectTime,
            bannerWhenUnlocked = bannerWhenUnlocked,
            darkTheme = darkTheme,
        )

        val startedFg = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    Notifications.ID_CALL,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL,
                )
            } else {
                startForeground(Notifications.ID_CALL, notification)
            }
            true
        } catch (_: Exception) {
            false
        }

        if (!startedFg) {
            postFallbackNotification(notification)
        }
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun postFallbackNotification(notification: Notification) {
        runCatching { NotificationManagerCompat.from(this).notify(Notifications.ID_CALL, notification) }
    }

    private fun stopCleanly() {
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        runCatching { NotificationManagerCompat.from(this).cancel(Notifications.ID_CALL) }
        stopSelf()
    }

    private fun buildNotification(
        title: String,
        subtitle: String,
        isRinging: Boolean,
        isWaiting: Boolean,
        isActive: Boolean,
        isMuted: Boolean,
        connectTime: Long,
        bannerWhenUnlocked: Boolean,
        darkTheme: Boolean,
    ): Notification {
        val channelId = if (isRinging) Notifications.CHANNEL_INCOMING else Notifications.CHANNEL_CALLS
        val person = Person.Builder().setName(title).build()
        val openIntent = PendingIntent.getActivity(this, 0, callScreenIntent(false), FLAGS)

        val answerIntent = when {
            isWaiting -> action(CallActionReceiver.ACTION_HOLD_AND_ANSWER, 5)
            bannerWhenUnlocked -> action(CallActionReceiver.ACTION_ANSWER, 2)
            else -> PendingIntent.getActivity(this, 2, callScreenIntent(true), FLAGS)
        }
        val declineIntent = if (isWaiting) {
            action(CallActionReceiver.ACTION_DECLINE_WAITING, 6)
        } else {
            action(CallActionReceiver.ACTION_END, 1)
        }

        val accentColor = if (darkTheme) 0xFF141822.toInt() else 0xFF14A76C.toInt()

        return try {
            val style = if (isRinging) {
                NotificationCompat.CallStyle.forIncomingCall(person, declineIntent, answerIntent)
            } else {
                NotificationCompat.CallStyle.forOngoingCall(person, action(CallActionReceiver.ACTION_END, 3))
            }
            val builder = NotificationCompat.Builder(this, channelId)
                .setSmallIcon(android.R.drawable.stat_sys_phone_call)
                .setContentTitle(title)
                .setContentText(subtitle)
                .setContentIntent(openIntent)
                .setColor(accentColor)
                .setOngoing(true)
                .setOnlyAlertOnce(!isRinging)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setStyle(style)

            if (isActive && connectTime > 0L) {
                builder.setWhen(connectTime)
                builder.setUsesChronometer(true)
                builder.addAction(
                    0,
                    if (isMuted) "Unmute" else "Mute",
                    action(CallActionReceiver.ACTION_MUTE_TOGGLE, 4),
                )
            }
            if (isRinging && !bannerWhenUnlocked) {
                builder.setFullScreenIntent(openIntent, true)
            }
            builder.build()
        } catch (_: Exception) {
            // Safe fallback if CallStyle is rejected by OEM restrictions
            val fb = NotificationCompat.Builder(this, channelId)
                .setSmallIcon(android.R.drawable.stat_sys_phone_call)
                .setContentTitle(title)
                .setContentText(subtitle)
                .setContentIntent(openIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            if (isRinging) {
                fb.addAction(0, "Decline", declineIntent)
                fb.addAction(0, "Answer", answerIntent)
            } else {
                fb.addAction(0, "Hang up", action(CallActionReceiver.ACTION_END, 3))
                fb.addAction(0, if (isMuted) "Unmute" else "Mute", action(CallActionReceiver.ACTION_MUTE_TOGGLE, 4))
            }
            fb.build()
        }
    }

    private fun action(action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            this,
            code,
            Intent(this, CallActionReceiver::class.java).setAction(action).setPackage(packageName),
            FLAGS,
        )

    private fun callScreenIntent(answer: Boolean): Intent =
        Intent(this, InCallActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(InCallActivity.EXTRA_ANSWER, answer)

    companion object {
        private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        private const val ACTION_STOP = "com.example.securedialer.action.STOP_CALL_NOTIF"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_SUBTITLE = "subtitle"
        private const val EXTRA_RINGING = "ringing"
        private const val EXTRA_WAITING = "waiting"
        private const val EXTRA_ACTIVE = "active"
        private const val EXTRA_MUTED = "muted"
        private const val EXTRA_CONNECT_TIME = "connect_time"
        private const val EXTRA_BANNER_MODE = "banner_mode"
        private const val EXTRA_DARK_THEME = "dark_theme"

        fun sync(
            context: Context,
            snapshot: InCallSnapshot,
            bannerWhenUnlocked: Boolean,
            darkTheme: Boolean,
        ) {
            val waiting = snapshot.waitingCall
            val call = waiting ?: snapshot.primary
            if (call == null) {
                runCatching {
                    context.startService(Intent(context, CallNotificationService::class.java).setAction(ACTION_STOP))
                }
                runCatching { NotificationManagerCompat.from(context).cancel(Notifications.ID_CALL) }
                return
            }

            val isWaiting = waiting != null
            val subtitle = when {
                isWaiting -> "Call waiting - Hold & answer"
                call.ringing -> if (call.name != null && call.number.isNotEmpty()) "Incoming \u00B7 ${call.number}" else "Incoming SIM call"
                call.isHold -> "On hold"
                call.active -> if (call.name != null && call.number.isNotEmpty()) "Ongoing \u00B7 ${call.number}" else "Ongoing call"
                else -> "Calling\u2026"
            }

            val i = Intent(context, CallNotificationService::class.java)
                .putExtra(EXTRA_TITLE, call.title)
                .putExtra(EXTRA_SUBTITLE, subtitle)
                .putExtra(EXTRA_RINGING, call.ringing)
                .putExtra(EXTRA_WAITING, isWaiting)
                .putExtra(EXTRA_ACTIVE, call.active)
                .putExtra(EXTRA_MUTED, snapshot.muted)
                .putExtra(EXTRA_CONNECT_TIME, call.connectTimeMs)
                .putExtra(EXTRA_BANNER_MODE, bannerWhenUnlocked)
                .putExtra(EXTRA_DARK_THEME, darkTheme)

            runCatching { ContextCompat.startForegroundService(context, i) }
                .onFailure { runCatching { context.startService(i) } }
        }
    }
}
