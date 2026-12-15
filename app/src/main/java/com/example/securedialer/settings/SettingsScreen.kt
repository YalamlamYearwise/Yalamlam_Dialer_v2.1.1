package com.example.securedialer.settings

import android.Manifest
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.telecom.TelecomManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.securedialer.permissions.PermissionHandler
import com.example.securedialer.security.PhoneNumberSanitizer
import com.example.securedialer.sim.SimInfo
import com.example.securedialer.ui.common.RefreshOnResume
import com.example.securedialer.ui.common.tryStartActivity
import com.example.securedialer.ui.theme.glass
import com.example.securedialer.ui.theme.glassSurface

private enum class SettingsSubPage { MAIN, CALL_MGMT, AUDIO, CARRIER, RECORDING }

@Composable
fun SettingsScreen(
    sims: List<SimInfo>,
    onBack: () -> Unit,
    onOpenRecordings: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val vm: SettingsViewModel = viewModel()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val g = MaterialTheme.glass

    var subPage by remember { mutableStateOf(SettingsSubPage.MAIN) }
    BackHandler {
        if (subPage != SettingsSubPage.MAIN) subPage = SettingsSubPage.MAIN else onBack()
    }

    var roleTick by remember { mutableIntStateOf(0) }
    RefreshOnResume { roleTick++ }
    val isDialer = remember(roleTick) { RoleHelper.isDefaultDialer(context) }
    val canFullScreen = remember(roleTick) { PermissionHandler.canUseFullScreenIntent(context) }

    var showConsent by remember { mutableStateOf(false) }
    var showRestricted by remember { mutableStateOf(false) }
    var showMergeDialog by remember { mutableStateOf(false) }
    var showNotifDialog by remember { mutableStateOf(false) }
    var showDefaultSimDialog by remember { mutableStateOf(false) }
    var showAutoAnswerDialog by remember { mutableStateOf(false) }
    var showRespondSmsDialog by remember { mutableStateOf(false) }
    var showSpeedDialDialog by remember { mutableStateOf(false) }
    var editSpeedDigit by remember { mutableStateOf<Int?>(null) }

    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { roleTick++ }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.RECORD_AUDIO] == true || PermissionHandler.isGranted(context, Manifest.permission.RECORD_AUDIO)) {
            vm.setAutoRecord(true)
        } else {
            onMessage("Microphone permission is required to record calls")
        }
    }
    val treeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
                vm.setSdTree(uri.toString())
            }.onFailure { onMessage("That folder can't be used for recordings") }
        }
    }

    fun openCarrierCallSettings() {
        val opened = context.tryStartActivity(Intent(TelecomManager.ACTION_SHOW_CALL_SETTINGS)) ||
            context.tryStartActivity(Intent("com.android.phone.CallFeaturesSetting"))
        if (!opened) onMessage("Carrier call settings unavailable on this device")
    }

    val pageTitle = when (subPage) {
        SettingsSubPage.MAIN -> "Settings"
        SettingsSubPage.CALL_MGMT -> "Call management"
        SettingsSubPage.AUDIO -> "Audio & ringtone"
        SettingsSubPage.CARRIER -> "SIM carrier settings"
        SettingsSubPage.RECORDING -> "Recording & storage"
    }

    Column(modifier.fillMaxSize().systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                if (subPage != SettingsSubPage.MAIN) subPage = SettingsSubPage.MAIN else onBack()
            }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text(pageTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Light)
        }

        when (subPage) {
            SettingsSubPage.MAIN -> {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Section(if (isDialer) "DEFAULT PHONE ACTIVE" else "DEFAULT PHONE & PERMISSIONS") {
                            if (isDialer) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = g.call, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Yalamlam Dialer handles SIM calls & blocking", fontSize = 13.sp, color = g.call)
                                }
                            } else {
                                Text("Set as default phone app for custom call screen, ringing & call blocking.", fontSize = 13.sp, color = cs.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        val i = RoleHelper.dialerRequestIntent(context)
                                        if (i == null) showRestricted = true else roleLauncher.launch(i)
                                    }) { Text("Set default phone") }
                                    FilledTonalButton(onClick = { showRestricted = true }) { Text("Restricted fix") }
                                }
                            }
                            if (!canFullScreen) {
                                Spacer(Modifier.height(8.dp))
                                FilledTonalButton(onClick = {
                                    if (!PermissionHandler.openFullScreenIntentSettings(context)) {
                                        PermissionHandler.openAppSettings(context)
                                    }
                                }) { Text("Allow full-screen incoming calls") }
                            }
                        }
                    }

                    item {
                        Section("CALLING & AUDIO") {
                            val simSummary = if (settings.defaultSimSlot < 0) "Ask" else "SIM ${settings.defaultSimSlot + 1}"
                            SettingNavRow("Call management", "${settings.mergeCallLog.label} \u00B7 $simSummary") {
                                subPage = SettingsSubPage.CALL_MGMT
                            }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            SettingNavRow("Audio, vibration & ringtone", if (settings.vibrateOnCallEnd) "Haptics on" else "Muted") {
                                subPage = SettingsSubPage.AUDIO
                            }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            SettingNavRow("SIM carrier settings", "Forwarding, Call waiting, Barring") {
                                subPage = SettingsSubPage.CARRIER
                            }
                        }
                    }

                    item {
                        Section("RECORDING & STORAGE") {
                            SettingNavRow("Call recording & storage", if (settings.autoRecord) "Auto ON \u00B7 ${settings.mode.label}" else settings.mode.label) {
                                subPage = SettingsSubPage.RECORDING
                            }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            SettingNavRow("Call recordings manager", "Play, rename, export") { onOpenRecordings() }
                        }
                    }

                    item {
                        Section("APPEARANCE") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeMode.entries.forEach { mode ->
                                    val selected = settings.themeMode == mode
                                    val shortLabel = when (mode) {
                                        ThemeMode.SYSTEM -> "System"
                                        ThemeMode.DARK -> "Dark"
                                        ThemeMode.LIGHT -> "Light"
                                    }
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(50))
                                            .background(if (selected) cs.primaryContainer else Color.Transparent)
                                            .then(if (selected) Modifier else Modifier.glassSurface(RoundedCornerShape(50), 0.dp))
                                            .clickable { vm.setTheme(mode) }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(shortLabel, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }

            SettingsSubPage.CALL_MGMT -> {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Section("GENERAL") {
                            SettingNavRow("Merge call log", settings.mergeCallLog.label) { showMergeDialog = true }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            SettingNavRow("Call notification after unlocking", settings.callNotifMode.label) { showNotifDialog = true }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            val defSimName = sims.firstOrNull { it.slotIndex == settings.defaultSimSlot }?.label ?: "Not set (ask every time)"
                            SettingNavRow("Default calling SIM", defSimName) { showDefaultSimDialog = true }
                        }
                    }
                    item {
                        Section("OTHER") {
                            SettingNavRow("Respond with text", "${settings.quickRejectMessages.size} templates") { showRespondSmsDialog = true }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            SettingNavRow("Speed dial", "Long-press keys 2-9") { showSpeedDialDialog = true }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            val autoAnsLabel = if (settings.autoAnswerSec <= 0) "Disabled" else "After ${settings.autoAnswerSec}s"
                            SettingNavRow("Auto-answer calls", autoAnsLabel) { showAutoAnswerDialog = true }
                        }
                    }
                }
            }

            SettingsSubPage.AUDIO -> {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Section("RINGTONE & HAPTICS") {
                            SettingNavRow("Ringtone", "System ringtone") {
                                val i = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                                }
                                if (!context.tryStartActivity(i)) onMessage("Ringtone picker unavailable")
                            }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            SettingSwitchRow("Escalating ringtone", "Gradually increase ringtone volume", settings.escalatingRingtone, vm::setEscalatingRingtone)
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            SettingSwitchRow("Dialpad tones", "Play DTMF tone on keypress", settings.dialpadTones, vm::setDialpadTones)
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            SettingSwitchRow("Vibrate on keypress", "Tactile feedback when dialing", settings.vibrateOnKeypress, vm::setVibrateOnKeypress)
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            SettingSwitchRow("Vibrate on call end", "Haptic pulse when call disconnects", settings.vibrateOnCallEnd, vm::setVibrateOnCallEnd)
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            SettingSwitchRow("Power button ends call", "Press power key to end active call", settings.powerButtonEndsCall, vm::setPowerButtonEndsCall)
                        }
                    }
                }
            }

            SettingsSubPage.CARRIER -> {
                val simList = if (sims.isEmpty()) listOf("SIM 1", "SIM 2") else sims.map { it.label }
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    simList.forEach { simTitle ->
                        item {
                            Section(simTitle.uppercase()) {
                                SettingNavRow("Call forwarding", "Carrier network") { openCarrierCallSettings() }
                                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                                SettingNavRow("Call waiting, Caller ID, Voicemail, Barring", "Carrier settings") { openCarrierCallSettings() }
                            }
                        }
                    }
                }
            }

            SettingsSubPage.RECORDING -> {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Section("AUTO CALL RECORDING") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Auto call recording", fontWeight = FontWeight.Medium)
                                    Text("Uses AudioRecord + AGC to capture mic & loudspeaker speech clearly.", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(Modifier.width(12.dp))
                                Switch(checked = settings.autoRecord, onCheckedChange = { on ->
                                    if (!on) vm.setAutoRecord(false) else showConsent = true
                                })
                            }
                        }
                    }
                    item {
                        Section("OFFLINE STORAGE LOCATION") {
                            StorageOption(settings.mode == StorageMode.INTERNAL, "Internal storage", "Music/YalamlamDialerRecordings") {
                                vm.setMode(StorageMode.INTERNAL)
                            }
                            StorageOption(
                                settings.mode == StorageMode.SD_CARD,
                                "External SD card",
                                settings.sdTreeUri?.let { folderName(it) } ?: "Pick a folder on SD card",
                            ) {
                                if (settings.sdTreeUri != null) vm.setMode(StorageMode.SD_CARD) else treeLauncher.launch(null)
                            }
                            if (settings.mode == StorageMode.SD_CARD || settings.sdTreeUri != null) {
                                TextButton(onClick = { treeLauncher.launch(null) }) { Text("Choose a different folder") }
                            }
                            StorageOption(settings.mode == StorageMode.GOOGLE_DRIVE, "Google Drive", "Kept offline; export via SAF") {
                                vm.setMode(StorageMode.GOOGLE_DRIVE)
                            }
                            Spacer(Modifier.height(8.dp))
                            FilledTonalButton(onClick = onOpenRecordings, modifier = Modifier.fillMaxWidth()) { Text("Open Call Recordings") }
                        }
                    }
                }
            }
        }
    }

    if (showDefaultSimDialog) {
        AlertDialog(
            onDismissRequest = { showDefaultSimDialog = false },
            title = { Text("Default calling SIM") },
            text = {
                Column {
                    StorageOption(settings.defaultSimSlot < 0, "Not set (ask every time)", "Choose a SIM for each call") {
                        vm.setDefaultSim(-1); showDefaultSimDialog = false
                    }
                    sims.forEach { sim ->
                        StorageOption(settings.defaultSimSlot == sim.slotIndex, sim.label, "Always call with this SIM") {
                            vm.setDefaultSim(sim.slotIndex); showDefaultSimDialog = false
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDefaultSimDialog = false }) { Text("Close") } },
        )
    }

    if (showMergeDialog) {
        AlertDialog(
            onDismissRequest = { showMergeDialog = false },
            title = { Text("Merge call log") },
            text = {
                Column {
                    MergeCallLogMode.entries.forEach { m ->
                        Row(Modifier.fillMaxWidth().clickable { vm.setMergeCallLog(m); showMergeDialog = false }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = settings.mergeCallLog == m, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(m.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMergeDialog = false }) { Text("Close") } },
        )
    }

    if (showNotifDialog) {
        AlertDialog(
            onDismissRequest = { showNotifDialog = false },
            title = { Text("Call notification after unlocking") },
            text = {
                Column {
                    CallNotifMode.entries.forEach { m ->
                        Row(Modifier.fillMaxWidth().clickable { vm.setCallNotifMode(m); showNotifDialog = false }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = settings.callNotifMode == m, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(m.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNotifDialog = false }) { Text("Close") } },
        )
    }

    if (showAutoAnswerDialog) {
        AlertDialog(
            onDismissRequest = { showAutoAnswerDialog = false },
            title = { Text("Auto-answer calls") },
            text = {
                Column {
                    listOf(0 to "Disabled", 3 to "After 3 seconds", 5 to "After 5 seconds", 10 to "After 10 seconds").forEach { (sec, lbl) ->
                        Row(Modifier.fillMaxWidth().clickable { vm.setAutoAnswerSec(sec); showAutoAnswerDialog = false }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = settings.autoAnswerSec == sec, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(lbl)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAutoAnswerDialog = false }) { Text("Close") } },
        )
    }

    if (showRespondSmsDialog) {
        var l1 by remember { mutableStateOf(settings.quickRejectMessages.getOrElse(0) { "" }) }
        var l2 by remember { mutableStateOf(settings.quickRejectMessages.getOrElse(1) { "" }) }
        var l3 by remember { mutableStateOf(settings.quickRejectMessages.getOrElse(2) { "" }) }
        AlertDialog(
            onDismissRequest = { showRespondSmsDialog = false },
            title = { Text("Respond with text") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = l1, onValueChange = { l1 = it }, label = { Text("Message 1") })
                    OutlinedTextField(value = l2, onValueChange = { l2 = it }, label = { Text("Message 2") })
                    OutlinedTextField(value = l3, onValueChange = { l3 = it }, label = { Text("Message 3") })
                }
            },
            confirmButton = { TextButton(onClick = { vm.setQuickRejectMessages(listOf(l1, l2, l3)); showRespondSmsDialog = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showRespondSmsDialog = false }) { Text("Cancel") } },
        )
    }

    if (showSpeedDialDialog) {
        AlertDialog(
            onDismissRequest = { showSpeedDialDialog = false },
            title = { Text("Speed dial (Keys 2-9)") },
            text = {
                Column {
                    for (d in 2..9) {
                        ListItem(
                            headlineContent = { Text("Key $d") },
                            supportingContent = { Text(settings.speedDials[d] ?: "Not assigned") },
                            modifier = Modifier.clickable { editSpeedDigit = d },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSpeedDialDialog = false }) { Text("Done") } },
        )
    }

    editSpeedDigit?.let { d ->
        var num by remember(d) { mutableStateOf(settings.speedDials[d].orEmpty()) }
        AlertDialog(
            onDismissRequest = { editSpeedDigit = null },
            title = { Text("Speed dial key $d") },
            text = {
                OutlinedTextField(
                    value = num,
                    onValueChange = { num = PhoneNumberSanitizer.filterTyping(it) },
                    label = { Text("Phone number (blank to clear)") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(enabled = num.isEmpty() || PhoneNumberSanitizer.isValid(num), onClick = {
                    vm.setSpeedDial(d, num.ifEmpty { null })
                    editSpeedDigit = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editSpeedDigit = null }) { Text("Cancel") } },
        )
    }

    if (showRestricted) {
        AlertDialog(
            onDismissRequest = { showRestricted = false },
            title = { Text("Allow default dialer / restricted settings") },
            text = {
                Text(
                    "On Android 13-15, sideloaded APKs can be marked 'restricted'.\n\n" +
                        "1. Tap 'Open app info'.\n" +
                        "2. Tap the top-right menu (\u22EE) and choose 'Allow restricted settings'.\n" +
                        "3. Come back and tap 'Set default phone'."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRestricted = false
                    context.tryStartActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                }) { Text("Open app info") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRestricted = false
                    context.tryStartActivity(Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                }) { Text("Default apps") }
            },
        )
    }

    if (showConsent) {
        AlertDialog(
            onDismissRequest = { showConsent = false },
            title = { Text("Record calls?") },
            text = { Text("Recordings stay offline on this device or the folder you choose.") },
            confirmButton = {
                TextButton(onClick = {
                    showConsent = false
                    if (PermissionHandler.isGranted(context, Manifest.permission.RECORD_AUDIO)) vm.setAutoRecord(true)
                    else {
                        val perms = buildList {
                            add(Manifest.permission.RECORD_AUDIO)
                            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        micLauncher.launch(perms.toTypedArray())
                    }
                }) { Text("I understand") }
            },
            dismissButton = { TextButton(onClick = { showConsent = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(24.dp), elevation = 0.dp).padding(16.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun SettingNavRow(title: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(value, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingSwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun StorageOption(selected: Boolean, title: String, subtitle: String, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onSelect).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun folderName(uriString: String): String = runCatching {
    DocumentsContract.getTreeDocumentId(Uri.parse(uriString))
}.getOrDefault(uriString)
