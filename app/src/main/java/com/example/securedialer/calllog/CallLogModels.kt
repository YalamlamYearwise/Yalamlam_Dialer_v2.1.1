package com.example.securedialer.calllog

import android.content.Context
import android.provider.CallLog
import android.text.format.DateUtils
import com.example.securedialer.ip.IpApp

enum class CallKind { INCOMING, OUTGOING, MISSED, REJECTED, VOICEMAIL, BLOCKED, OTHER }

enum class CallFilter(val label: String) {
    ALL("All"),
    MISSED("Missed"),
    RECEIVED("Received"),
    DIALLED("Dialled"),
}

data class CallLogEntry(
    val id: Long,
    val number: String,
    val name: String?,
    val kind: CallKind,
    val timestamp: Long,
    val durationSec: Long,
    val source: CallSource,
)

sealed interface CallSource {
    data class Sim(val slot: Int?) : CallSource
    data class Ip(val app: IpApp) : CallSource
}

val CallSource.tag: String
    get() = when (this) {
        is CallSource.Sim -> slot?.let { "SIM ${it + 1}" } ?: "SIM"
        is CallSource.Ip -> when (app) {
            IpApp.BRILLIANT -> "Brilliant"
            else -> app.label
        }
    }

data class CallGroup(
    val key: String,
    val number: String,
    val name: String?,
    val entries: List<CallLogEntry>,
    val formattedNumber: String = number,
    val formattedTime: String = "",
    val operatorLabel: String? = null,
) {
    val latest: CallLogEntry get() = entries.first()
    val title: String get() = name ?: number.ifEmpty { "Unknown" }
}

data class CallDetail(val group: CallGroup, val history: List<CallLogEntry>)

fun callKey(number: String): String = number.filter { it in '0'..'9' }.takeLast(9)

fun callKindOf(type: Int): CallKind = when (type) {
    CallLog.Calls.INCOMING_TYPE -> CallKind.INCOMING
    CallLog.Calls.OUTGOING_TYPE -> CallKind.OUTGOING
    CallLog.Calls.MISSED_TYPE -> CallKind.MISSED
    CallLog.Calls.REJECTED_TYPE -> CallKind.REJECTED
    CallLog.Calls.VOICEMAIL_TYPE -> CallKind.VOICEMAIL
    CallLog.Calls.BLOCKED_TYPE -> CallKind.BLOCKED
    else -> CallKind.OTHER
}

val CallKind.label: String
    get() = when (this) {
        CallKind.INCOMING -> "Incoming"
        CallKind.OUTGOING -> "Outgoing"
        CallKind.MISSED -> "Missed"
        CallKind.REJECTED -> "Declined"
        CallKind.VOICEMAIL -> "Voicemail"
        CallKind.BLOCKED -> "Blocked"
        CallKind.OTHER -> "Call"
    }

val CallKind.glyph: String
    get() = when (this) {
        CallKind.INCOMING, CallKind.MISSED -> "\u2199"
        CallKind.OUTGOING -> "\u2197"
        CallKind.REJECTED, CallKind.BLOCKED -> "\u2715"
        CallKind.VOICEMAIL -> "\u25C9"
        CallKind.OTHER -> "\u2022"
    }

fun formatDuration(seconds: Long): String = when {
    seconds <= 0 -> "Not connected"
    seconds < 60 -> "${seconds}s"
    seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
    else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
}

fun formatCallTime(context: Context, timestamp: Long): String = when {
    DateUtils.isToday(timestamp) ->
        DateUtils.formatDateTime(context, timestamp, DateUtils.FORMAT_SHOW_TIME)
    DateUtils.isToday(timestamp + DateUtils.DAY_IN_MILLIS) -> "Yesterday"
    else -> DateUtils.formatDateTime(
        context, timestamp, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH,
    )
}

fun formatCallDateTime(context: Context, timestamp: Long): String =
    DateUtils.formatDateTime(
        context,
        timestamp,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
    )
