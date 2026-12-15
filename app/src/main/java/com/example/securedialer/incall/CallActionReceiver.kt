package com.example.securedialer.incall

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_ANSWER -> CallManager.answer()
            ACTION_END -> CallManager.endPrimary()
            ACTION_HOLD_AND_ANSWER -> CallManager.holdAndAnswer()
            ACTION_DECLINE_WAITING -> CallManager.declineWaiting()
            ACTION_MUTE_TOGGLE -> CallManager.toggleMute()
        }
    }

    companion object {
        const val ACTION_ANSWER = "com.example.securedialer.action.ANSWER_CALL"
        const val ACTION_END = "com.example.securedialer.action.END_CALL"
        const val ACTION_HOLD_AND_ANSWER = "com.example.securedialer.action.HOLD_AND_ANSWER"
        const val ACTION_DECLINE_WAITING = "com.example.securedialer.action.DECLINE_WAITING"
        const val ACTION_MUTE_TOGGLE = "com.example.securedialer.action.MUTE_TOGGLE"
    }
}
