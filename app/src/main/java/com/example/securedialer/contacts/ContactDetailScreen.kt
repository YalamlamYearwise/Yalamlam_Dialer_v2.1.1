package com.example.securedialer.contacts

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.securedialer.R
import com.example.securedialer.calllog.CallKind
import com.example.securedialer.calllog.CallLogEntry
import com.example.securedialer.calllog.CallSourceBadge
import com.example.securedialer.calllog.CallTypeBadge
import com.example.securedialer.calllog.formatCallDateTime
import com.example.securedialer.calllog.formatDuration
import com.example.securedialer.calllog.label
import com.example.securedialer.ip.ClipboardHelper
import com.example.securedialer.ui.common.Avatar
import com.example.securedialer.ui.common.CopyGlyph
import com.example.securedialer.ui.common.MessageGlyph
import com.example.securedialer.ui.common.QrGlyph
import com.example.securedialer.ui.common.tryStartActivity
import com.example.securedialer.ui.theme.GlassBackground
import com.example.securedialer.ui.theme.glass
import com.example.securedialer.ui.theme.glassSurface
import com.example.securedialer.util.BdNumberUtils
import com.example.securedialer.util.OperatorBadge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactDetailScreen(
    contact: Contact?,
    fallbackTitle: String,
    fallbackNumber: String,
    isBlocked: Boolean,
    isVoicemailBlocked: Boolean,
    isHiddenInVault: Boolean,
    callHistory: List<CallLogEntry>,
    callerNote: String,
    onBack: () -> Unit,
    onCall: (String) -> Unit,
    onEdit: () -> Unit,
    onNewContact: (String) -> Unit,
    onToggleStar: () -> Unit,
    onToggleBlock: (String, String?) -> Unit,
    onToggleVoicemailBlock: (String) -> Unit,
    onToggleHideInVault: (String) -> Unit,
    onSaveNote: (String) -> Unit,
    onEraseHistory: () -> Unit,
    onDelete: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val g = MaterialTheme.glass
    val cs = MaterialTheme.colorScheme

    val title = contact?.name ?: BdNumberUtils.formatDisplay(fallbackTitle).ifBlank {
        BdNumberUtils.formatDisplay(fallbackNumber).ifBlank { "Unknown" }
    }
    val phones = remember(contact, fallbackNumber) {
        if (contact != null) contact.phones
        else if (fallbackNumber.isNotBlank()) listOf(ContactPhone(fallbackNumber, ContactNumber.dialable(fallbackNumber), "Number"))
        else emptyList()
    }
    val primaryDialable = contact?.primary?.dialable ?: ContactNumber.dialable(fallbackNumber)

    var showDelete by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }

    GlassBackground(
        modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Spacer(Modifier.weight(1f))
                if (primaryDialable != null) {
                    IconButton(onClick = { showQr = true }) { QrGlyph(Modifier.size(22.dp), color = cs.onSurface) }
                }
                if (contact != null) {
                    IconButton(onClick = onToggleStar) {
                        Icon(
                            Icons.Default.Star,
                            contentDescription = if (contact.starred) "Remove from favourites" else "Add to favourites",
                            tint = if (contact.starred) g.star else cs.onSurfaceVariant.copy(alpha = 0.6f),
                        )
                    }
                }
            }

            Avatar(title, contact?.photoUri, 96.dp)
            Spacer(Modifier.height(12.dp))
            Text(title, fontSize = 25.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)

            if (!contact?.organization.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(contact!!.organization, fontSize = 15.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            if (!contact?.title.isNullOrBlank()) {
                Spacer(Modifier.height(1.dp))
                Text(contact!!.title, fontSize = 14.sp, color = cs.onSurfaceVariant.copy(alpha = 0.85f), textAlign = TextAlign.Center)
            }

            // Phone number(s) + inline OperatorBadge right beside the number
            if (phones.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                phones.forEach { phone ->
                    val formatted = BdNumberUtils.formatDisplay(phone.raw)
                    val labelSuffix = if (phones.size > 1) " \u00B7 ${phone.label}" else ""
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = phone.dialable != null) { phone.dialable?.let(onCall) }
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        Text("$formatted$labelSuffix", fontSize = 15.sp, color = cs.onSurface)
                        OperatorBadge(number = phone.dialable ?: phone.raw, fontSize = 10.sp)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(Modifier.fillMaxWidth()) {
                DetailActionButton("Call", enabled = primaryDialable != null, modifier = Modifier.weight(1f), onClick = { primaryDialable?.let(onCall) }) {
                    Icon(Icons.Default.Call, contentDescription = "Call", tint = g.call.copy(alpha = if (primaryDialable != null) 1f else 0.38f), modifier = Modifier.size(20.dp))
                }
                DetailActionButton("Message", enabled = primaryDialable != null, modifier = Modifier.weight(1f), onClick = {
                    primaryDialable?.let { num ->
                        if (!context.tryStartActivity(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", num, null)))) onMessage("No SMS app found")
                    }
                }) {
                    MessageGlyph(Modifier.size(19.dp), color = cs.primary.copy(alpha = if (primaryDialable != null) 1f else 0.38f))
                }
                if (contact != null) {
                    DetailActionButton("Edit", modifier = Modifier.weight(1f), onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = cs.onSurface, modifier = Modifier.size(20.dp))
                    }
                } else {
                    DetailActionButton("New", enabled = primaryDialable != null, modifier = Modifier.weight(1f), onClick = { onNewContact(primaryDialable ?: fallbackNumber) }) {
                        Icon(Icons.Default.Add, contentDescription = "New contact", tint = cs.onSurface, modifier = Modifier.size(20.dp))
                    }
                }
                DetailActionButton("Copy", enabled = primaryDialable != null, modifier = Modifier.weight(1f), onClick = {
                    primaryDialable?.let {
                        ClipboardHelper.copySensitive(context, "Phone number", it)
                        onMessage("Copied $it")
                    }
                }) {
                    CopyGlyph(Modifier.size(19.dp), color = cs.onSurface.copy(alpha = if (primaryDialable != null) 1f else 0.38f))
                }
                DetailActionButton("More", modifier = Modifier.weight(1f), onClick = { showMoreSheet = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More", tint = cs.onSurface, modifier = Modifier.size(20.dp))
                }
            }

            if (primaryDialable != null) {
                Spacer(Modifier.height(18.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .glassSurface(RoundedCornerShape(20.dp), elevation = 0.dp)
                        .clickable { showNoteDialog = true }
                        .padding(16.dp),
                ) {
                    Text("CALL NOTE", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = cs.primary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        callerNote.ifBlank { "Tap to add private call note" },
                        fontSize = 14.sp,
                        color = if (callerNote.isBlank()) cs.onSurfaceVariant else cs.onSurface,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("CALL LOG", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = cs.primary, modifier = Modifier.weight(1f))
                if (callHistory.isNotEmpty()) {
                    TextButton(onClick = onEraseHistory) { Text("Clear", color = g.call, fontSize = 13.sp) }
                }
            }
            Column(Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(24.dp), elevation = 0.dp)) {
                if (callHistory.isEmpty()) {
                    Text("No recent calls with this number.", fontSize = 13.sp, color = cs.onSurfaceVariant, modifier = Modifier.padding(18.dp))
                } else {
                    callHistory.forEachIndexed { idx, entry ->
                        val missed = entry.kind == CallKind.MISSED
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CallTypeBadge(entry.kind, size = 30.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(formatCallDateTime(context, entry.timestamp), fontSize = 14.sp, color = if (missed) g.missed else cs.onSurface)
                                Text("${entry.kind.label} \u00B7 ${BdNumberUtils.formatDisplay(entry.number)}", fontSize = 12.sp, color = cs.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(formatDuration(entry.durationSec), fontSize = 12.sp, color = cs.onSurfaceVariant)
                                Spacer(Modifier.height(2.dp))
                                CallSourceBadge(entry.source)
                            }
                        }
                        if (idx < callHistory.lastIndex) {
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = cs.outlineVariant.copy(alpha = 0.45f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    if (showNoteDialog) {
        var noteText by remember(callerNote) { mutableStateOf(callerNote) }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Call note") },
            text = { OutlinedTextField(value = noteText, onValueChange = { noteText = it }, label = { Text("Private note (stored offline)") }, minLines = 3) },
            confirmButton = { TextButton(onClick = { showNoteDialog = false; onSaveNote(noteText) }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") } },
        )
    }

    if (showMoreSheet) {
        val moreSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            sheetState = moreSheetState,
        ) {
            Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                ListItem(
                    headlineContent = { Text("Share contact") },
                    modifier = Modifier.clickable {
                        showMoreSheet = false
                        val payload = if (contact != null) QrCode.vCard(contact) else "$title\n$fallbackNumber"
                        val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, payload) }
                        context.tryStartActivity(Intent.createChooser(i, "Share contact"))
                    },
                )
                if (primaryDialable != null) {
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                    ListItem(
                        headlineContent = { Text(if (isBlocked) "Unblock contact" else "Block contact") },
                        modifier = Modifier.clickable { showMoreSheet = false; onToggleBlock(primaryDialable, contact?.name) },
                    )

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                    ListItem(
                        headlineContent = { Text(if (isHiddenInVault) "Remove from Private vault" else "Hide in Private vault") },
                        modifier = Modifier.clickable { showMoreSheet = false; onToggleHideInVault(primaryDialable) },
                    )
                }
                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                ListItem(
                    headlineContent = { Text("Erase history") },
                    modifier = Modifier.clickable { showMoreSheet = false; onEraseHistory() },
                )
                if (primaryDialable != null) {
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                    ListItem(
                        headlineContent = { Text("All calls to voicemail") },
                        trailingContent = {
                            Checkbox(checked = isVoicemailBlocked, onCheckedChange = { showMoreSheet = false; onToggleVoicemailBlock(primaryDialable) })
                        },
                        modifier = Modifier.clickable { showMoreSheet = false; onToggleVoicemailBlock(primaryDialable) },
                    )
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                    ListItem(
                        headlineContent = { Text("Create shortcut") },
                        modifier = Modifier.clickable {
                            showMoreSheet = false
                            if (ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
                                val shortcut = ShortcutInfoCompat.Builder(context, "dial_${primaryDialable}")
                                    .setShortLabel(title)
                                    .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                                    .setIntent(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", primaryDialable, null)).setPackage(context.packageName))
                                    .build()
                                ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
                                onMessage("Shortcut requested")
                            } else onMessage("Launcher does not support pinned shortcuts")
                        },
                    )
                }
                if (contact != null) {
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                    ListItem(
                        headlineContent = { Text("Delete contact", color = g.missed) },
                        modifier = Modifier.clickable { showMoreSheet = false; showDelete = true },
                    )
                }
            }
        }
    }

    if (showDelete && contact != null) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete contact?") },
            text = { Text("${contact.name} will be permanently removed from this phone.") },
            confirmButton = { TextButton(onClick = { showDelete = false; onDelete() }) { Text("Delete", color = g.missed) } },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel") } },
        )
    }

    if (showQr) {
        val text = if (contact != null) QrCode.vCard(contact) else QrCode.vCard4(fn = title, phones = listOfNotNull(primaryDialable?.let { "cell" to it }))
        QrDialog(title = title, qrPayload = text, onDismiss = { showQr = false })
    }
}

@Composable
private fun DetailActionButton(
    label: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(46.dp)
                .glassSurface(CircleShape, elevation = 0.dp)
                .clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Spacer(Modifier.height(5.dp))
        Text(label, fontSize = 11.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QrDialog(title: String, qrPayload: String, onDismiss: () -> Unit) {
    val result by produceState<Pair<Boolean, ImageBitmap?>>(false to null, qrPayload) {
        value = true to withContext(Dispatchers.Default) { QrCode.render(qrPayload)?.asImageBitmap() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share $title") },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val bitmap = result.second
                when {
                    !result.first -> CircularProgressIndicator()
                    bitmap != null -> {
                        Image(bitmap = bitmap, contentDescription = "QR code for $title", modifier = Modifier.size(240.dp).clip(RoundedCornerShape(12.dp)))
                        Spacer(Modifier.height(12.dp))
                        Text("Scan with another phone's camera to save this contact.", textAlign = TextAlign.Center, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> Text("Too much data to fit in a QR code.")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
