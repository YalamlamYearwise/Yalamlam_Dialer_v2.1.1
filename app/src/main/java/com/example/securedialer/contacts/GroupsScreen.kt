package com.example.securedialer.contacts

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securedialer.ui.common.Avatar
import com.example.securedialer.ui.common.EmptyState
import com.example.securedialer.ui.common.GlassSearchField
import com.example.securedialer.ui.theme.glass
import com.example.securedialer.ui.theme.glassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun GroupsScreen(
    contacts: List<Contact>,
    accounts: List<ContactAccount>,
    onBack: () -> Unit,
    onOpenContact: (Contact) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { GroupsRepository(context) }
    val cs = MaterialTheme.colorScheme
    val gColors = MaterialTheme.glass

    var groups by remember { mutableStateOf<List<ContactGroup>>(emptyList()) }
    var selectedGroup by remember { mutableStateOf<ContactGroup?>(null) }
    var members by remember { mutableStateOf<List<Contact>>(emptyList()) }

    var deleteGroupsMode by remember { mutableStateOf(false) }
    var selectedGroupIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showAddMembers by remember { mutableStateOf(false) }

    fun reloadGroups() {
        scope.launch {
            groups = withContext(Dispatchers.IO) { repo.load() }
        }
    }

    fun reloadMembers(group: ContactGroup?) {
        scope.launch {
            members = if (group == null) emptyList() else {
                val ids = withContext(Dispatchers.IO) { repo.memberIds(group.id) }
                contacts.filter { it.id in ids }
            }
        }
    }

    LaunchedEffect(Unit) { reloadGroups() }
    LaunchedEffect(selectedGroup, contacts) { reloadMembers(selectedGroup) }

    val ringtoneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (pickedUri != null) {
                onMessage("Group ringtone selected")
            }
        }
    }

    BackHandler {
        when {
            showAddMembers -> showAddMembers = false
            deleteGroupsMode -> {
                deleteGroupsMode = false
                selectedGroupIds = emptySet()
            }
            selectedGroup != null -> selectedGroup = null
            else -> onBack()
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } }
            .systemBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {
                when {
                    deleteGroupsMode -> {
                        deleteGroupsMode = false
                        selectedGroupIds = emptySet()
                    }
                    selectedGroup != null -> selectedGroup = null
                    else -> onBack()
                }
            }) {
                Icon(
                    if (deleteGroupsMode) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                )
            }
            Text(
                when {
                    deleteGroupsMode -> "${selectedGroupIds.size} selected"
                    selectedGroup != null -> selectedGroup!!.title
                    else -> "Groups"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Light,
                modifier = Modifier.weight(1f),
            )
            if (deleteGroupsMode) {
                TextButton(
                    enabled = selectedGroupIds.isNotEmpty(),
                    onClick = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { repo.deleteGroups(selectedGroupIds) }
                            deleteGroupsMode = false
                            selectedGroupIds = emptySet()
                            reloadGroups()
                            onMessage(if (ok) "Deleted selected groups" else "Couldn't delete groups")
                        }
                    },
                ) { Text("Delete", color = gColors.missed) }
            }
        }

        if (selectedGroup == null) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (groups.isEmpty()) {
                    EmptyState(
                        Icons.Default.Person,
                        "No groups",
                        "Tap New below to create a contact group.",
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    val groupedByAccount = remember(groups) {
                        groups.groupBy { it.account?.takeIf { a -> a.isNotBlank() } ?: "Phone" }
                    }
                    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                        groupedByAccount.forEach { (accName, accGroups) ->
                            item(key = "acc_$accName") {
                                Text(
                                    "GROUPS IN ${accName.uppercase()}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.primary,
                                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp, start = 4.dp),
                                )
                            }
                            items(accGroups, key = { it.id }) { g ->
                                val isChecked = g.id in selectedGroupIds
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            if (deleteGroupsMode) {
                                                selectedGroupIds = if (isChecked) selectedGroupIds - g.id else selectedGroupIds + g.id
                                            } else {
                                                selectedGroup = g
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Avatar(g.title, null, 40.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(g.title, fontWeight = FontWeight.Medium)
                                        Text("${g.count} people", color = cs.onSurfaceVariant, fontSize = 12.sp)
                                    }
                                    if (deleteGroupsMode) {
                                        Checkbox(checked = isChecked, onCheckedChange = null)
                                    }
                                }
                                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                            }
                        }
                    }
                }
            }

            // Bottom action bar: New | Delete (matching Video 1 01:58)
            Row(
                Modifier
                    .fillMaxWidth()
                    .glassSurface(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), elevation = 0.dp)
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                TextButton(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
                TextButton(
                    enabled = groups.isNotEmpty(),
                    onClick = { deleteGroupsMode = !deleteGroupsMode },
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete")
                }
            }
        } else {
            val activeGroup = selectedGroup!!
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (members.isEmpty()) {
                    EmptyState(
                        Icons.Default.Person,
                        "No contacts",
                        "Tap Add members below to add contacts to ${activeGroup.title}.",
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                        items(members, key = { it.id }) { c ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenContact(c) }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Avatar(c.name, c.photoUri, 40.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(c.name, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                IconButton(onClick = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { repo.removeMembers(activeGroup.id, setOf(c.id)) }
                                        reloadMembers(activeGroup)
                                        reloadGroups()
                                    }
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove from group", modifier = Modifier.size(18.dp))
                                }
                            }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                        }
                    }
                }
            }

            // Bottom action bar: Add members | Rename | Group ringtone (matching Video 1 02:01)
            Row(
                Modifier
                    .fillMaxWidth()
                    .glassSurface(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), elevation = 0.dp)
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                TextButton(onClick = { showAddMembers = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add members", fontSize = 12.sp)
                }
                TextButton(onClick = { showRenameDialog = true }) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Rename", fontSize = 12.sp)
                }
                TextButton(onClick = {
                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Group ringtone")
                    }
                    runCatching { ringtoneLauncher.launch(intent) }
                        .onFailure { onMessage("No ringtone picker available") }
                }) {
                    Text("Group ringtone", fontSize = 12.sp)
                }
            }
        }
    }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        var pickedAccount by remember { mutableStateOf(accounts.firstOrNull() ?: ContactAccount(null, null, "Phone")) }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create group") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(40) },
                        label = { Text("Group name") },
                        singleLine = true,
                    )
                    Text("Create group under account:", fontSize = 12.sp, color = cs.onSurfaceVariant)
                    accounts.forEach { acc ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { pickedAccount = acc }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(acc.displayLabel, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            if (acc == pickedAccount) Icon(Icons.Default.Check, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = title.isNotBlank(),
                    onClick = {
                        showCreateDialog = false
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { repo.create(title, pickedAccount) }
                            reloadGroups()
                            onMessage(if (ok) "Group created" else "Couldn't create group")
                        }
                    },
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } },
        )
    }

    if (showRenameDialog && selectedGroup != null) {
        val g = selectedGroup!!
        var newTitle by remember(g) { mutableStateOf(g.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename") },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it.take(40) },
                    label = { Text("Group name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newTitle.isNotBlank(),
                    onClick = {
                        showRenameDialog = false
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { repo.rename(g.id, newTitle) }
                            if (ok) selectedGroup = g.copy(title = newTitle.trim())
                            reloadGroups()
                        }
                    },
                ) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") } },
        )
    }

    if (showAddMembers && selectedGroup != null) {
        val activeGroup = selectedGroup!!
        val existingIds = remember(members) { members.map { it.id }.toSet() }
        val candidates = remember(contacts, existingIds) { contacts.filter { it.id !in existingIds } }
        var q by remember { mutableStateOf("") }
        var chosen by remember { mutableStateOf<Set<Long>>(emptySet()) }
        val filtered = remember(candidates, q) {
            if (q.isBlank()) candidates else candidates.filter { it.name.contains(q, ignoreCase = true) }
        }
        Column(
            Modifier
                .fillMaxSize()
                .glassSurface(RoundedCornerShape(0.dp), elevation = 0.dp)
                .pointerInput(Unit) { detectTapGestures { } }
                .systemBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showAddMembers = false }) { Icon(Icons.Default.Close, contentDescription = "Cancel") }
                Text("${chosen.size} selected", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(
                    enabled = chosen.isNotEmpty(),
                    onClick = {
                        showAddMembers = false
                        scope.launch {
                            val count = withContext(Dispatchers.IO) { repo.addMembers(activeGroup.id, chosen) }
                            reloadMembers(activeGroup)
                            reloadGroups()
                            onMessage("Added $count members")
                        }
                    },
                ) { Icon(Icons.Default.Check, contentDescription = "Add", tint = cs.primary) }
            }
            GlassSearchField(value = q, onValueChange = { q = it }, placeholder = "Search contacts")
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.weight(1f)) {
                items(filtered, key = { it.id }) { c ->
                    val isChecked = c.id in chosen
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { chosen = if (isChecked) chosen - c.id else chosen + c.id }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(c.name, c.photoUri, 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(c.name, modifier = Modifier.weight(1f))
                        Checkbox(checked = isChecked, onCheckedChange = null)
                    }
                }
            }
        }
    }
}
