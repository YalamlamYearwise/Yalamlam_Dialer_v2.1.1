package com.example.securedialer.contacts

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securedialer.ui.common.Avatar
import com.example.securedialer.ui.common.MessageGlyph
import com.example.securedialer.ui.theme.GlassBackground
import com.example.securedialer.ui.theme.glass
import com.example.securedialer.ui.theme.glassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

private fun ensureTrailingPhone(list: List<ContactPhone>): List<ContactPhone> {
    val cleaned = list.ifEmpty { listOf(ContactPhone("", null, "Mobile")) }
    return if (cleaned.last().raw.isNotBlank()) cleaned + ContactPhone("", null, "Mobile") else cleaned
}

private fun ensureTrailingEmail(list: List<ContactEmail>): List<ContactEmail> {
    val cleaned = list.ifEmpty { listOf(ContactEmail("", "Home")) }
    if (cleaned.last().address.isNotBlank()) {
        val (nextType, nextLbl) = when (cleaned.size) {
            1 -> Email.TYPE_WORK to "Work"
            else -> Email.TYPE_OTHER to "Other"
        }
        return cleaned + ContactEmail("", nextLbl, nextType)
    }
    return cleaned
}

private fun ensureTrailingLabeled(list: List<ContactLabeledValue>, defaults: List<String>): List<ContactLabeledValue> {
    val cleaned = list.ifEmpty { listOf(ContactLabeledValue("", defaults.first())) }
    if (cleaned.last().value.isNotBlank()) {
        val nextLbl = defaults.getOrElse(cleaned.size) { defaults.last() }
        return cleaned + ContactLabeledValue("", nextLbl)
    }
    return cleaned
}

private fun ensureTrailingText(list: List<String>): List<String> {
    val cleaned = list.ifEmpty { listOf("") }
    return if (cleaned.last().isNotBlank()) cleaned + "" else cleaned
}

@Composable
fun ContactEditorScreen(
    initialDraft: ContactDetailsDraft,
    accounts: List<ContactAccount>,
    groups: List<ContactGroup>,
    onSave: (ContactDetailsDraft) -> Unit,
    onCancel: () -> Unit,
    isMyCard: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val g = MaterialTheme.glass
    val isEdit = initialDraft.contactId != null || isMyCard

    val saveAccounts = remember(accounts) {
        accounts.filter { it.isDefaultEligible }.ifEmpty { accounts }
    }
    var selectedAccount by remember(initialDraft, saveAccounts) {
        mutableStateOf(
            saveAccounts.firstOrNull { it.name == initialDraft.accountName && it.type == initialDraft.accountType }
                ?: saveAccounts.firstOrNull()
                ?: ContactAccount(null, null, "Phone (phone contacts)")
        )
    }

    var displayName by remember(initialDraft) { mutableStateOf(initialDraft.displayName) }
    var prefix by remember(initialDraft) { mutableStateOf(initialDraft.prefix) }
    var firstName by remember(initialDraft) { mutableStateOf(initialDraft.firstName) }
    var middleName by remember(initialDraft) { mutableStateOf(initialDraft.middleName) }
    var lastName by remember(initialDraft) { mutableStateOf(initialDraft.lastName) }
    var suffix by remember(initialDraft) { mutableStateOf(initialDraft.suffix) }

    var phoneticGiven by remember(initialDraft) { mutableStateOf(initialDraft.phoneticName) }
    var phoneticMiddle by remember(initialDraft) { mutableStateOf(initialDraft.phoneticMiddle) }
    var phoneticSurname by remember(initialDraft) { mutableStateOf(initialDraft.phoneticLast) }
    var expandPhonetic by remember {
        mutableStateOf(initialDraft.phoneticMiddle.isNotBlank() || initialDraft.phoneticLast.isNotBlank())
    }
    var focusPhoneticOnExpand by remember { mutableStateOf(false) }
    val phoneticSurnameFocus = remember { FocusRequester() }

    var expandName by remember {
        mutableStateOf(
            initialDraft.prefix.isNotBlank() || initialDraft.middleName.isNotBlank() ||
                initialDraft.suffix.isNotBlank() || initialDraft.phoneticName.isNotBlank() ||
                initialDraft.phoneticMiddle.isNotBlank() || initialDraft.phoneticLast.isNotBlank()
        )
    }
    var focusFirstOnExpand by remember { mutableStateOf(false) }
    val firstNameFocus = remember { FocusRequester() }

    var organization by remember(initialDraft) { mutableStateOf(initialDraft.organization) }
    var title by remember(initialDraft) { mutableStateOf(initialDraft.title) }
    var expandOrg by remember { mutableStateOf(initialDraft.organization.isNotBlank() || initialDraft.title.isNotBlank()) }

    var phones by remember(initialDraft) {
        mutableStateOf(ensureTrailingPhone(initialDraft.phones))
    }
    var emails by remember(initialDraft) {
        mutableStateOf(ensureTrailingEmail(initialDraft.emails))
    }

    var im by remember(initialDraft) { mutableStateOf(initialDraft.im) }
    var imLabel by remember(initialDraft) { mutableStateOf(initialDraft.imLabel) }

    val initAddresses = remember(initialDraft) {
        initialDraft.addresses.ifEmpty {
            listOfNotNull(initialDraft.address.takeIf { it.isNotBlank() }?.let { ContactLabeledValue(it, initialDraft.addressLabel) })
        }
    }
    var addresses by remember(initialDraft) {
        mutableStateOf(ensureTrailingLabeled(initAddresses, listOf("Home", "Work", "Other")))
    }

    val initWebsites = remember(initialDraft) {
        initialDraft.websites.ifEmpty { listOfNotNull(initialDraft.website.takeIf { it.isNotBlank() }) }
    }
    var websites by remember(initialDraft) { mutableStateOf(ensureTrailingText(initWebsites)) }

    val initSips = remember(initialDraft) {
        initialDraft.internetCalls.ifEmpty { listOfNotNull(initialDraft.internetCall.takeIf { it.isNotBlank() }) }
    }
    var internetCalls by remember(initialDraft) { mutableStateOf(ensureTrailingText(initSips)) }

    val initDates = remember(initialDraft) {
        initialDraft.dates.ifEmpty {
            listOfNotNull(initialDraft.birthday.takeIf { it.isNotBlank() }?.let { ContactLabeledValue(it, initialDraft.dateLabel) })
        }
    }
    var dates by remember(initialDraft) {
        mutableStateOf(ensureTrailingLabeled(initDates, listOf("Birthday", "Anniversary", "Important date")))
    }

    val initRels = remember(initialDraft) {
        initialDraft.relationships.ifEmpty {
            listOfNotNull(initialDraft.relationship.takeIf { it.isNotBlank() }?.let { ContactLabeledValue(it, initialDraft.relationshipLabel) })
        }
    }
    var relationships by remember(initialDraft) {
        mutableStateOf(ensureTrailingLabeled(initRels, listOf("Assistant", "Brother", "Child")))
    }

    var nickname by remember(initialDraft) { mutableStateOf(initialDraft.nickname) }
    var note by remember(initialDraft) { mutableStateOf(initialDraft.note) }
    var ringtoneUri by remember(initialDraft) { mutableStateOf(initialDraft.ringtoneUri) }
    var ringtoneTitle by remember(initialDraft) {
        mutableStateOf(
            initialDraft.ringtoneUri?.let { u ->
                runCatching { RingtoneManager.getRingtone(context, Uri.parse(u))?.getTitle(context) }.getOrNull()
            } ?: "Default"
        )
    }

    var localGroups by remember(groups) { mutableStateOf(groups) }
    var selectedGroupId by remember(initialDraft) { mutableStateOf(initialDraft.groupId) }
    var photoBytes by remember(initialDraft) { mutableStateOf(initialDraft.photoBytes) }

    var showMoreFields by remember {
        mutableStateOf(
            initialDraft.im.isNotBlank() || initWebsites.isNotEmpty() ||
                initAddresses.isNotEmpty() || initDates.isNotEmpty() ||
                initialDraft.nickname.isNotBlank() || initSips.isNotEmpty() ||
                initRels.isNotEmpty() || initialDraft.phoneticName.isNotBlank() ||
                initialDraft.phoneticMiddle.isNotBlank() || initialDraft.phoneticLast.isNotBlank() ||
                initialDraft.ringtoneUri != null
        )
    }
    var showAccountMenu by remember { mutableStateOf(false) }
    var showGroupPicker by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var customPhoneIndex by remember { mutableStateOf<Int?>(null) }
    var customEmailIndex by remember { mutableStateOf<Int?>(null) }
    var customTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var datePickerTargetIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(expandName) {
        if (expandName && focusFirstOnExpand) {
            focusFirstOnExpand = false
            runCatching { firstNameFocus.requestFocus() }
        }
    }

    LaunchedEffect(expandPhonetic) {
        if (expandPhonetic && focusPhoneticOnExpand) {
            focusPhoneticOnExpand = false
            runCatching { phoneticSurnameFocus.requestFocus() }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }
                .getOrNull()?.let { photoBytes = it }
        }
    }

    val ringtoneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            ringtoneUri = pickedUri?.toString().orEmpty()
            ringtoneTitle = pickedUri?.let {
                runCatching { RingtoneManager.getRingtone(context, it)?.getTitle(context) }.getOrNull()
            } ?: "Default"
        }
    }

    fun triggerExpandName(requestFocus: Boolean) {
        if (!expandName) {
            if (firstName.isBlank() && displayName.isNotBlank()) {
                val parts = displayName.trim().split(Regex("\\s+"))
                firstName = parts.firstOrNull().orEmpty()
                if (parts.size > 2) {
                    middleName = parts.drop(1).dropLast(1).joinToString(" ")
                    lastName = parts.last()
                } else if (parts.size == 2) {
                    lastName = parts.last()
                }
            }
            focusFirstOnExpand = requestFocus
            expandName = true
        }
    }

    fun triggerExpandPhonetic() {
        if (!expandPhonetic) {
            if (phoneticSurname.isBlank() && phoneticGiven.isNotBlank()) {
                val parts = phoneticGiven.trim().split(Regex("\\s+"))
                if (parts.size >= 2) {
                    phoneticGiven = parts.first()
                    if (parts.size > 2) {
                        phoneticMiddle = parts.drop(1).dropLast(1).joinToString(" ")
                    }
                    phoneticSurname = parts.last()
                }
            }
            focusPhoneticOnExpand = true
            expandPhonetic = true
        }
    }

    val hasChanges = remember(
        displayName, prefix, firstName, middleName, lastName, suffix,
        phoneticGiven, phoneticMiddle, phoneticSurname, organization, title,
        phones, emails, addresses, websites, internetCalls, dates, relationships,
        im, nickname, note, selectedGroupId, ringtoneUri, photoBytes
    ) {
        displayName != initialDraft.displayName ||
            prefix != initialDraft.prefix ||
            firstName != initialDraft.firstName ||
            middleName != initialDraft.middleName ||
            lastName != initialDraft.lastName ||
            suffix != initialDraft.suffix ||
            phoneticGiven != initialDraft.phoneticName ||
            phoneticMiddle != initialDraft.phoneticMiddle ||
            phoneticSurname != initialDraft.phoneticLast ||
            organization != initialDraft.organization ||
            title != initialDraft.title ||
            phones.filter { it.raw.isNotBlank() }.map { it.raw to it.label } !=
                initialDraft.phones.filter { it.raw.isNotBlank() }.map { it.raw to it.label } ||
            emails.filter { it.address.isNotBlank() }.map { it.address to it.label } !=
                initialDraft.emails.filter { it.address.isNotBlank() }.map { it.address to it.label } ||
            addresses.filter { it.value.isNotBlank() } != initAddresses ||
            websites.filter { it.isNotBlank() } != initWebsites ||
            internetCalls.filter { it.isNotBlank() } != initSips ||
            dates.filter { it.value.isNotBlank() } != initDates ||
            relationships.filter { it.value.isNotBlank() } != initRels ||
            im != initialDraft.im ||
            nickname != initialDraft.nickname ||
            note != initialDraft.note ||
            selectedGroupId != initialDraft.groupId ||
            ringtoneUri != initialDraft.ringtoneUri ||
            photoBytes != null
    }

    fun buildCurrentDraft(): ContactDetailsDraft {
        val partsName = listOf(prefix, firstName, middleName, lastName, suffix).filter { it.isNotBlank() }.joinToString(" ")
        val cleanPhones = phones.filter { it.raw.isNotBlank() }
        val cleanEmails = emails.filter { it.address.isNotBlank() }
        val cleanAddrs = addresses.filter { it.value.isNotBlank() }
        val cleanWebs = websites.filter { it.isNotBlank() }.map { it.trim() }
        val cleanSips = internetCalls.filter { it.isNotBlank() }.map { it.trim() }
        val cleanDates = dates.filter { it.value.isNotBlank() }
        val cleanRels = relationships.filter { it.value.isNotBlank() }

        return initialDraft.copy(
            accountName = selectedAccount.name,
            accountType = selectedAccount.type,
            displayName = if (expandName && partsName.isNotBlank()) partsName else displayName.trim(),
            prefix = prefix.trim(),
            firstName = firstName.trim(),
            middleName = middleName.trim(),
            lastName = lastName.trim(),
            suffix = suffix.trim(),
            phoneticName = phoneticGiven.trim(),
            phoneticMiddle = phoneticMiddle.trim(),
            phoneticLast = phoneticSurname.trim(),
            organization = organization.trim(),
            title = title.trim(),
            phones = cleanPhones,
            emails = cleanEmails,
            im = im.trim(),
            imLabel = imLabel,
            address = cleanAddrs.firstOrNull()?.value.orEmpty(),
            addressLabel = cleanAddrs.firstOrNull()?.label ?: "Home",
            addresses = cleanAddrs,
            website = cleanWebs.firstOrNull().orEmpty(),
            websites = cleanWebs,
            internetCall = cleanSips.firstOrNull().orEmpty(),
            internetCalls = cleanSips,
            birthday = cleanDates.firstOrNull()?.value.orEmpty(),
            dateLabel = cleanDates.firstOrNull()?.label ?: "Birthday",
            dates = cleanDates,
            relationship = cleanRels.firstOrNull()?.value.orEmpty(),
            relationshipLabel = cleanRels.firstOrNull()?.label ?: "Assistant",
            relationships = cleanRels,
            nickname = nickname.trim(),
            note = note.trim(),
            groupId = selectedGroupId,
            ringtoneUri = ringtoneUri,
            photoBytes = photoBytes,
        )
    }

    fun handleBack() {
        when {
            showGroupPicker -> showGroupPicker = false
            hasChanges -> showDiscardDialog = true
            else -> onCancel()
        }
    }

    BackHandler { handleBack() }

    GlassBackground(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            // Top bar: X | New contact / Edit contact | Checkmark
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = ::handleBack) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel", tint = cs.onSurface)
                }
                Text(
                    when {
                        isMyCard -> "Edit My Card"
                        isEdit -> "Edit contact"
                        else -> "New contact"
                    },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onSave(buildCurrentDraft()) }) {
                    Icon(Icons.Default.Check, contentDescription = "Save contact", tint = cs.primary)
                }
            }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(6.dp))
                if (isMyCard) {
                    Avatar(displayName.ifBlank { "My card" }, null, 72.dp)
                } else {
                    Box(
                        Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(cs.surfaceContainerHigh)
                            .border(1.dp, g.borderTop, CircleShape)
                            .clickable { photoPicker.launch("image/*") },
                        contentAlignment = Alignment.Center,
                    ) {
                        val bmp = remember(photoBytes) {
                            photoBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
                        }
                        if (bmp != null) {
                            Image(bmp, contentDescription = "Contact photo", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            CameraGlyph(Modifier.size(28.dp), color = cs.onSurfaceVariant)
                        }
                    }

                    if (!isEdit) {
                        Spacer(Modifier.height(10.dp))
                        val isGoogle = selectedAccount.type?.contains("google", true) == true
                        val accountHeader = when {
                            isGoogle -> "Save to Google"
                            selectedAccount.type == "sim" -> "Save to ${selectedAccount.name ?: "SIM"}"
                            else -> "Save to Phone"
                        }
                        val accountSub = when {
                            isGoogle -> selectedAccount.name.orEmpty()
                            selectedAccount.type == "sim" -> selectedAccount.displayLabel
                            else -> "Phone contacts"
                        }
                        Box {
                            Column(
                                Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showAccountMenu = true }
                                    .padding(horizontal = 14.dp, vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(accountHeader, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = cs.onSurface)
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                }
                                if (accountSub.isNotBlank()) {
                                    Text(accountSub, fontSize = 12.sp, color = cs.onSurfaceVariant)
                                }
                            }
                            DropdownMenu(expanded = showAccountMenu, onDismissRequest = { showAccountMenu = false }) {
                                saveAccounts.forEach { acc ->
                                    DropdownMenuItem(
                                        text = { Text(acc.displayLabel) },
                                        onClick = { selectedAccount = acc; showAccountMenu = false },
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // CARD 1: Name (tap expands Prefix/First/Middle/Last/Suffix; tap Phonetic expands Surname/Middle/Given)
                EditorCard {
                    if (!expandName) {
                        EditorFieldRow(
                            value = displayName,
                            onValueChange = { displayName = it },
                            placeholder = "Name",
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
                            trailingIcon = {
                                IconButton(onClick = { triggerExpandName(requestFocus = true) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Expand name", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            },
                            modifier = Modifier.onFocusChanged { if (it.isFocused) triggerExpandName(requestFocus = true) },
                        )
                    } else {
                        EditorFieldRow(
                            value = prefix,
                            onValueChange = { prefix = it },
                            placeholder = "Name prefix",
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        displayName = listOf(prefix, firstName, middleName, lastName, suffix).filter { it.isNotBlank() }.joinToString(" ")
                                        expandName = false
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Collapse name", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            },
                        )
                        CardDivider()
                        EditorFieldRow(
                            value = firstName,
                            onValueChange = { firstName = it },
                            placeholder = "First name",
                            fieldModifier = Modifier.focusRequester(firstNameFocus),
                        )
                        CardDivider()
                        EditorFieldRow(value = middleName, onValueChange = { middleName = it }, placeholder = "Middle name")
                        CardDivider()
                        EditorFieldRow(value = lastName, onValueChange = { lastName = it }, placeholder = "Last name")
                        CardDivider()
                        EditorFieldRow(value = suffix, onValueChange = { suffix = it }, placeholder = "Name suffix")

                        if (showMoreFields || phoneticGiven.isNotBlank() || expandPhonetic) {
                            CardDivider()
                            if (!expandPhonetic) {
                                EditorFieldRow(
                                    value = phoneticGiven,
                                    onValueChange = { phoneticGiven = it },
                                    placeholder = "Phonetic name",
                                    modifier = Modifier.onFocusChanged { if (it.isFocused) triggerExpandPhonetic() },
                                    trailingIcon = {
                                        IconButton(onClick = ::triggerExpandPhonetic, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Expand phonetic name", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                        }
                                    },
                                )
                            } else {
                                EditorFieldRow(
                                    value = phoneticSurname,
                                    onValueChange = { phoneticSurname = it },
                                    placeholder = "Phonetic surname",
                                    fieldModifier = Modifier.focusRequester(phoneticSurnameFocus),
                                    trailingIcon = {
                                        IconButton(onClick = { expandPhonetic = false }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Collapse phonetic", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                        }
                                    },
                                )
                                CardDivider()
                                EditorFieldRow(value = phoneticMiddle, onValueChange = { phoneticMiddle = it }, placeholder = "Phonetic middle name")
                                CardDivider()
                                EditorFieldRow(value = phoneticGiven, onValueChange = { phoneticGiven = it }, placeholder = "Phonetic given name")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // CARD 2: Organization -> expands Title on tap/focus
                EditorCard {
                    EditorFieldRow(
                        value = organization,
                        onValueChange = { organization = it },
                        placeholder = "Organization",
                        leadingIcon = { WorkGlyph(Modifier.size(20.dp), color = cs.onSurfaceVariant) },
                        modifier = Modifier.onFocusChanged { if (it.isFocused && !expandOrg) expandOrg = true },
                    )
                    AnimatedVisibility(visible = expandOrg) {
                        Column {
                            CardDivider()
                            EditorFieldRow(value = title, onValueChange = { title = it }, placeholder = "Title")
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // CARD 3: Phone numbers (auto-adds new blank row as soon as last row is typed!)
                EditorCard {
                    phones.forEachIndexed { idx, phone ->
                        var typeMenu by remember { mutableStateOf(false) }
                        if (idx > 0) CardDivider()
                        val showRemove = phone.raw.isNotEmpty() || idx < phones.lastIndex
                        Row(
                            Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.width(28.dp), contentAlignment = Alignment.CenterStart) {
                                if (idx == 0) Icon(Icons.Default.Call, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            }
                            Box {
                                Row(
                                    Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { typeMenu = true }
                                        .padding(vertical = 10.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(phone.label, fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 1)
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                }
                                DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                                    listOf(
                                        Phone.TYPE_MOBILE to "Mobile",
                                        Phone.TYPE_WORK to "Work",
                                        Phone.TYPE_HOME to "Home",
                                        Phone.TYPE_MAIN to "Main",
                                        Phone.TYPE_FAX_WORK to "Work Fax",
                                        Phone.TYPE_FAX_HOME to "Home Fax",
                                        Phone.TYPE_PAGER to "Pager",
                                        Phone.TYPE_OTHER to "Other",
                                    ).forEach { (typeVal, typeLabel) ->
                                        DropdownMenuItem(text = { Text(typeLabel) }, onClick = {
                                            phones = ensureTrailingPhone(phones.toMutableList().apply { this[idx] = phone.copy(type = typeVal, label = typeLabel) })
                                            typeMenu = false
                                        })
                                    }
                                    DropdownMenuItem(text = { Text("Custom") }, onClick = {
                                        typeMenu = false
                                        customPhoneIndex = idx
                                    })
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            FlatInput(
                                value = phone.raw,
                                onValueChange = { next ->
                                    val updated = phones.toMutableList().apply {
                                        this[idx] = phone.copy(raw = next, dialable = ContactNumber.dialable(next))
                                    }
                                    phones = ensureTrailingPhone(updated)
                                },
                                placeholder = "Phone number",
                                keyboardType = KeyboardType.Phone,
                                modifier = Modifier.weight(1f),
                            )
                            if (showRemove) {
                                IconButton(
                                    onClick = {
                                        val next = if (phones.size > 1) phones.toMutableList().apply { removeAt(idx) }
                                        else listOf(phone.copy(raw = "", dialable = null))
                                        phones = ensureTrailingPhone(next)
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove", tint = cs.onSurfaceVariant, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // CARD 4: Emails (auto-adds new blank row as soon as last row is typed!)
                EditorCard {
                    emails.forEachIndexed { idx, email ->
                        var emailMenu by remember { mutableStateOf(false) }
                        if (idx > 0) CardDivider()
                        val showRemove = email.address.isNotEmpty() || idx < emails.lastIndex
                        Row(
                            Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.width(28.dp), contentAlignment = Alignment.CenterStart) {
                                if (idx == 0) Icon(Icons.Default.Email, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            }
                            Box {
                                Row(
                                    Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { emailMenu = true }
                                        .padding(vertical = 10.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(email.label, fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 1)
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                }
                                DropdownMenu(expanded = emailMenu, onDismissRequest = { emailMenu = false }) {
                                    listOf(Email.TYPE_HOME to "Home", Email.TYPE_WORK to "Work", Email.TYPE_OTHER to "Other").forEach { (tv, tl) ->
                                        DropdownMenuItem(text = { Text(tl) }, onClick = {
                                            emails = ensureTrailingEmail(emails.toMutableList().apply { this[idx] = email.copy(type = tv, label = tl) })
                                            emailMenu = false
                                        })
                                    }
                                    DropdownMenuItem(text = { Text("Custom") }, onClick = {
                                        emailMenu = false
                                        customEmailIndex = idx
                                    })
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            FlatInput(
                                value = email.address,
                                onValueChange = { next ->
                                    val updated = emails.toMutableList().apply { this[idx] = email.copy(address = next) }
                                    emails = ensureTrailingEmail(updated)
                                },
                                placeholder = "Email",
                                keyboardType = KeyboardType.Email,
                                modifier = Modifier.weight(1f),
                            )
                            if (showRemove) {
                                IconButton(
                                    onClick = {
                                        val next = if (emails.size > 1) emails.toMutableList().apply { removeAt(idx) }
                                        else listOf(email.copy(address = ""))
                                        emails = ensureTrailingEmail(next)
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove", tint = cs.onSurfaceVariant, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // CARD 5: Notes
                EditorCard {
                    EditorFieldRow(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = "Notes",
                        singleLine = false,
                        leadingIcon = { NotesGlyph(Modifier.size(20.dp), color = cs.onSurfaceVariant) },
                    )
                }

                if (!isMyCard) {
                    Spacer(Modifier.height(10.dp))
                    // CARD 6: Group
                    val activeGroupName = localGroups.firstOrNull { it.id == selectedGroupId }?.title ?: "None"
                    EditorCard {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { showGroupPicker = true }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GroupGlyph(Modifier.size(20.dp), color = cs.onSurfaceVariant)
                            Spacer(Modifier.width(12.dp))
                            Text("Group", fontSize = 15.sp, color = cs.onSurface, modifier = Modifier.weight(1f))
                            Text(activeGroupName, fontSize = 14.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (!showMoreFields) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                showMoreFields = true
                                expandName = true
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(22.dp).clip(CircleShape).background(g.call),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = g.onCall, modifier = Modifier.size(15.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Add more fields", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = g.call)
                    }
                } else {
                    // IM Card
                    EditorCard {
                        var imMenu by remember { mutableStateOf(false) }
                        LabelledFlatRow(
                            leadingIcon = { MessageGlyph(Modifier.size(19.dp), color = cs.onSurfaceVariant) },
                            label = imLabel,
                            onLabelClick = { imMenu = true },
                            value = im,
                            onValueChange = { im = it },
                            placeholder = "IM",
                            menuExpanded = imMenu,
                            onMenuDismiss = { imMenu = false },
                            menuContent = {
                                listOf("AIM", "Windows Live", "Yahoo", "Skype", "QQ", "Hangouts", "ICQ", "Jabber").forEach { lbl ->
                                    DropdownMenuItem(text = { Text(lbl) }, onClick = { imLabel = lbl; imMenu = false })
                                }
                                DropdownMenuItem(text = { Text("Custom") }, onClick = { imMenu = false; customTarget = "IM" to 0 })
                            },
                        )
                    }

                    if (!isMyCard) {
                        Spacer(Modifier.height(10.dp))
                        // Ringtone Card
                        EditorCard {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val i = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Ringtone")
                                            ringtoneUri?.takeIf { it.isNotBlank() }?.let {
                                                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it))
                                            }
                                        }
                                        runCatching { ringtoneLauncher.launch(i) }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(12.dp))
                                Text("Ringtone", fontSize = 15.sp, color = cs.onSurface, modifier = Modifier.weight(1f))
                                Text(ringtoneTitle, fontSize = 14.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Address Card (auto-adds new row on typing)
                    EditorCard {
                        addresses.forEachIndexed { idx, entry ->
                            var addrMenu by remember { mutableStateOf(false) }
                            if (idx > 0) CardDivider()
                            val showRemove = entry.value.isNotEmpty() || idx < addresses.lastIndex
                            LabelledFlatRow(
                                leadingIcon = { if (idx == 0) Icon(Icons.Default.Home, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
                                label = entry.label,
                                onLabelClick = { addrMenu = true },
                                value = entry.value,
                                onValueChange = { next ->
                                    val updated = addresses.toMutableList().apply { this[idx] = entry.copy(value = next) }
                                    addresses = ensureTrailingLabeled(updated, listOf("Home", "Work", "Other"))
                                },
                                placeholder = "Address",
                                showRemove = showRemove,
                                onRemove = {
                                    val next = if (addresses.size > 1) addresses.toMutableList().apply { removeAt(idx) }
                                    else listOf(entry.copy(value = ""))
                                    addresses = ensureTrailingLabeled(next, listOf("Home", "Work", "Other"))
                                },
                                menuExpanded = addrMenu,
                                onMenuDismiss = { addrMenu = false },
                                menuContent = {
                                    listOf("Home", "Work", "Other").forEach { lbl ->
                                        DropdownMenuItem(text = { Text(lbl) }, onClick = {
                                            addresses = ensureTrailingLabeled(addresses.toMutableList().apply { this[idx] = entry.copy(label = lbl) }, listOf("Home", "Work", "Other"))
                                            addrMenu = false
                                        })
                                    }
                                    DropdownMenuItem(text = { Text("Custom") }, onClick = { addrMenu = false; customTarget = "ADDR" to idx })
                                },
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Nickname Card
                    EditorCard {
                        EditorFieldRow(
                            value = nickname,
                            onValueChange = { nickname = it },
                            placeholder = "Nickname",
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // Website Card (auto-adds new row on typing)
                    EditorCard {
                        websites.forEachIndexed { idx, url ->
                            if (idx > 0) CardDivider()
                            val showRemove = url.isNotEmpty() || idx < websites.lastIndex
                            EditorFieldRow(
                                value = url,
                                onValueChange = { next ->
                                    val updated = websites.toMutableList().apply { this[idx] = next }
                                    websites = ensureTrailingText(updated)
                                },
                                placeholder = "Website",
                                keyboardType = KeyboardType.Uri,
                                leadingIcon = if (idx == 0) { { GlobeGlyph(Modifier.size(20.dp), color = cs.onSurfaceVariant) } } else null,
                                trailingIcon = if (showRemove) {
                                    {
                                        IconButton(
                                            onClick = {
                                                val next = if (websites.size > 1) websites.toMutableList().apply { removeAt(idx) } else listOf("")
                                                websites = ensureTrailingText(next)
                                            },
                                            modifier = Modifier.size(32.dp),
                                        ) { Icon(Icons.Default.Close, contentDescription = "Remove", tint = cs.onSurfaceVariant, modifier = Modifier.size(17.dp)) }
                                    }
                                } else null,
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Internet call (SIP) Card (auto-adds new row on typing)
                    EditorCard {
                        internetCalls.forEachIndexed { idx, sip ->
                            if (idx > 0) CardDivider()
                            val showRemove = sip.isNotEmpty() || idx < internetCalls.lastIndex
                            EditorFieldRow(
                                value = sip,
                                onValueChange = { next ->
                                    val updated = internetCalls.toMutableList().apply { this[idx] = next }
                                    internetCalls = ensureTrailingText(updated)
                                },
                                placeholder = "Internet call",
                                leadingIcon = if (idx == 0) { { Icon(Icons.Default.Call, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp)) } } else null,
                                trailingIcon = if (showRemove) {
                                    {
                                        IconButton(
                                            onClick = {
                                                val next = if (internetCalls.size > 1) internetCalls.toMutableList().apply { removeAt(idx) } else listOf("")
                                                internetCalls = ensureTrailingText(next)
                                            },
                                            modifier = Modifier.size(32.dp),
                                        ) { Icon(Icons.Default.Close, contentDescription = "Remove", tint = cs.onSurfaceVariant, modifier = Modifier.size(17.dp)) }
                                    }
                                } else null,
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Date / Birthday Card (auto-adds new row on picking/typing + Video 2 Date Picker)
                    EditorCard {
                        dates.forEachIndexed { idx, entry ->
                            var dateMenu by remember { mutableStateOf(false) }
                            if (idx > 0) CardDivider()
                            val showRemove = entry.value.isNotEmpty() || idx < dates.lastIndex
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(start = 14.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.width(28.dp), contentAlignment = Alignment.CenterStart) {
                                    if (idx == 0) Icon(Icons.Default.DateRange, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                }
                                Box {
                                    Row(
                                        Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { dateMenu = true }
                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(entry.label, fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 1)
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                    }
                                    DropdownMenu(expanded = dateMenu, onDismissRequest = { dateMenu = false }) {
                                        listOf("Birthday", "Anniversary", "Important date").forEach { dl ->
                                            DropdownMenuItem(text = { Text(dl) }, onClick = {
                                                dates = ensureTrailingLabeled(dates.toMutableList().apply { this[idx] = entry.copy(label = dl) }, listOf("Birthday", "Anniversary", "Important date"))
                                                dateMenu = false
                                            })
                                        }
                                        DropdownMenuItem(text = { Text("Custom") }, onClick = { dateMenu = false; customTarget = "DATE" to idx })
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { datePickerTargetIndex = idx }
                                        .padding(vertical = 10.dp),
                                ) {
                                    Text(
                                        entry.value.ifBlank { "Date" },
                                        fontSize = 15.sp,
                                        color = if (entry.value.isBlank()) cs.onSurfaceVariant.copy(alpha = 0.72f) else cs.onSurface,
                                    )
                                }
                                if (showRemove) {
                                    IconButton(
                                        onClick = {
                                            val next = if (dates.size > 1) dates.toMutableList().apply { removeAt(idx) } else listOf(entry.copy(value = ""))
                                            dates = ensureTrailingLabeled(next, listOf("Birthday", "Anniversary", "Important date"))
                                        },
                                        modifier = Modifier.size(32.dp),
                                    ) { Icon(Icons.Default.Close, contentDescription = "Remove", tint = cs.onSurfaceVariant, modifier = Modifier.size(17.dp)) }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Relationship Card (auto-adds new row on typing)
                    EditorCard {
                        relationships.forEachIndexed { idx, entry ->
                            var relMenu by remember { mutableStateOf(false) }
                            if (idx > 0) CardDivider()
                            val showRemove = entry.value.isNotEmpty() || idx < relationships.lastIndex
                            LabelledFlatRow(
                                leadingIcon = { if (idx == 0) GroupGlyph(Modifier.size(20.dp), color = cs.onSurfaceVariant) },
                                label = entry.label,
                                onLabelClick = { relMenu = true },
                                value = entry.value,
                                onValueChange = { next ->
                                    val updated = relationships.toMutableList().apply { this[idx] = entry.copy(value = next) }
                                    relationships = ensureTrailingLabeled(updated, listOf("Assistant", "Brother", "Child"))
                                },
                                placeholder = "Relationship",
                                showRemove = showRemove,
                                onRemove = {
                                    val next = if (relationships.size > 1) relationships.toMutableList().apply { removeAt(idx) } else listOf(entry.copy(value = ""))
                                    relationships = ensureTrailingLabeled(next, listOf("Assistant", "Brother", "Child"))
                                },
                                menuExpanded = relMenu,
                                onMenuDismiss = { relMenu = false },
                                menuContent = {
                                    listOf("Assistant", "Brother", "Child", "Domestic Partner", "Father", "Friend", "Manager", "Mother", "Parent", "Partner", "Referred by", "Relative", "Sister", "Spouse").forEach { rl ->
                                        DropdownMenuItem(text = { Text(rl) }, onClick = {
                                            relationships = ensureTrailingLabeled(relationships.toMutableList().apply { this[idx] = entry.copy(label = rl) }, listOf("Assistant", "Brother", "Child"))
                                            relMenu = false
                                        })
                                    }
                                    DropdownMenuItem(text = { Text("Custom") }, onClick = { relMenu = false; customTarget = "REL" to idx })
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(36.dp))
            }
        }
    }

    datePickerTargetIndex?.let { idx ->
        ContactDatePickerDialog(
            initial = dates.getOrNull(idx)?.value.orEmpty(),
            onDismiss = { datePickerTargetIndex = null },
            onConfirm = { picked ->
                val cur = dates.getOrNull(idx) ?: ContactLabeledValue("", "Birthday")
                dates = ensureTrailingLabeled(
                    dates.toMutableList().apply { this[idx] = cur.copy(value = picked) },
                    listOf("Birthday", "Anniversary", "Important date"),
                )
                datePickerTargetIndex = null
            },
        )
    }

    if (showGroupPicker) {
        GroupPickerOverlay(
            groups = localGroups,
            selectedGroupId = selectedGroupId,
            selectedAccount = selectedAccount,
            onSelect = { gid ->
                selectedGroupId = gid
                showGroupPicker = false
            },
            onCreateGroup = { titleStr ->
                scope.launch {
                    val repo = GroupsRepository(context)
                    val ok = withContext(Dispatchers.IO) { repo.create(titleStr, selectedAccount) }
                    if (ok) {
                        localGroups = withContext(Dispatchers.IO) { repo.load() }
                        localGroups.firstOrNull { it.title.equals(titleStr.trim(), ignoreCase = true) }?.let {
                            selectedGroupId = it.id
                        }
                    }
                }
            },
            onDismiss = { showGroupPicker = false },
        )
    }

    customPhoneIndex?.let { idx ->
        CustomLabelDialog(
            onDismiss = { customPhoneIndex = null },
            onConfirm = { lbl ->
                phones = ensureTrailingPhone(phones.toMutableList().apply { this[idx] = this[idx].copy(type = Phone.TYPE_CUSTOM, label = lbl) })
                customPhoneIndex = null
            },
        )
    }

    customEmailIndex?.let { idx ->
        CustomLabelDialog(
            onDismiss = { customEmailIndex = null },
            onConfirm = { lbl ->
                emails = ensureTrailingEmail(emails.toMutableList().apply { this[idx] = this[idx].copy(type = Email.TYPE_CUSTOM, label = lbl) })
                customEmailIndex = null
            },
        )
    }

    customTarget?.let { (kind, idx) ->
        CustomLabelDialog(
            onDismiss = { customTarget = null },
            onConfirm = { lbl ->
                when (kind) {
                    "IM" -> imLabel = lbl
                    "ADDR" -> addresses = ensureTrailingLabeled(addresses.toMutableList().apply { this[idx] = this[idx].copy(label = lbl) }, listOf("Home", "Work", "Other"))
                    "DATE" -> dates = ensureTrailingLabeled(dates.toMutableList().apply { this[idx] = this[idx].copy(label = lbl) }, listOf("Birthday", "Anniversary", "Important date"))
                    "REL" -> relationships = ensureTrailingLabeled(relationships.toMutableList().apply { this[idx] = this[idx].copy(label = lbl) }, listOf("Assistant", "Brother", "Child"))
                }
                customTarget = null
            },
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Save changes?") },
            text = { Text("You have unsaved changes.") },
            confirmButton = {
                TextButton(onClick = { showDiscardDialog = false; onSave(buildCurrentDraft()) }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false; onCancel() }) { Text("Discard") }
            },
        )
    }
}

@Composable
private fun ContactDatePickerDialog(
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val months = remember { listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec") }
    val cal = remember { Calendar.getInstance() }
    val parsedParts = remember(initial) { Regex("(\\d{4})-(\\d{2})-(\\d{2})").find(initial)?.groupValues }

    var day by remember { mutableIntStateOf(parsedParts?.getOrNull(3)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)) }
    var monthIdx by remember { mutableIntStateOf(((parsedParts?.getOrNull(2)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1).coerceIn(0, 11)) }
    var includeYear by remember { mutableStateOf(parsedParts != null || !initial.contains("--")) }
    var year by remember { mutableIntStateOf(parsedParts?.getOrNull(1)?.toIntOrNull() ?: cal.get(Calendar.YEAR)) }

    val maxDays = when (monthIdx + 1) {
        2 -> if (includeYear && year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 29
        4, 6, 9, 11 -> 30
        else -> 31
    }
    if (day > maxDays) day = maxDays

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            val preview = if (includeYear) "$day ${months[monthIdx]} $year" else "$day ${months[monthIdx]}"
            Text(preview, fontWeight = FontWeight.Medium)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StepperColumn("Day", day.toString().padStart(2, '0'), onInc = { day = if (day >= maxDays) 1 else day + 1 }, onDec = { day = if (day <= 1) maxDays else day - 1 })
                    StepperColumn("Month", months[monthIdx], onInc = { monthIdx = (monthIdx + 1) % 12 }, onDec = { monthIdx = (monthIdx + 11) % 12 })
                    StepperColumn("Year", if (includeYear) year.toString() else "----", enabled = includeYear, onInc = { year++ }, onDec = { if (year > 1900) year-- })
                }
                Row(
                    Modifier.fillMaxWidth().clickable { includeYear = !includeYear },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = includeYear, onCheckedChange = { includeYear = it })
                    Text("Include year", fontSize = 14.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val mm = (monthIdx + 1).toString().padStart(2, '0')
                val dd = day.toString().padStart(2, '0')
                val out = if (includeYear) "$year-$mm-$dd" else "--$mm-$dd"
                onConfirm(out)
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun StepperColumn(
    label: String,
    value: String,
    enabled: Boolean = true,
    onInc: () -> Unit,
    onDec: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 11.sp, color = cs.onSurfaceVariant)
        IconButton(onClick = onDec, enabled = enabled) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous $label") }
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = if (enabled) cs.primary else cs.onSurfaceVariant)
        IconButton(onClick = onInc, enabled = enabled) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next $label") }
    }
}

@Composable
private fun GroupPickerOverlay(
    groups: List<ContactGroup>,
    selectedGroupId: Long?,
    selectedAccount: ContactAccount,
    onSelect: (Long?) -> Unit,
    onCreateGroup: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var showCreate by remember { mutableStateOf(false) }

    GlassBackground(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
                Text(
                    if (selectedGroupId == null) "None selected" else (groups.firstOrNull { it.id == selectedGroupId }?.title ?: "Group"),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Check, contentDescription = "Done", tint = cs.primary) }
            }

            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
                if (groups.isEmpty()) {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        GroupGlyph(Modifier.size(44.dp), color = cs.onSurfaceVariant.copy(alpha = 0.7f))
                        Spacer(Modifier.height(10.dp))
                        Text("No groups", color = cs.onSurfaceVariant, fontSize = 14.sp)
                        Text("In ${selectedAccount.displayLabel}", color = cs.onSurfaceVariant.copy(alpha = 0.7f), fontSize = 12.sp)
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize().glassSurface(RoundedCornerShape(22.dp), elevation = 0.dp)) {
                        item(key = "none_group") {
                            Row(
                                Modifier.fillMaxWidth().clickable { onSelect(null) }.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = selectedGroupId == null, onClick = null)
                                Spacer(Modifier.width(10.dp))
                                Text("None", fontSize = 15.sp)
                            }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                        }
                        items(groups, key = { it.id }) { grp ->
                            Row(
                                Modifier.fillMaxWidth().clickable { onSelect(grp.id) }.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = selectedGroupId == grp.id, onClick = null)
                                Spacer(Modifier.width(10.dp))
                                Text(grp.title, fontSize = 15.sp, modifier = Modifier.weight(1f))
                                Text("${grp.count}", fontSize = 12.sp, color = cs.onSurfaceVariant)
                            }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = { showCreate = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }
        }
    }

    if (showCreate) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create new group") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it.take(40) }, label = { Text("Group name") }, singleLine = true) },
            confirmButton = {
                TextButton(enabled = newName.isNotBlank(), onClick = {
                    val t = newName.trim()
                    showCreate = false
                    onCreateGroup(t)
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun CustomLabelDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var customText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add custom label") },
        text = { OutlinedTextField(value = customText, onValueChange = { customText = it.take(24) }, label = { Text("Label") }, singleLine = true) },
        confirmButton = {
            TextButton(enabled = customText.isNotBlank(), onClick = { onConfirm(customText.trim()) }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun EditorCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(RoundedCornerShape(22.dp), elevation = 0.dp),
        content = content,
    )
}

@Composable
private fun CardDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 52.dp, end = 14.dp),
        thickness = 0.6.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    )
}

@Composable
private fun EditorFieldRow(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(36.dp), contentAlignment = Alignment.CenterStart) {
            if (leadingIcon != null) leadingIcon()
        }
        FlatInput(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            singleLine = singleLine,
            keyboardType = keyboardType,
            modifier = fieldModifier.weight(1f),
        )
        if (trailingIcon != null) trailingIcon()
    }
}

@Composable
private fun LabelledFlatRow(
    leadingIcon: @Composable () -> Unit,
    label: String,
    onLabelClick: () -> Unit,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    showRemove: Boolean = false,
    onRemove: () -> Unit = {},
    menuExpanded: Boolean,
    onMenuDismiss: () -> Unit,
    menuContent: @Composable ColumnScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .padding(start = 14.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.CenterStart) { leadingIcon() }
        Box {
            Row(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onLabelClick)
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 1)
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = onMenuDismiss, content = menuContent)
        }
        Spacer(Modifier.width(8.dp))
        FlatInput(value = value, onValueChange = onValueChange, placeholder = placeholder, modifier = Modifier.weight(1f))
        if (showRemove) {
            IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Remove", tint = cs.onSurfaceVariant, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun FlatInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val cs = MaterialTheme.colorScheme
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        textStyle = TextStyle(color = cs.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Normal),
        cursorBrush = SolidColor(cs.primary),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            capitalization = if (keyboardType == KeyboardType.Text) KeyboardCapitalization.Words else KeyboardCapitalization.None,
        ),
        modifier = modifier.padding(vertical = 8.dp),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(placeholder, fontSize = 15.sp, color = cs.onSurfaceVariant.copy(alpha = 0.72f))
                }
                inner()
            }
        },
    )
}

@Composable
private fun WorkGlyph(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = size.minDimension * 0.10f
        drawRoundRect(color, Offset(w * 0.14f, h * 0.30f), Size(w * 0.72f, h * 0.54f), CornerRadius(w * 0.10f), style = Stroke(sw))
        drawRoundRect(color, Offset(w * 0.34f, h * 0.16f), Size(w * 0.32f, h * 0.14f), CornerRadius(w * 0.05f), style = Stroke(sw))
    }
}

@Composable
private fun GroupGlyph(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = size.minDimension * 0.10f
        drawCircle(color, radius = w * 0.14f, center = Offset(w * 0.38f, h * 0.34f), style = Stroke(sw))
        drawCircle(color, radius = w * 0.11f, center = Offset(w * 0.68f, h * 0.38f), style = Stroke(sw))
        drawArc(color, 180f, 180f, false, Offset(w * 0.14f, h * 0.54f), Size(w * 0.48f, h * 0.34f), style = Stroke(sw, cap = StrokeCap.Round))
        drawArc(color, 210f, 150f, false, Offset(w * 0.52f, h * 0.58f), Size(w * 0.34f, h * 0.28f), style = Stroke(sw, cap = StrokeCap.Round))
    }
}

@Composable
private fun NotesGlyph(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = size.minDimension * 0.10f
        drawLine(color, Offset(w * 0.16f, h * 0.26f), Offset(w * 0.84f, h * 0.26f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.16f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.16f, h * 0.74f), Offset(w * 0.58f, h * 0.74f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun GlobeGlyph(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = size.minDimension * 0.09f
        drawCircle(color, radius = w * 0.38f, style = Stroke(sw))
        drawOval(color, Offset(w * 0.30f, h * 0.12f), Size(w * 0.40f, h * 0.76f), style = Stroke(sw))
        drawLine(color, Offset(w * 0.14f, h * 0.50f), Offset(w * 0.86f, h * 0.50f), strokeWidth = sw)
    }
}

@Composable
private fun CameraGlyph(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = size.minDimension * 0.09f
        drawRoundRect(color, Offset(w * 0.12f, h * 0.28f), Size(w * 0.76f, h * 0.54f), CornerRadius(w * 0.12f), style = Stroke(sw))
        drawCircle(color, radius = w * 0.15f, center = Offset(w * 0.50f, h * 0.55f), style = Stroke(sw))
        drawLine(color, Offset(w * 0.36f, h * 0.28f), Offset(w * 0.42f, h * 0.18f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.42f, h * 0.18f), Offset(w * 0.58f, h * 0.18f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.58f, h * 0.18f), Offset(w * 0.64f, h * 0.28f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}