package com.example.securedialer.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securedialer.calllog.CallLogEntry
import com.example.securedialer.calllog.CallTypeBadge
import com.example.securedialer.calllog.callKey
import com.example.securedialer.calllog.formatCallDateTime
import com.example.securedialer.calllog.tag
import com.example.securedialer.contacts.Contact
import com.example.securedialer.ui.common.Avatar
import com.example.securedialer.ui.common.EmptyState
import com.example.securedialer.ui.theme.glass
import com.example.securedialer.ui.theme.glassSurface

@Composable
fun PrivateVaultScreen(
    settingsVm: SettingsViewModel,
    allContacts: List<Contact>,
    hiddenLogEntries: List<CallLogEntry>,
    onCall: (String, String) -> Unit,
    onOpenContact: (Contact) -> Unit,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val settings by settingsVm.settings.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val g = MaterialTheme.glass

    var unlocked by remember { mutableStateOf(false) }
    var showRecovery by remember { mutableStateOf(false) }
    var showAddPicker by remember { mutableStateOf(false) }
    var showChangePin by remember { mutableStateOf(false) }
    var showDisableConfirm by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var activeTab by remember { mutableIntStateOf(0) }

    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } }
            .systemBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Private vault", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Light, modifier = Modifier.weight(1f))
            if (unlocked && settings.hasVaultPin) {
                IconButton(onClick = { showAddPicker = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Hide a contact")
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Vault options") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Change PIN") }, onClick = { menuOpen = false; showChangePin = true })
                        DropdownMenuItem(text = { Text("Disable vault & unhide all", color = g.missed) }, onClick = {
                            menuOpen = false
                            showDisableConfirm = true
                        })
                    }
                }
            }
        }

        if (!settings.hasVaultPin) {
            var pin1 by remember { mutableStateOf("") }
            var pin2 by remember { mutableStateOf("") }
            var question by remember { mutableStateOf("What is your favourite place?") }
            var answer by remember { mutableStateOf("") }

            Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(24.dp), 0.dp).padding(18.dp)) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = cs.primary, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Set up Private Vault", fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "Hide sensitive contacts and their call logs behind an offline PIN. Add a recovery question in case you forget your PIN.",
                        fontSize = 13.sp,
                        color = cs.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = pin1,
                    onValueChange = { if (it.length <= 6 && it.all { c -> c in '0'..'9' }) pin1 = it },
                    label = { Text("Create 4-6 digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = pin2,
                    onValueChange = { if (it.length <= 6 && it.all { c -> c in '0'..'9' }) pin2 = it },
                    label = { Text("Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it.take(80) },
                    label = { Text("Recovery question") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it.take(50) },
                    label = { Text("Recovery answer (for PIN reset)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    enabled = pin1.length >= 4 && pin1 == pin2 && question.isNotBlank() && answer.isNotBlank(),
                    onClick = {
                        settingsVm.setVaultCredentials(pin1, question, answer)
                        unlocked = true
                        onMessage("Private vault enabled")
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Enable Private Vault") }
            }
        } else if (!unlocked) {
            var enteredPin by remember { mutableStateOf("") }
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier.size(64.dp).clip(CircleShape).background(cs.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.Lock, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(30.dp)) }
                Spacer(Modifier.height(14.dp))
                Text("Enter Vault PIN", fontSize = 22.sp, fontWeight = FontWeight.Light)
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = enteredPin,
                    onValueChange = {
                        if (it.length <= 6 && it.all { c -> c in '0'..'9' }) {
                            enteredPin = it
                            if (RecordingSettings.hashSecret(it) == settings.vaultPinHash) {
                                unlocked = true
                                enteredPin = ""
                            }
                        }
                    },
                    label = { Text("PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        enabled = enteredPin.length >= 4,
                        onClick = {
                            if (RecordingSettings.hashSecret(enteredPin) == settings.vaultPinHash) {
                                unlocked = true
                                enteredPin = ""
                            } else {
                                onMessage("Incorrect PIN")
                                enteredPin = ""
                            }
                        },
                    ) { Text("Unlock") }
                    if (!settings.vaultRecoveryAnswerHash.isNullOrBlank()) {
                        TextButton(onClick = { showRecovery = true }) { Text("Forgot PIN?") }
                    }
                }
            }
        } else {
            val hiddenContacts = remember(allContacts, settings.hiddenContactKeys) {
                allContacts.filter { c -> c.phones.any { callKey(it.raw) in settings.hiddenContactKeys } }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Contacts (${hiddenContacts.size})", "Hidden logs (${hiddenLogEntries.size})").forEachIndexed { idx, lbl ->
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(if (activeTab == idx) cs.primaryContainer else Color.Transparent)
                            .then(if (activeTab == idx) Modifier else Modifier.glassSurface(RoundedCornerShape(50), 0.dp))
                            .clickable { activeTab = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(lbl, fontSize = 13.sp, color = if (activeTab == idx) cs.onPrimaryContainer else cs.onSurfaceVariant) }
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).glassSurface(RoundedCornerShape(24.dp), 0.dp)) {
                if (activeTab == 0) {
                    if (hiddenContacts.isEmpty()) {
                        EmptyState(Icons.Default.Lock, "No hidden contacts", "Tap + above or Hide in Contact Details.", Modifier.align(Alignment.Center))
                    } else {
                        LazyColumn {
                            items(hiddenContacts, key = { it.id }) { c ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { onOpenContact(c) }.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Avatar(c.name, c.photoUri, 40.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(c.name, fontWeight = FontWeight.Medium)
                                        c.primary?.let { Text(it.raw, fontSize = 12.sp, color = cs.onSurfaceVariant) }
                                    }
                                    TextButton(onClick = {
                                        c.phones.forEach { p ->
                                            val k = callKey(p.raw)
                                            if (k.isNotEmpty()) settingsVm.setHiddenKey(k, false)
                                        }
                                        onMessage("Unhidden ${c.name}")
                                    }) { Text("Unhide") }
                                    c.primary?.dialable?.let { num ->
                                        IconButton(onClick = { onCall(c.name, num) }) {
                                            Icon(Icons.Default.Call, contentDescription = "Call", tint = g.call)
                                        }
                                    }
                                }
                                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            }
                        }
                    }
                } else {
                    if (hiddenLogEntries.isEmpty()) {
                        EmptyState(Icons.Default.Lock, "No hidden call logs", "Calls with hidden contacts appear here.", Modifier.align(Alignment.Center))
                    } else {
                        LazyColumn {
                            items(hiddenLogEntries, key = { it.id }) { entry ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { onCall(entry.name ?: entry.number, entry.number) }.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CallTypeBadge(entry.kind, size = 30.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(entry.name ?: entry.number, fontWeight = FontWeight.Medium)
                                        Text("${formatCallDateTime(context, entry.timestamp)} \u00B7 ${entry.source.tag}", fontSize = 12.sp, color = cs.onSurfaceVariant)
                                    }
                                    if (entry.number.isNotEmpty()) {
                                        IconButton(onClick = { onCall(entry.name ?: entry.number, entry.number) }) {
                                            Icon(Icons.Default.Call, contentDescription = "Call", tint = g.call)
                                        }
                                    }
                                }
                                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showRecovery) {
        var ans by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRecovery = false },
            title = { Text("Recover Vault PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(settings.vaultRecoveryQuestion.ifBlank { "Recovery question" }, fontWeight = FontWeight.Medium)
                    OutlinedTextField(value = ans, onValueChange = { ans = it }, label = { Text("Your answer") }, singleLine = true)
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all { c -> c in '0'..'9' }) newPin = it },
                        label = { Text("New 4-6 digit PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = ans.isNotBlank() && newPin.length >= 4, onClick = {
                    if (RecordingSettings.hashSecret(ans) == settings.vaultRecoveryAnswerHash) {
                        settingsVm.resetVaultPin(newPin)
                        showRecovery = false
                        unlocked = true
                        onMessage("Vault PIN reset")
                    } else {
                        onMessage("Incorrect recovery answer")
                    }
                }) { Text("Reset PIN") }
            },
            dismissButton = { TextButton(onClick = { showRecovery = false }) { Text("Cancel") } },
        )
    }

    if (showAddPicker) {
        val candidates = remember(allContacts, settings.hiddenContactKeys) {
            allContacts.filter { c -> c.primary?.dialable != null && callKey(c.primary!!.raw) !in settings.hiddenContactKeys }
        }
        AlertDialog(
            onDismissRequest = { showAddPicker = false },
            title = { Text("Hide contact") },
            text = {
                LazyColumn(Modifier.height(300.dp)) {
                    items(candidates, key = { it.id }) { c ->
                        ListItem(
                            headlineContent = { Text(c.name) },
                            supportingContent = { Text(c.primary!!.raw) },
                            modifier = Modifier.clickable {
                                c.phones.forEach { p ->
                                    val k = callKey(p.raw)
                                    if (k.isNotEmpty()) settingsVm.setHiddenKey(k, true)
                                }
                                showAddPicker = false
                                onMessage("Moved ${c.name} to Private vault")
                            },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddPicker = false }) { Text("Close") } },
        )
    }

    if (showChangePin) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePin = false },
            title = { Text("Change Vault PIN") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all { c -> c in '0'..'9' }) newPin = it },
                    label = { Text("New 4-6 digit PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(enabled = newPin.length >= 4, onClick = {
                    settingsVm.resetVaultPin(newPin)
                    showChangePin = false
                    onMessage("PIN updated")
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showChangePin = false }) { Text("Cancel") } },
        )
    }

    if (showDisableConfirm) {
        AlertDialog(
            onDismissRequest = { showDisableConfirm = false },
            title = { Text("Disable Private Vault?") },
            text = { Text("PIN lock will be removed and all hidden contacts will become visible again.") },
            confirmButton = {
                TextButton(onClick = {
                    settingsVm.clearVaultLock()
                    showDisableConfirm = false
                    unlocked = false
                    onBack()
                }) { Text("Disable", color = g.missed) }
            },
            dismissButton = { TextButton(onClick = { showDisableConfirm = false }) { Text("Cancel") } },
        )
    }
}
