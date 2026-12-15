package com.example.securedialer.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.securedialer.calllog.CallBackSheet
import com.example.securedialer.calllog.CallGroup
import com.example.securedialer.calllog.RecentsScreen
import com.example.securedialer.calllog.RecentsViewModel
import com.example.securedialer.calllog.callKey
import com.example.securedialer.contacts.AddFavouritesScreen
import com.example.securedialer.contacts.Contact
import com.example.securedialer.contacts.ContactDetailScreen
import com.example.securedialer.contacts.ContactDetailsDraft
import com.example.securedialer.contacts.ContactEditorScreen
import com.example.securedialer.contacts.ContactNumber
import com.example.securedialer.contacts.ContactPhone
import com.example.securedialer.contacts.ContactsScreen
import com.example.securedialer.contacts.ContactsSettingsScreen
import com.example.securedialer.contacts.ContactsViewModel
import com.example.securedialer.contacts.FavouritesScreen
import com.example.securedialer.contacts.GroupsScreen
import com.example.securedialer.contacts.MyCardScreen
import com.example.securedialer.contacts.VcfTransfer
import com.example.securedialer.dialer.DialerViewModel
import com.example.securedialer.dialer.ui.DialerHost
import com.example.securedialer.dialer.ui.DialerScreen
import com.example.securedialer.permissions.rememberDialerPermissionState
import com.example.securedialer.recording.RecordingsScreen
import com.example.securedialer.settings.BlockedScreen
import com.example.securedialer.settings.RoleHelper
import com.example.securedialer.settings.SettingsScreen
import com.example.securedialer.settings.SettingsViewModel
import com.example.securedialer.settings.PrivateVaultScreen
import com.example.securedialer.sim.SimInfo
import com.example.securedialer.sim.SimRepository
import com.example.securedialer.ui.common.Avatar
import com.example.securedialer.ui.common.DialpadGlyph
import com.example.securedialer.ui.common.GlassSearchField
import com.example.securedialer.ui.common.RefreshOnResume
import com.example.securedialer.ui.theme.GlassBackground
import com.example.securedialer.ui.theme.glass
import com.example.securedialer.ui.theme.glassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Tab(val label: String, val icon: ImageVector) {
    PHONE("Phone", Icons.Default.Phone),
    CONTACTS("Contacts", Icons.Default.Person),
    FAVOURITES("Favourites", Icons.Default.Star),
}

private data class DetailTarget(
    val contactId: Long?,
    val fallbackTitle: String,
    val fallbackNumber: String,
)

@Composable
fun DialerApp(initialDialNumber: String? = null) {
    val context = LocalContext.current
    val dialerVm: DialerViewModel = viewModel()
    val recentsVm: RecentsViewModel = viewModel()
    val contactsVm: ContactsViewModel = viewModel()
    val settingsVm: SettingsViewModel = viewModel()

    val contactsState by contactsVm.state.collectAsStateWithLifecycle()
    val recentsState by recentsVm.state.collectAsStateWithLifecycle()
    val settingsState by settingsVm.settings.collectAsStateWithLifecycle()

    var activeSims by remember { mutableStateOf<List<SimInfo>>(emptyList()) }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showMessage = remember(scope, snackbar) {
        fun(message: String) {
            scope.launch { snackbar.showSnackbar(message) }
        }
    }

    var tab by rememberSaveable { mutableStateOf(Tab.PHONE) }
    var dialpadOpen by rememberSaveable { mutableStateOf(false) }
    var detailTarget by remember { mutableStateOf<DetailTarget?>(null) }
    var editorDraft by remember { mutableStateOf<ContactDetailsDraft?>(null) }
    var pendingNumberForExisting by remember { mutableStateOf<String?>(null) }

    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var contactsSettingsOpen by rememberSaveable { mutableStateOf(false) }
    var recordingsOpen by rememberSaveable { mutableStateOf(false) }
    var blockedOpen by rememberSaveable { mutableStateOf(false) }
    var vaultOpen by rememberSaveable { mutableStateOf(false) }
    var groupsOpen by rememberSaveable { mutableStateOf(false) }
    var myCardOpen by rememberSaveable { mutableStateOf(false) }
    var favEditOpen by rememberSaveable { mutableStateOf(false) }

    var callTarget by remember { mutableStateOf<Triple<String, String, String?>?>(null) }
    val requestCall = remember { { title: String, number: String, sub: String? -> callTarget = Triple(title, number, sub) } }
    var askedOnLaunch by rememberSaveable { mutableStateOf(false) }
    var askedDefaultDialer by rememberSaveable { mutableStateOf(false) }

    fun refreshSimsAsync() {
        scope.launch {
            activeSims = withContext(Dispatchers.IO) { SimRepository(context).getActiveSims() }
        }
    }

    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

    LaunchedEffect(initialDialNumber) {
        if (!initialDialNumber.isNullOrEmpty()) {
            dialerVm.onContactPicked(initialDialNumber)
            dialpadOpen = true
        }
    }

    LaunchedEffect(contactsState.all) {
        dialerVm.updateContactsForSearch(contactsState.all)
    }

    val permissions = rememberDialerPermissionState(onResult = {
        dialerVm.onPermissionsResult()
        recentsVm.refresh()
        contactsVm.refresh()
        refreshSimsAsync()
        if (!askedDefaultDialer && !RoleHelper.isDefaultDialer(context)) {
            askedDefaultDialer = true
            RoleHelper.dialerRequestIntent(context)?.let { runCatching { roleLauncher.launch(it) } }
        }
    })

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-vcard")) { uri ->
        if (uri != null) {
            scope.launch {
                val n = withContext(Dispatchers.IO) { VcfTransfer.export(context, uri) }
                showMessage(if (n >= 0) "Exported $n contacts" else "Couldn't export contacts")
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val defaultAcc = contactsState.accounts.firstOrNull {
                it.name == settingsState.defaultContactAccountName && it.type == settingsState.defaultContactAccountType
            }
            contactsVm.importVcf(uri, defaultAcc)
        }
    }

    LaunchedEffect(Unit) {
        if (!askedOnLaunch && permissions.missing.isNotEmpty()) {
            askedOnLaunch = true
            permissions.request()
        } else if (!askedDefaultDialer && !RoleHelper.isDefaultDialer(context)) {
            askedDefaultDialer = true
            RoleHelper.dialerRequestIntent(context)?.let { runCatching { roleLauncher.launch(it) } }
        }
    }

    RefreshOnResume {
        recentsVm.refresh()
        contactsVm.refresh()
        refreshSimsAsync()
    }

    LaunchedEffect(contactsVm) { contactsVm.messages.collect { showMessage(it) } }

    BackHandler(enabled = tab != Tab.PHONE) { tab = Tab.PHONE }
    BackHandler(enabled = dialpadOpen && editorDraft == null && detailTarget == null && pendingNumberForExisting == null) {
        dialpadOpen = false
    }
    BackHandler(enabled = detailTarget != null && editorDraft == null) { detailTarget = null }
    BackHandler(enabled = pendingNumberForExisting != null) { pendingNumberForExisting = null }

    fun openDetailForGroup(group: CallGroup) {
        val k = callKey(group.number)
        val matchedContact = if (k.isNotEmpty()) {
            contactsState.all.firstOrNull { c -> c.phones.any { callKey(it.raw) == k } }
        } else null
        detailTarget = DetailTarget(
            contactId = matchedContact?.id,
            fallbackTitle = group.title,
            fallbackNumber = group.number,
        )
    }

    Box(Modifier.fillMaxSize()) {
        GlassBackground(Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = Color.Transparent,
                bottomBar = { GlassNavigationBar(selected = tab, onSelect = { tab = it }) },
                floatingActionButton = {
                    when (tab) {
                        Tab.PHONE -> FloatingActionButton(
                            onClick = { dialpadOpen = true },
                            shape = CircleShape,
                            containerColor = MaterialTheme.glass.call,
                            contentColor = MaterialTheme.glass.onCall,
                        ) {
                            DialpadGlyph(
                                Modifier.size(26.dp),
                                color = MaterialTheme.glass.onCall,
                                description = "Open dialpad",
                            )
                        }
                        Tab.CONTACTS -> FloatingActionButton(
                            onClick = {
                                editorDraft = ContactDetailsDraft(
                                    accountName = settingsState.defaultContactAccountName,
                                    accountType = settingsState.defaultContactAccountType,
                                )
                            },
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add new contact")
                        }
                        Tab.FAVOURITES -> FloatingActionButton(
                            onClick = { favEditOpen = true },
                            shape = CircleShape,
                            containerColor = MaterialTheme.glass.call,
                            contentColor = MaterialTheme.glass.onCall,
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add favourite")
                        }
                    }
                },
            ) { innerPadding ->
                Box(Modifier.padding(innerPadding)) {
                    when (tab) {
                        Tab.PHONE -> RecentsScreen(
                            viewModel = recentsVm,
                            permissions = permissions,
                            onRequestCall = requestCall,
                            onOpenDetail = ::openDetailForGroup,
                            onOpenRecordings = { recordingsOpen = true },
                            onOpenBlocked = { blockedOpen = true },
                            onOpenSettings = { settingsOpen = true },
                            onMessage = showMessage,
                        )
                        Tab.CONTACTS -> ContactsScreen(
                            viewModel = contactsVm,
                            permissions = permissions,
                            myCard = settingsState.myCard,
                            simpleView = settingsState.simpleView,
                            accountFilter = settingsState.contactAccountFilter,
                            sortOrder = settingsState.sortOrder,
                            nameFormat = settingsState.nameFormat,
                            hiddenKeys = settingsState.hiddenContactKeys,
                            onOpenContact = { c ->
                                detailTarget = DetailTarget(c.id, c.name, c.primary?.raw.orEmpty())
                            },
                            onOpenGroups = { groupsOpen = true },
                            onOpenMyCard = { myCardOpen = true },
                            onOpenVault = { vaultOpen = true },
                            onOpenContactsSettings = { contactsSettingsOpen = true },
                        )
                        Tab.FAVOURITES -> FavouritesScreen(
                            viewModel = contactsVm,
                            permissions = permissions,
                            favouriteOrder = settingsState.favouriteOrder,
                            hiddenKeys = settingsState.hiddenContactKeys,
                            onSaveOrder = settingsVm::setFavouriteOrder,
                            onRequestCall = requestCall,
                            onOpenContact = { c ->
                                detailTarget = DetailTarget(c.id, c.name, c.primary?.raw.orEmpty())
                            },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = dialpadOpen,
            enter = fadeIn(tween(110)),
            exit = fadeOut(tween(90)),
        ) {
            GlassBackground(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
                DialerScreen(
                    viewModel = dialerVm,
                    onClose = { dialpadOpen = false },
                    onRequestCallSheet = { title, num -> requestCall(title, num, null) },
                    onCreateContact = { num ->
                        editorDraft = ContactDetailsDraft(
                            accountName = settingsState.defaultContactAccountName,
                            accountType = settingsState.defaultContactAccountType,
                            phones = listOf(ContactPhone(num, ContactNumber.dialable(num), "Mobile")),
                        )
                    },
                    onAddToExistingContact = { num -> pendingNumberForExisting = num },
                    onOpenContact = { c -> detailTarget = DetailTarget(c.id, c.name, c.primary?.raw.orEmpty()) },
                    modifier = Modifier.systemBarsPadding(),
                )
            }
        }

        if (settingsOpen) {
            GlassBackground(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
                SettingsScreen(
                    sims = activeSims,
                    onBack = { settingsOpen = false },
                    onOpenRecordings = { recordingsOpen = true },
                    onMessage = showMessage,
                )
            }
        }

        if (contactsSettingsOpen) {
            GlassBackground(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
                ContactsSettingsScreen(
                    contactsVm = contactsVm,
                    onImportVcf = { importLauncher.launch(arrayOf("text/x-vcard", "text/vcard", "*/*")) },
                    onExportVcf = { exportLauncher.launch("contacts.vcf") },
                    onBack = { contactsSettingsOpen = false },
                )
            }
        }

        if (recordingsOpen) {
            GlassBackground(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
                RecordingsScreen(onBack = { recordingsOpen = false }, onMessage = showMessage)
            }
        }

        if (blockedOpen) {
            GlassBackground(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
                BlockedScreen(
                    sims = activeSims,
                    contacts = contactsState.all,
                    recentGroups = recentsState.groups,
                    onBack = { blockedOpen = false },
                    onMessage = showMessage,
                )
            }
        }

        if (vaultOpen) {
            GlassBackground(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
                PrivateVaultScreen(
                    settingsVm = settingsVm,
                    allContacts = contactsState.all,
                    hiddenLogEntries = recentsVm.hiddenEntries(settingsState.hiddenContactKeys),
                    onCall = { title, num -> requestCall(title, num, null) },
                    onOpenContact = { c -> detailTarget = DetailTarget(c.id, c.name, c.primary?.raw.orEmpty()) },
                    onBack = { vaultOpen = false },
                    onMessage = showMessage,
                )
            }
        }

        if (groupsOpen) {
            GlassBackground(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
                GroupsScreen(
                    contacts = contactsState.all,
                    accounts = contactsState.accounts,
                    onBack = { groupsOpen = false },
                    onOpenContact = { c -> detailTarget = DetailTarget(c.id, c.name, c.primary?.raw.orEmpty()) },
                    onMessage = showMessage,
                )
            }
        }

        if (myCardOpen) {
            MyCardScreen(
                card = settingsState.myCard,
                onSaveCard = { updated ->
                    settingsVm.setMyCard(updated)
                    showMessage("My card updated")
                },
                onBack = { myCardOpen = false },
                onMessage = showMessage,
            )
        }

        if (favEditOpen) {
            GlassBackground(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
                AddFavouritesScreen(
                    contacts = contactsState.all,
                    onClose = { favEditOpen = false },
                    onConfirm = {
                        contactsVm.applyFavourites(it)
                        favEditOpen = false
                    },
                )
            }
        }

        detailTarget?.let { target ->
            val targetKey = callKey(target.fallbackNumber)
            val resolvedContact = remember(contactsState.all, target) {
                target.contactId?.let { id -> contactsState.all.firstOrNull { it.id == id } }
                    ?: if (targetKey.isNotEmpty()) {
                        contactsState.all.firstOrNull { c -> c.phones.any { callKey(it.raw) == targetKey } }
                    } else null
            }
            val allNumbers = remember(resolvedContact, target) {
                resolvedContact?.phones?.map { it.raw } ?: listOfNotNull(target.fallbackNumber.takeIf { it.isNotBlank() })
            }
            val history = remember(allNumbers, recentsState.groups) {
                recentsVm.historyForNumbers(allNumbers)
            }
            val primaryKey = callKey(resolvedContact?.primary?.dialable ?: target.fallbackNumber)
            val isBlocked = primaryKey.isNotEmpty() && primaryKey in recentsState.blockedKeys
            val isVmBlocked = primaryKey.isNotEmpty() && primaryKey in recentsState.voicemailKeys
            val isHiddenInVault = primaryKey.isNotEmpty() && primaryKey in settingsState.hiddenContactKeys
            val note = settingsState.callerNotes[primaryKey].orEmpty()

            ContactDetailScreen(
                contact = resolvedContact,
                fallbackTitle = target.fallbackTitle,
                fallbackNumber = target.fallbackNumber,
                isBlocked = isBlocked,
                isVoicemailBlocked = isVmBlocked,
                isHiddenInVault = isHiddenInVault,
                callHistory = history,
                callerNote = note,
                onBack = { detailTarget = null },
                onCall = { number -> requestCall(resolvedContact?.name ?: target.fallbackTitle, number, null) },
                onEdit = {
                    val cid = resolvedContact?.id ?: return@ContactDetailScreen
                    scope.launch {
                        editorDraft = contactsVm.loadDraft(cid) ?: ContactDetailsDraft(
                            contactId = cid,
                            displayName = resolvedContact.name,
                            phones = resolvedContact.phones,
                        )
                    }
                },
                onNewContact = { num ->
                    editorDraft = ContactDetailsDraft(
                        accountName = settingsState.defaultContactAccountName,
                        accountType = settingsState.defaultContactAccountType,
                        phones = listOf(ContactPhone(num, ContactNumber.dialable(num), "Mobile")),
                    )
                },
                onToggleStar = { resolvedContact?.let(contactsVm::toggleStar) },
                onToggleBlock = { num, name -> recentsVm.toggleBlock(num, name) },
                onToggleVoicemailBlock = { num -> recentsVm.toggleVoicemailBlock(num) },
                onToggleHideInVault = { num ->
                    val k = callKey(num)
                    if (k.isNotEmpty()) {
                        if (!settingsState.hasVaultPin) {
                            detailTarget = null
                            vaultOpen = true
                            showMessage("Set up a Private Vault PIN first")
                        } else {
                            settingsVm.setHiddenKey(k, !isHiddenInVault)
                            showMessage(if (isHiddenInVault) "Removed from Private vault" else "Hidden in Private vault")
                        }
                    }
                },
                onSaveNote = { newNote ->
                    if (primaryKey.isNotEmpty()) {
                        settingsVm.setCallerNote(primaryKey, newNote)
                        showMessage("Call note saved")
                    }
                },
                onEraseHistory = { recentsVm.clearHistoryForNumbers(allNumbers) },
                onDelete = {
                    resolvedContact?.let { c ->
                        detailTarget = null
                        contactsVm.delete(c)
                    }
                },
                onMessage = showMessage,
            )
        }

        pendingNumberForExisting?.let { newNumber ->
            ExistingContactPickerOverlay(
                contacts = contactsState.all,
                onPick = { picked ->
                    pendingNumberForExisting = null
                    scope.launch {
                        val base = contactsVm.loadDraft(picked.id) ?: ContactDetailsDraft(
                            contactId = picked.id,
                            displayName = picked.name,
                            phones = picked.phones,
                        )
                        editorDraft = base.copy(
                            phones = base.phones + ContactPhone(newNumber, ContactNumber.dialable(newNumber), "Mobile")
                        )
                    }
                },
                onDismiss = { pendingNumberForExisting = null },
            )
        }

        editorDraft?.let { draft ->
            ContactEditorScreen(
                initialDraft = draft,
                accounts = contactsState.accounts,
                groups = contactsState.groups,
                onSave = { updated ->
                    contactsVm.saveContact(updated) { ok ->
                        if (ok) editorDraft = null
                    }
                },
                onCancel = { editorDraft = null },
            )
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 88.dp),
        )
    }

    callTarget?.let { (title, number, sub) ->
        CallBackSheet(
            title = title,
            number = number,
            subtitle = sub,
            sims = activeSims,
            onSim = { sim -> callTarget = null; dialerVm.callWithSim(number, sim) },
            onIp = { app -> callTarget = null; dialerVm.placeIpCall(number, app) },
            onDismiss = { callTarget = null },
        )
    }

    DialerHost(viewModel = dialerVm, permissions = permissions, snackbar = snackbar)
}

@Composable
private fun ExistingContactPickerOverlay(
    contacts: List<Contact>,
    onPick: (Contact) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(contacts, query) {
        val q = query.trim()
        if (q.isEmpty()) contacts else contacts.filter { it.name.contains(q, ignoreCase = true) }
    }
    GlassBackground(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
                Text("Save to existing contact", style = MaterialTheme.typography.titleMedium)
            }
            GlassSearchField(value = query, onValueChange = { query = it }, placeholder = "Search contact")
            Spacer(Modifier.size(10.dp))
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().glassSurface(RoundedCornerShape(24.dp), elevation = 0.dp),
            ) {
                items(filtered, key = { it.id }) { contact ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(contact) }.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(contact.name, contact.photoUri, 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(contact.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            contact.primary?.let { Text(it.raw, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
            Spacer(Modifier.size(12.dp))
        }
    }
}

@Composable
private fun GlassNavigationBar(selected: Tab, onSelect: (Tab) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .glassSurface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                elevation = 0.dp,
            ),
    ) {
        NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp) {
            Tab.entries.forEach { item ->
                NavigationBarItem(
                    selected = item == selected,
                    onClick = { onSelect(item) },
                    icon = { Icon(item.icon, contentDescription = null) },
                    label = { Text(item.label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = cs.onPrimaryContainer,
                        selectedTextColor = cs.primary,
                        indicatorColor = cs.primaryContainer,
                        unselectedIconColor = cs.onSurfaceVariant,
                        unselectedTextColor = cs.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}
