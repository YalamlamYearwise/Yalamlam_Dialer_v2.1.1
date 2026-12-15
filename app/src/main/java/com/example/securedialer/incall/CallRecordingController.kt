package com.example.securedialer.incall

import android.Manifest
import android.content.Context
import com.example.securedialer.permissions.PermissionHandler
import com.example.securedialer.recording.RecordingService

/** Decides when the recording service runs: only while a call is connected and Auto Recording is on. */
object CallRecordingController {

    @Volatile
    var autoRecord: Boolean = false

    private var attemptedFor: Int? = null

    /** Idempotent. [force] retries once more for the current call, e.g. when the call screen becomes visible. */
    fun sync(context: Context, snapshot: InCallSnapshot, force: Boolean = false) {
        val active = snapshot.calls.firstOrNull { it.active }
        if (snapshot.calls.isEmpty()) {
            attemptedFor = null
            RecordingService.stop(context)
            return
        }
        if (active == null || !autoRecord) return
        if (!PermissionHandler.isGranted(context, Manifest.permission.RECORD_AUDIO)) return
        if (RecordingService.running) return
        if (attemptedFor == active.id && !force) return
        attemptedFor = active.id
        RecordingService.start(context, active.number)
    }
}
