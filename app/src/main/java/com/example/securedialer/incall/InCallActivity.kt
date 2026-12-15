package com.example.securedialer.incall

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.telecom.Call as TelecomCall
import android.telecom.CallAudioState
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securedialer.calllog.callKey
import com.example.securedialer.contacts.Contact
import com.example.securedialer.contacts.ContactNumber
import com.example.securedialer.contacts.ContactsRepository
import com.example.securedialer.dialer.ui.Dialpad
import com.example.securedialer.permissions.PermissionHandler
import com.example.securedialer.recording.RecordingService
import com.example.securedialer.security.DialIntentFactory
import com.example.securedialer.security.PhoneNumberSanitizer
import com.example.securedialer.settings.RecordingSettings
import com.example.securedialer.settings.SettingsRepository
import com.example.securedialer.settings.ThemeMode
import com.example.securedialer.ui.common.Avatar
import com.example.securedialer.ui.common.DialpadGlyph
import com.example.securedialer.ui.common.GlassSearchField
import com.example.securedialer.ui.common.MessageGlyph
import com.example.securedialer.ui.common.MicGlyph
import com.example.securedialer.ui.common.PauseGlyph
import com.example.securedialer.ui.common.RecordWaveGlyph
import com.example.securedialer.ui.common.RefreshOnResume
import com.example.securedialer.ui.common.SpeakerGlyph
import com.example.securedialer.ui.common.tryStartActivity
import com.example.securedialer.ui.theme.GlassBackground
import com.example.securedialer.ui.theme.SecureDialerTheme
import com.example.securedialer.ui.theme.glass
import com.example.securedialer.ui.theme.glassSurface
import com.example.securedialer.util.BdNumberUtils
import com.example.securedialer.util.OperatorBadge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class InCallActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        enableEdgeToEdge()
        handle(intent)
        setContent {
            val prefsRepo = remember { SettingsRepository(applicationContext) }
            val prefs by prefsRepo.settings.collectAsState(initial = RecordingSettings())
            val systemDark = isSystemInDarkTheme()
            val dark = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            SecureDialerTheme(darkTheme = dark) {
                val snapshot by CallManager.state.collectAsStateWithLifecycle()
                LaunchedEffect(snapshot.calls.isEmpty()) { if (snapshot.calls.isEmpty()) finish() }
                RefreshOnResume { CallRecordingController.sync(applicationContext, CallManager.state.value, force = true) }
                GlassBackground(Modifier.fillMaxSize()) {
                    snapshot.primary?.let { call ->
                        PremiumInCallScreen(
                            call = call,
                            snapshot = snapshot,
                            prefs = prefs,
                            onMinimize = { moveTaskToBack(true) },
                            onSaveNote = { key, text ->
                                CoroutineScope(Dispatchers.IO).launch { prefsRepo.setCallerNote(key, text) }
                            },
                            modifier = Modifier.systemBarsPadding(),
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_ANSWER, false) == true) {
            CallManager.answer()
            intent.removeExtra(EXTRA_ANSWER)
        }
    }

    companion object {
        const val EXTRA_ANSWER = "answer"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PremiumInCallScreen(
    call: CallInfo,
    snapshot: InCallSnapshot,
    prefs: RecordingSettings,
    onMinimize: () -> Unit,
    onSaveNote: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val g = MaterialTheme.glass
    val cs = MaterialTheme.colorScheme

    var showKeypad by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showAddCallDialog by remember { mutableStateOf(false) }
    var showContactsSheet by remember { mutableStateOf(false) }
    var showRejectSms by remember { mutableStateOf(false) }
    var showAudioRouteSheet by remember { mutableStateOf(false) }
    var recordingNow by remember { mutableStateOf(RecordingService.running) }

    val pm = remember { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    val wakeLock = remember {
        if (pm != null && pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
            @Suppress("DEPRECATION")
            pm.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "YalamlamDialer:InCallProximity")
        } else null
    }
    val useProximity = !snapshot.speaker && !snapshot.bluetooth && !snapshot.wiredHeadset && !showKeypad && snapshot.calls.isNotEmpty()
    DisposableEffect(useProximity) {
        if (useProximity && wakeLock != null && !wakeLock.isHeld) {
            runCatching { wakeLock.acquire(3 * 60 * 60 * 1000L) }
        } else if (!useProximity && wakeLock != null && wakeLock.isHeld) {
            runCatching { wakeLock.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY) }
        }
        onDispose {
            if (wakeLock != null && wakeLock.isHeld) {
                runCatching { wakeLock.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY) }
            }
        }
    }

    LaunchedEffect(call.id, call.state) {
        while (true) {
            recordingNow = RecordingService.running
            delay(400)
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) recordingNow = RecordingService.start(context, call.number)
    }

    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(call.id, call.state, call.connectTimeMs) {
        while (call.active && call.connectTimeMs > 0) {
            elapsed = (System.currentTimeMillis() - call.connectTimeMs) / 1000
            delay(1000)
        }
    }

    val status = when {
        call.ringing -> "Incoming SIM call"
        call.active -> "%02d:%02d".format(elapsed / 60, elapsed % 60)
        call.isHold -> "On hold"
        call.state == TelecomCall.STATE_DISCONNECTING || call.state == TelecomCall.STATE_DISCONNECTED -> "Ending\u2026"
        else -> "Calling\u2026"
    }

    val key = callKey(call.number)
    val existingNote = prefs.callerNotes[key].orEmpty()
    val waiting = snapshot.waitingCall
    val secondary = snapshot.secondaryCall

    val formattedNumber = remember(call.number) { BdNumberUtils.formatDisplay(call.number) }
    val displayTitle = when {
        call.isConference && call.childrenCount > 0 -> call.title
        call.name != null -> call.name
        else -> formattedNumber.ifEmpty { "Unknown" }
    }

    Column(
        modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onMinimize) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Minimize to banner", tint = cs.onSurface)
            }
            Spacer(Modifier.weight(1f))
            Text("Yalamlam Dialer", fontSize = 12.sp, color = cs.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
        }

        if (waiting != null) {
            val waitTitle = waiting.name ?: BdNumberUtils.formatDisplay(waiting.number).ifEmpty { "Unknown" }
            Column(
                Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(22.dp), elevation = 0.dp).padding(14.dp),
            ) {
                Text("Call waiting", fontSize = 11.sp, color = cs.primary, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(waitTitle, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = CallManager::holdAndAnswer,
                        colors = ButtonDefaults.buttonColors(containerColor = g.call, contentColor = g.onCall),
                        modifier = Modifier.weight(1f),
                    ) { Text("Hold & Answer", fontSize = 11.sp, maxLines = 1) }
                    FilledTonalButton(onClick = CallManager::endCurrentAndAnswer, modifier = Modifier.weight(1f)) {
                        Text("End & Answer", fontSize = 11.sp, maxLines = 1)
                    }
                    OutlinedButton(onClick = CallManager::declineWaiting) {
                        Text("Decline", fontSize = 11.sp, color = g.missed)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        } else if (secondary != null) {
            val secTitle = secondary.name ?: BdNumberUtils.formatDisplay(secondary.number).ifEmpty { "Unknown" }
            Row(
                Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(20.dp), elevation = 0.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (secondary.isHold) "ON HOLD" else "OTHER CALL", fontSize = 10.sp, color = cs.primary)
                    Text(secTitle, fontSize = 14.sp, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = CallManager::swapCalls) { Text("Swap", color = cs.secondary) }
                if (call.canMerge) {
                    TextButton(onClick = CallManager::mergeCalls) { Text("Merge", color = g.call) }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Spacer(Modifier.height(12.dp))

        Box(
            Modifier
                .size(92.dp)
                .clip(CircleShape)
                .border(1.5.dp, Brush.linearGradient(listOf(cs.primary, cs.primary.copy(alpha = 0.25f))), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Avatar(displayTitle, null, 84.dp) }

        Spacer(Modifier.height(16.dp))

        if (call.name != null && call.number.isNotEmpty()) {
            Text(displayTitle, fontSize = 27.sp, fontWeight = FontWeight.Light, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                Text(formattedNumber, color = cs.onSurfaceVariant, fontSize = 15.sp)
                OperatorBadge(number = call.number, fontSize = 10.sp)
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                Text(displayTitle, fontSize = 26.sp, fontWeight = FontWeight.Light, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (call.number.isNotEmpty()) {
                    OperatorBadge(number = call.number, fontSize = 10.sp)
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            if (recordingNow) "$status \u00B7 Recording" else status,
            color = if (recordingNow) g.missed else cs.primary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )

        Spacer(Modifier.weight(1f))

        if (call.ringing && waiting == null) {
            TextButton(onClick = { showRejectSms = true }) {
                MessageGlyph(Modifier.size(16.dp), color = cs.primary)
                Spacer(Modifier.width(6.dp))
                Text("Reject with message", color = cs.primary)
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.padding(bottom = 36.dp), horizontalArrangement = Arrangement.spacedBy(72.dp)) {
                RoundCallButton("Decline", g.missed, Color.White, rotate = 135f) { CallManager.endPrimary() }
                RoundCallButton("Answer", g.call, g.onCall) { CallManager.answer() }
            }
        } else {
            if (showKeypad) {
                Dialpad(onKey = CallManager::playDtmf, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(18.dp))
            } else {
                val holdEnabled = call.canHold || call.isHold
                Column(
                    Modifier
                        .fillMaxWidth()
                        .glassSurface(RoundedCornerShape(28.dp), elevation = 0.dp)
                        .padding(vertical = 16.dp, horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        CallGridAction(
                            label = if (recordingNow) "Stop Rec" else "Record",
                            active = recordingNow,
                            activeColor = g.missed,
                            onClick = {
                                if (recordingNow) {
                                    RecordingService.stop(context)
                                    recordingNow = false
                                } else if (PermissionHandler.isGranted(context, Manifest.permission.RECORD_AUDIO)) {
                                    recordingNow = RecordingService.start(context, call.number)
                                } else {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                        ) { RecordWaveGlyph(Modifier.size(24.dp), color = if (recordingNow) g.missed else cs.onSurface) }

                        CallGridAction(
                            label = if (call.isHold) "Resume" else "Hold",
                            active = call.isHold,
                            enabled = holdEnabled,
                            onClick = CallManager::toggleHold,
                        ) { PauseGlyph(Modifier.size(20.dp), color = if (call.isHold) cs.primary else cs.onSurface) }

                        CallGridAction(
                            label = if (secondary != null) "Swap" else "Add call",
                            active = secondary != null,
                            onClick = {
                                if (secondary != null) CallManager.swapCalls() else showAddCallDialog = true
                            },
                        ) { Icon(Icons.Default.Add, contentDescription = null, tint = cs.onSurface, modifier = Modifier.size(24.dp)) }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        CallGridAction(
                            label = "Notes",
                            active = existingNote.isNotEmpty(),
                            onClick = { showNoteDialog = true },
                        ) { Icon(Icons.Default.Edit, contentDescription = null, tint = if (existingNote.isNotEmpty()) cs.primary else cs.onSurface, modifier = Modifier.size(22.dp)) }

                        CallGridAction(
                            label = if (snapshot.muted) "Unmute" else "Mute",
                            active = snapshot.muted,
                            onClick = CallManager::toggleMute,
                        ) { MicGlyph(muted = snapshot.muted, modifier = Modifier.size(24.dp), color = if (snapshot.muted) cs.primary else cs.onSurface) }

                        CallGridAction(
                            label = if (secondary != null && call.canMerge) "Merge" else "Contacts",
                            active = false,
                            onClick = {
                                if (secondary != null && call.canMerge) CallManager.mergeCalls() else showContactsSheet = true
                            },
                        ) { Icon(Icons.Default.Person, contentDescription = null, tint = cs.onSurface, modifier = Modifier.size(24.dp)) }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }

            val audioLabel = when {
                snapshot.bluetooth -> "Bluetooth"
                snapshot.speaker -> "Speaker"
                snapshot.wiredHeadset -> "Headset"
                snapshot.hasBluetooth -> "Audio"
                else -> "Speaker"
            }
            val audioActive = snapshot.speaker || snapshot.bluetooth || snapshot.wiredHeadset

            Row(
                Modifier.fillMaxWidth().padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomPillAction("Keypad", active = showKeypad, onClick = { showKeypad = !showKeypad }) {
                    DialpadGlyph(Modifier.size(24.dp), color = if (showKeypad) cs.primary else cs.onSurface)
                }
                RoundCallButton("End call", g.missed, Color.White, rotate = 135f) {
                    if (recordingNow) RecordingService.stop(context)
                    CallManager.endPrimary()
                }
                BottomPillAction(audioLabel, active = audioActive, onClick = {
                    if (snapshot.hasBluetooth || snapshot.hasWiredHeadset) showAudioRouteSheet = true
                    else CallManager.toggleSpeaker()
                }) {
                    SpeakerGlyph(Modifier.size(24.dp), color = if (audioActive) cs.primary else cs.onSurface)
                }
            }
        }
    }

    if (showAudioRouteSheet) {
        ModalBottomSheet(onDismissRequest = { showAudioRouteSheet = false }) {
            Text("Audio output", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            if (snapshot.hasBluetooth) {
                AudioRouteRow("Bluetooth", snapshot.bluetooth) {
                    CallManager.setAudioRouteMode(CallAudioState.ROUTE_BLUETOOTH)
                    showAudioRouteSheet = false
                }
            }
            AudioRouteRow("Speaker", snapshot.speaker) {
                CallManager.setAudioRouteMode(CallAudioState.ROUTE_SPEAKER)
                showAudioRouteSheet = false
            }
            if (snapshot.hasWiredHeadset) {
                AudioRouteRow("Wired headset", snapshot.wiredHeadset) {
                    CallManager.setAudioRouteMode(CallAudioState.ROUTE_WIRED_HEADSET)
                    showAudioRouteSheet = false
                }
            } else {
                AudioRouteRow("Phone earpiece", !snapshot.speaker && !snapshot.bluetooth) {
                    CallManager.setAudioRouteMode(CallAudioState.ROUTE_EARPIECE)
                    showAudioRouteSheet = false
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showNoteDialog) {
        var noteText by remember(existingNote) { mutableStateOf(existingNote) }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Call note ($displayTitle)") },
            text = { OutlinedTextField(value = noteText, onValueChange = { noteText = it }, label = { Text("Quick note") }, minLines = 3) },
            confirmButton = {
                TextButton(onClick = {
                    if (key.isNotEmpty()) onSaveNote(key, noteText)
                    showNoteDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") } },
        )
    }

    if (showAddCallDialog) {
        var addNum by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCallDialog = false },
            title = { Text("Add call") },
            text = {
                OutlinedTextField(
                    value = addNum,
                    onValueChange = { addNum = PhoneNumberSanitizer.filterTyping(it) },
                    label = { Text("Enter number") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(enabled = PhoneNumberSanitizer.isValid(addNum), onClick = {
                    showAddCallDialog = false
                    DialIntentFactory.call(addNum)?.let { context.tryStartActivity(it) }
                }) { Text("Call") }
            },
            dismissButton = { TextButton(onClick = { showAddCallDialog = false }) { Text("Cancel") } },
        )
    }

    if (showContactsSheet) {
        var contacts by remember { mutableStateOf<List<Contact>>(emptyList()) }
        var q by remember { mutableStateOf("") }
        LaunchedEffect(Unit) { contacts = withContext(Dispatchers.IO) { ContactsRepository(context).load().orEmpty() } }
        val filtered = remember(contacts, q) {
            if (q.isBlank()) contacts.take(40)
            else contacts.filter { it.name.contains(q, ignoreCase = true) || it.phones.any { p -> p.raw.contains(q) } }.take(40)
        }
        ModalBottomSheet(onDismissRequest = { showContactsSheet = false }) {
            Column(Modifier.padding(horizontal = 16.dp).height(420.dp)) {
                Text("Contacts", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp))
                GlassSearchField(value = q, onValueChange = { q = it }, placeholder = "Search contacts")
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.weight(1f)) {
                    items(filtered, key = { it.id }) { c ->
                        ListItem(
                            headlineContent = { Text(c.name) },
                            supportingContent = { c.primary?.let { Text(BdNumberUtils.formatDisplay(it.raw)) } },
                            leadingContent = { Avatar(c.name, c.photoUri, 36.dp) },
                            modifier = Modifier.clickable { showContactsSheet = false },
                        )
                    }
                }
            }
        }
    }

    if (showRejectSms) {
        ModalBottomSheet(onDismissRequest = { showRejectSms = false }) {
            Text("Reject with SMS", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            prefs.quickRejectMessages.forEach { msg ->
                ListItem(
                    headlineContent = { Text(msg) },
                    modifier = Modifier.clickable {
                        showRejectSms = false
                        CallManager.endPrimary()
                        ContactNumber.dialable(call.number)?.let { dialable ->
                            val sms = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", dialable, null)).apply {
                                putExtra("sms_body", msg)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.tryStartActivity(sms)
                        }
                    },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AudioRouteRow(label: String, selected: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        trailingContent = if (selected) { { Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) } } else null,
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun CallGridAction(
    label: String,
    active: Boolean,
    enabled: Boolean = true,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier
            .width(84.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (active) activeColor.copy(alpha = 0.22f) else cs.surfaceVariant.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 12.sp, color = if (active) activeColor else cs.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun BottomPillAction(label: String, active: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(if (active) cs.primaryContainer else cs.surfaceVariant.copy(alpha = 0.6f))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 11.sp, color = cs.onSurfaceVariant)
    }
}

@Composable
private fun RoundCallButton(label: String, container: Color, content: Color, rotate: Float = 0f, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(container)
                .clickable(onClickLabel = label, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Call, contentDescription = label, tint = content, modifier = Modifier.size(30.dp).rotate(rotate))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
