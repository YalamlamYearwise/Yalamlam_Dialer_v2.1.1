package com.example.securedialer.contacts

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.securedialer.settings.ContactNameFormat
import com.example.securedialer.settings.ContactSortOrder
import com.example.securedialer.settings.SettingsViewModel
import com.example.securedialer.ui.common.tryStartActivity
import com.example.securedialer.ui.theme.glass
import com.example.securedialer.ui.theme.glassSurface

private enum class ContactsSettingsPage { MAIN, DISPLAY, ORGANIZE, RECENTLY_DELETED, IMPORT_EXPORT, ABOUT, LICENCES }

@Composable
fun ContactsSettingsScreen(
    contactsVm: ContactsViewModel,
    onImportVcf: () -> Unit,
    onExportVcf: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val vm: SettingsViewModel = viewModel()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val contactsState by contactsVm.state.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val g = MaterialTheme.glass

    val defaultEligibleAccounts = remember(contactsState.accounts) {
        contactsState.accounts.filter { it.isDefaultEligible }.ifEmpty { contactsState.accounts }
    }

    var page by remember { mutableStateOf(ContactsSettingsPage.MAIN) }
    var showDefaultAccDialog by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showNameOrderDialog by remember { mutableStateOf(false) }
    var showCopyPicker by remember { mutableStateOf(false) }
    var showBatchDelete by remember { mutableStateOf(false) }

    BackHandler {
        when (page) {
            ContactsSettingsPage.LICENCES -> page = ContactsSettingsPage.ABOUT
            ContactsSettingsPage.MAIN -> onBack()
            else -> page = ContactsSettingsPage.MAIN
        }
    }

    val title = when (page) {
        ContactsSettingsPage.MAIN -> "Contacts Settings"
        ContactsSettingsPage.DISPLAY -> "Display preferences"
        ContactsSettingsPage.ORGANIZE -> "Organize contacts"
        ContactsSettingsPage.RECENTLY_DELETED -> "Recently deleted"
        ContactsSettingsPage.IMPORT_EXPORT -> "Import/Export"
        ContactsSettingsPage.ABOUT -> "About"
        ContactsSettingsPage.LICENCES -> "Open Source Licences"
    }

    Column(
        modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }.systemBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                when (page) {
                    ContactsSettingsPage.LICENCES -> page = ContactsSettingsPage.ABOUT
                    ContactsSettingsPage.MAIN -> onBack()
                    else -> page = ContactsSettingsPage.MAIN
                }
            }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Light)
        }

        when (page) {
            ContactsSettingsPage.MAIN -> {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        CardBox {
                            // Opens phone's system Accounts settings; Back returns cleanly to Yalamlam Dialer
                            NavItem("Accounts", "${contactsState.accounts.size} accounts") {
                                val opened = context.tryStartActivity(Intent(Settings.ACTION_SYNC_SETTINGS)) ||
                                    context.tryStartActivity(Intent(Settings.ACTION_SETTINGS))
                                if (!opened) { /* no-op */ }
                            }
                        }
                    }
                    item {
                        Text("MANAGE CONTACTS", fontSize = 11.sp, color = cs.primary, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))
                        Spacer(Modifier.height(4.dp))
                        CardBox {
                            NavItem("Display preferences", if (settings.simpleView) "Simple view" else settings.contactAccountFilter) {
                                page = ContactsSettingsPage.DISPLAY
                            }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            NavItem("Organize contacts", "Merge, Copy, Delete, Trash") { page = ContactsSettingsPage.ORGANIZE }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            val defAccLabel = settings.defaultContactAccountName ?: "Phone"
                            NavItem("Default accounts", defAccLabel) { showDefaultAccDialog = true }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            NavItem("Import/Export", "vCard (.vcf)") { page = ContactsSettingsPage.IMPORT_EXPORT }
                        }
                    }
                    item {
                        Text("DISPLAY OPTIONS", fontSize = 11.sp, color = cs.primary, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))
                        Spacer(Modifier.height(4.dp))
                        CardBox {
                            NavItem("Sort list by", settings.sortOrder.label) { showSortDialog = true }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            NavItem("Name order", settings.nameFormat.label) { showNameOrderDialog = true }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            NavItem("About", "Yalamlam Dialer") { page = ContactsSettingsPage.ABOUT }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }

            ContactsSettingsPage.DISPLAY -> {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        CardBox {
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Simple view", fontWeight = FontWeight.Medium)
                                    Text("Hide profile pictures and phone subtitles", fontSize = 12.sp, color = cs.onSurfaceVariant)
                                }
                                Switch(checked = settings.simpleView, onCheckedChange = vm::setSimpleView)
                            }
                        }
                    }
                    item {
                        Text("ACCOUNTS", fontSize = 11.sp, color = cs.primary, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))
                        Spacer(Modifier.height(4.dp))
                        CardBox {
                            FilterRow("All contacts (${contactsState.all.size})", settings.contactAccountFilter == "ALL") {
                                vm.setContactAccountFilter("ALL")
                            }
                            contactsState.accounts.forEach { acc ->
                                val key = acc.name ?: "PHONE"
                                val count = contactsState.all.count {
                                    when {
                                        acc.type == "sim" -> it.accountType?.contains("sim", true) == true
                                        acc.name == null -> it.accountName.isNullOrBlank()
                                        else -> it.accountName.equals(acc.name, ignoreCase = true) ||
                                            it.accountType.equals(acc.type, ignoreCase = true)
                                    }
                                }
                                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                                FilterRow("${acc.displayLabel} ($count)", settings.contactAccountFilter == key) {
                                    vm.setContactAccountFilter(key)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }

            ContactsSettingsPage.ORGANIZE -> {
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CardBox {
                        NavItem("Merge duplicate contacts", "Auto-detect") { contactsVm.mergeDuplicates() }
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                        NavItem("Copy contacts", "Between accounts") { showCopyPicker = true }
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                        NavItem("Delete contacts", "Batch delete") { showBatchDelete = true }
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                        NavItem("Recently deleted", "${settings.recentlyDeleted.size} items") { page = ContactsSettingsPage.RECENTLY_DELETED }
                    }
                }
            }

            ContactsSettingsPage.RECENTLY_DELETED -> {
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Kept for 30 days on this device.", fontSize = 12.sp, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
                        if (settings.recentlyDeleted.isNotEmpty()) {
                            TextButton(onClick = vm::clearRecentlyDeleted) { Text("Clear", color = g.missed) }
                        }
                    }
                    LazyColumn(Modifier.weight(1f)) {
                        items(settings.recentlyDeleted, key = { it.id }) { rec ->
                            ListItem(
                                headlineContent = { Text(rec.name) },
                                supportingContent = { Text(rec.phones.joinToString(", ").ifEmpty { "No number" }) },
                                trailingContent = { TextButton(onClick = { contactsVm.restoreDeleted(rec) }) { Text("Restore") } },
                            )
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }
            }

            ContactsSettingsPage.IMPORT_EXPORT -> {
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    CardBox {
                        NavItem("Import from storage", "Import .vcf vCard file") { onImportVcf() }
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                        NavItem("Export to storage", "Save all contacts as .vcf") { onExportVcf() }
                    }
                }
            }

            ContactsSettingsPage.ABOUT -> {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(
                        Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(24.dp), elevation = 0.dp).padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Yalamlam Dialer", fontSize = 24.sp, fontWeight = FontWeight.Light)
                        Spacer(Modifier.height(6.dp))
                        val appVer = remember {
                            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "2.1.0"
                        }
                        Text("Version $appVer \u00B7 Offline-First Privacy Dialer", color = cs.primary, fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Zero INTERNET permissions. Contacts, call logs, blocking, operator lookup, and recordings remain strictly on your device.",
                            color = cs.onSurfaceVariant,
                            fontSize = 13.sp,
                        )
                    }

                    CardBox {
                        NavItem("Open Source Licences", "Apache 2.0 credits") {
                            page = ContactsSettingsPage.LICENCES
                        }
                    }
                }
            }

            ContactsSettingsPage.LICENCES -> {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LicenceCard(
                        title = "1. AndroidX & Jetpack Compose Libraries",
                        copyright = "Copyright The Android Open Source Project",
                        license = "Licensed under the Apache License, Version 2.0",
                        details = "Includes AndroidX Core KTX, Activity Compose, Lifecycle Runtime/ViewModel Compose, Jetpack Compose UI, Foundation, Material 3, Material Icons Core, Animation, and DataStore Preferences.",
                    )
                    LicenceCard(
                        title = "2. ZXing (\"Zebra Crossing\") Core Library",
                        copyright = "Copyright ZXing authors",
                        license = "Licensed under the Apache License, Version 2.0",
                        details = "Used offline for generating QR codes to share contact vCards and My Card locally without network access.",
                    )
                    Column(
                        Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(24.dp), elevation = 0.dp).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Apache License, Version 2.0", style = MaterialTheme.typography.titleSmall, color = cs.primary, fontWeight = FontWeight.SemiBold)
                        Text("http://www.apache.org/licenses/LICENSE-2.0", fontSize = 12.sp, color = cs.primary)
                        Text(
                            "Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on an \"AS IS\" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the specific language governing permissions and limitations under the License.",
                            fontSize = 12.sp,
                            color = cs.onSurfaceVariant,
                            lineHeight = 18.sp,
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    if (showDefaultAccDialog) {
        AlertDialog(
            onDismissRequest = { showDefaultAccDialog = false },
            title = { Text("Default account") },
            text = {
                Column {
                    defaultEligibleAccounts.forEach { acc ->
                        Row(Modifier.fillMaxWidth().clickable {
                            vm.setDefaultContactAccount(acc.name, acc.type)
                            showDefaultAccDialog = false
                        }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = settings.defaultContactAccountName == acc.name, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(acc.displayLabel)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDefaultAccDialog = false }) { Text("Close") } },
        )
    }

    if (showSortDialog) {
        AlertDialog(
            onDismissRequest = { showSortDialog = false },
            title = { Text("Sort list by") },
            text = {
                Column {
                    ContactSortOrder.entries.forEach { o ->
                        Row(Modifier.fillMaxWidth().clickable { vm.setSortOrder(o); showSortDialog = false }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = settings.sortOrder == o, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(o.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSortDialog = false }) { Text("Close") } },
        )
    }

    if (showNameOrderDialog) {
        AlertDialog(
            onDismissRequest = { showNameOrderDialog = false },
            title = { Text("Name order") },
            text = {
                Column {
                    ContactNameFormat.entries.forEach { f ->
                        Row(Modifier.fillMaxWidth().clickable { vm.setNameFormat(f); showNameOrderDialog = false }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = settings.nameFormat == f, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(f.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNameOrderDialog = false }) { Text("Close") } },
        )
    }

    if (showCopyPicker) {
        AlertDialog(
            onDismissRequest = { showCopyPicker = false },
            title = { Text("Copy all contacts to account") },
            text = {
                Column {
                    defaultEligibleAccounts.forEach { acc ->
                        ListItem(
                            headlineContent = { Text(acc.displayLabel) },
                            modifier = Modifier.clickable {
                                showCopyPicker = false
                                contactsVm.copyContactsToAccount(contactsState.all.map { it.id }.toSet(), acc)
                            },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCopyPicker = false }) { Text("Cancel") } },
        )
    }

    if (showBatchDelete) {
        var picked by remember { mutableStateOf<Set<Long>>(emptySet()) }
        AlertDialog(
            onDismissRequest = { showBatchDelete = false },
            title = { Text("Delete contacts (${picked.size})") },
            text = {
                LazyColumn(Modifier.height(300.dp)) {
                    items(contactsState.all, key = { it.id }) { c ->
                        val checked = c.id in picked
                        Row(Modifier.fillMaxWidth().clickable {
                            picked = if (checked) picked - c.id else picked + c.id
                        }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Spacer(Modifier.width(8.dp))
                            Text(c.name, modifier = Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = picked.isNotEmpty(), onClick = {
                    contactsVm.deleteBatch(picked)
                    showBatchDelete = false
                }) { Text("Delete", color = g.missed) }
            },
            dismissButton = { TextButton(onClick = { showBatchDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun LicenceCard(title: String, copyright: String, license: String, details: String) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(24.dp), elevation = 0.dp).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
        Text(copyright, fontSize = 12.sp, color = cs.primary)
        Text(license, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = cs.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(details, fontSize = 12.sp, color = cs.onSurfaceVariant, lineHeight = 17.sp)
    }
}

@Composable
private fun CardBox(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(24.dp), elevation = 0.dp).padding(horizontal = 16.dp, vertical = 6.dp),
    ) { content() }
}

@Composable
private fun NavItem(title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(value, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FilterRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}
