package com.example.securedialer.settings

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.securedialer.blocking.BlockNotifyMode
import com.example.securedialer.calllog.CallGroup
import com.example.securedialer.calllog.CallKind
import com.example.securedialer.contacts.Contact
import com.example.securedialer.security.PhoneNumberSanitizer
import com.example.securedialer.sim.SimInfo
import com.example.securedialer.ui.common.BlockGlyph
import com.example.securedialer.ui.theme.glass
import com.example.securedialer.ui.theme.glassSurface

private enum class BlockPage { MAIN, CALL_RULES, BLOCKLIST, TRUSTLIST }

@Composable
fun BlockedScreen(
    sims: List<SimInfo>,
    contacts: List<Contact>,
    recentGroups: List<CallGroup>,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val vm: SettingsViewModel = viewModel()
    val cfg by vm.blockingConfig.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val g = MaterialTheme.glass

    var page by remember { mutableStateOf(BlockPage.MAIN) }
    var addMenu by remember { mutableStateOf(false) }
    var showAddManual by remember { mutableStateOf(false) }
    var showAddPrefix by remember { mutableStateOf(false) }
    var showPickContact by remember { mutableStateOf(false) }
    var showPickCallLog by remember { mutableStateOf(false) }
    var showPickBlockedCalls by remember { mutableStateOf(false) }
    var addForTrust by remember { mutableStateOf(false) }
    var showNotifyDialog by remember { mutableStateOf(false) }
    var activeSimTab by remember { mutableIntStateOf(0) }

    BackHandler {
        if (page == BlockPage.MAIN) onBack() else page = BlockPage.MAIN
    }

    val title = when (page) {
        BlockPage.MAIN -> "Blocked"
        BlockPage.CALL_RULES -> "Call block rules"
        BlockPage.BLOCKLIST -> "Blocklist"
        BlockPage.TRUSTLIST -> "Trustlist"
    }

    Column(modifier.fillMaxSize().systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                if (page == BlockPage.MAIN) onBack() else page = BlockPage.MAIN
            }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Light)
        }

        when (page) {
            BlockPage.MAIN -> {
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(
                        Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(24.dp), elevation = 0.dp).padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        BlockGlyph(Modifier.size(40.dp), color = cs.primary)
                        Spacer(Modifier.height(10.dp))
                        Text("Blocked", fontSize = 18.sp, fontWeight = FontWeight.Medium)
                        Text("Block nuisance calls and spam numbers.", fontSize = 13.sp, color = cs.onSurfaceVariant)
                    }
                    Column(Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(24.dp), elevation = 0.dp)) {
                        ListItem(
                            headlineContent = { Text("Call block rules") },
                            supportingContent = { Text("${cfg.blocklist.size} blocked \u00B7 ${cfg.trustlist.size} trusted") },
                            modifier = Modifier.clickable { page = BlockPage.CALL_RULES },
                        )
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                        ListItem(
                            headlineContent = { Text("Blocklist") },
                            trailingContent = { Text("${cfg.blocklist.size}", color = cs.onSurfaceVariant) },
                            modifier = Modifier.clickable { page = BlockPage.BLOCKLIST },
                        )
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                        ListItem(
                            headlineContent = { Text("Trustlist") },
                            trailingContent = { Text("${cfg.trustlist.size}", color = cs.onSurfaceVariant) },
                            modifier = Modifier.clickable { page = BlockPage.TRUSTLIST },
                        )
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                        ListItem(
                            headlineContent = { Text("Receive notifications") },
                            trailingContent = { Text(cfg.notifyMode.label, color = cs.onSurfaceVariant) },
                            modifier = Modifier.clickable { showNotifyDialog = true },
                        )
                    }
                }
            }

            BlockPage.CALL_RULES -> {
                val rules = if (cfg.perSimSeparate && activeSimTab == 1) cfg.sim2Rules else cfg.sim1Rules
                val simIdx = if (cfg.perSimSeparate) activeSimTab else 0
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(24.dp), elevation = 0.dp)) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Set SIM cards separately", Modifier.weight(1f), fontWeight = FontWeight.Medium)
                            Switch(checked = cfg.perSimSeparate, onCheckedChange = vm::setPerSimSeparate)
                        }
                        if (cfg.perSimSeparate) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val sim1Label = sims.getOrNull(0)?.let { "SIM 1 (${it.carrierName})" } ?: "SIM 1"
                                val sim2Label = sims.getOrNull(1)?.let { "SIM 2 (${it.carrierName})" } ?: "SIM 2"
                                listOf(sim1Label, sim2Label).forEachIndexed { idx, lbl ->
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(50))
                                            .background(if (activeSimTab == idx) cs.primaryContainer else Color.Transparent)
                                            .clickable { activeSimTab = idx }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) { Text(lbl, fontSize = 12.sp, maxLines = 1) }
                                }
                            }
                        }
                    }

                    Column(Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(24.dp), elevation = 0.dp)) {
                        RuleToggleRow("Block all incoming calls", "Trustlist numbers won't be blocked", rules.blockAllIncoming) {
                            vm.setSimRules(simIdx, rules.copy(blockAllIncoming = it))
                        }
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                        RuleToggleRow("Block unknown numbers", "Reject numbers not saved in Contacts", rules.blockUnknown) {
                            vm.setSimRules(simIdx, rules.copy(blockUnknown = it))
                        }
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                        RuleToggleRow("Block private/withheld numbers", "Reject calls with hidden caller ID", rules.blockPrivate) {
                            vm.setSimRules(simIdx, rules.copy(blockPrivate = it))
                        }
                    }
                }
            }

            BlockPage.BLOCKLIST -> {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
                        if (cfg.blocklist.isEmpty()) {
                            Text("Blocklist is empty. Tap + Add below.", color = cs.onSurfaceVariant, modifier = Modifier.align(Alignment.Center))
                        } else {
                            LazyColumn {
                                items(cfg.blocklist, key = { "${it.isPrefix}_${it.value}" }) { entry ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            val titleStr = if (entry.isPrefix) "Prefix: ${entry.value}" else (entry.label ?: entry.value)
                                            Text(titleStr, fontWeight = FontWeight.Medium)
                                            if (entry.label != null && !entry.isPrefix) Text(entry.value, fontSize = 12.sp, color = cs.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { vm.unblock(entry.value, entry.isPrefix) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove", tint = g.missed)
                                        }
                                    }
                                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                                }
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = { addForTrust = false; addMenu = true }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                        DropdownMenu(expanded = addMenu && !addForTrust, onDismissRequest = { addMenu = false }) {
                            DropdownMenuItem(text = { Text("Add manually") }, onClick = { addMenu = false; showAddManual = true })
                            DropdownMenuItem(text = { Text("Block prefix") }, onClick = { addMenu = false; showAddPrefix = true })
                            DropdownMenuItem(text = { Text("Add from contacts") }, onClick = { addMenu = false; showPickContact = true })
                            DropdownMenuItem(text = { Text("Add from call log") }, onClick = { addMenu = false; showPickCallLog = true })
                        }
                    }
                }
            }

            BlockPage.TRUSTLIST -> {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
                        if (cfg.trustlist.isEmpty()) {
                            Text("Trustlist is empty. Tap + Add below.", color = cs.onSurfaceVariant, modifier = Modifier.align(Alignment.Center))
                        } else {
                            LazyColumn {
                                items(cfg.trustlist, key = { it.value }) { entry ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(entry.label ?: entry.value, fontWeight = FontWeight.Medium)
                                            if (entry.label != null) Text(entry.value, fontSize = 12.sp, color = cs.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { vm.removeTrust(entry.value) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove", tint = g.missed)
                                        }
                                    }
                                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                                }
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = { addForTrust = true; addMenu = true }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                        DropdownMenu(expanded = addMenu && addForTrust, onDismissRequest = { addMenu = false }) {
                            DropdownMenuItem(text = { Text("Add from blocked calls") }, onClick = { addMenu = false; showPickBlockedCalls = true })
                            DropdownMenuItem(text = { Text("Add manually") }, onClick = { addMenu = false; showAddManual = true })
                        }
                    }
                }
            }
        }
    }

    if (showAddManual) {
        var num by remember { mutableStateOf("") }
        var label by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddManual = false },
            title = { Text(if (addForTrust) "Add to trustlist" else "Add to blocklist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = num,
                        onValueChange = { num = PhoneNumberSanitizer.filterTyping(it) },
                        label = { Text("Phone number (required)") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it.take(40) },
                        label = { Text("Name (optional)") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = PhoneNumberSanitizer.isValid(num), onClick = {
                    showAddManual = false
                    if (addForTrust) vm.addTrust(num, label.ifBlank { null }) { if (!it) onMessage("Invalid number") }
                    else vm.block(num, label.ifBlank { null }, false) { if (!it) onMessage("Invalid number") }
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showAddManual = false }) { Text("Cancel") } },
        )
    }

    if (showAddPrefix) {
        var prefix by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddPrefix = false },
            title = { Text("Block prefix") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Incoming calls beginning with this prefix will be blocked.", fontSize = 13.sp, color = cs.onSurfaceVariant)
                    OutlinedTextField(
                        value = prefix,
                        onValueChange = { prefix = PhoneNumberSanitizer.filterTyping(it) },
                        label = { Text("Prefix (required)") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = PhoneNumberSanitizer.isValid(prefix), onClick = {
                    showAddPrefix = false
                    vm.block(prefix, null, true) { if (!it) onMessage("Invalid prefix") }
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showAddPrefix = false }) { Text("Cancel") } },
        )
    }

    if (showPickContact) {
        AlertDialog(
            onDismissRequest = { showPickContact = false },
            title = { Text("Add from contacts") },
            text = {
                LazyColumn(Modifier.height(300.dp)) {
                    items(contacts.filter { it.primary?.dialable != null }, key = { it.id }) { c ->
                        ListItem(
                            headlineContent = { Text(c.name) },
                            supportingContent = { Text(c.primary!!.raw) },
                            modifier = Modifier.clickable {
                                showPickContact = false
                                vm.block(c.primary!!.dialable!!, c.name, false)
                            },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPickContact = false }) { Text("Close") } },
        )
    }

    if (showPickCallLog) {
        AlertDialog(
            onDismissRequest = { showPickCallLog = false },
            title = { Text("Add from call log") },
            text = {
                LazyColumn(Modifier.height(300.dp)) {
                    items(recentGroups.filter { it.number.isNotEmpty() }, key = { it.latest.id }) { grp ->
                        ListItem(
                            headlineContent = { Text(grp.title) },
                            supportingContent = { Text(grp.number) },
                            modifier = Modifier.clickable {
                                showPickCallLog = false
                                vm.block(grp.number, grp.name, false)
                            },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPickCallLog = false }) { Text("Close") } },
        )
    }

    if (showPickBlockedCalls) {
        val blockedCalls = recentGroups.filter { it.latest.kind == CallKind.BLOCKED && it.number.isNotEmpty() }
        AlertDialog(
            onDismissRequest = { showPickBlockedCalls = false },
            title = { Text("Add from blocked calls") },
            text = {
                if (blockedCalls.isEmpty()) Text("No blocked calls in recent history.")
                else LazyColumn(Modifier.height(260.dp)) {
                    items(blockedCalls, key = { it.latest.id }) { grp ->
                        ListItem(
                            headlineContent = { Text(grp.title) },
                            supportingContent = { Text(grp.number) },
                            modifier = Modifier.clickable {
                                showPickBlockedCalls = false
                                vm.addTrust(grp.number, grp.name)
                            },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPickBlockedCalls = false }) { Text("Close") } },
        )
    }

    if (showNotifyDialog) {
        AlertDialog(
            onDismissRequest = { showNotifyDialog = false },
            title = { Text("Receive notifications") },
            text = {
                Column {
                    BlockNotifyMode.entries.forEach { m ->
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.setBlockNotifyMode(m); showNotifyDialog = false }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = cfg.notifyMode == m, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(m.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNotifyDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun RuleToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
