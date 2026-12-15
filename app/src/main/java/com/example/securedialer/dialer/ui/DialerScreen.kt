package com.example.securedialer.dialer.ui

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securedialer.R
import com.example.securedialer.contacts.Contact
import com.example.securedialer.contacts.ContactNumber
import com.example.securedialer.contacts.rememberContactPicker
import com.example.securedialer.dialer.DialerViewModel
import com.example.securedialer.security.PhoneNumberSanitizer
import com.example.securedialer.ui.common.Avatar
import com.example.securedialer.ui.common.tryStartActivity
import com.example.securedialer.ui.theme.glass
import com.example.securedialer.ui.theme.glassSurface
import com.example.securedialer.util.BdNumberUtils
import com.example.securedialer.util.OperatorBadge

private const val MAX_FONT_SP = 32
private const val MIN_FONT_SP = 16

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialerScreen(
    viewModel: DialerViewModel,
    onClose: () -> Unit,
    onRequestCallSheet: (title: String, number: String) -> Unit,
    onCreateContact: (String) -> Unit,
    onAddToExistingContact: (String) -> Unit,
    onOpenContact: (Contact) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pickContact = rememberContactPicker(viewModel::onContactPicked)
    val glass = MaterialTheme.glass
    val cs = MaterialTheme.colorScheme

    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                viewModel.clearSelection()
                onClose()
            }) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Close dialpad")
            }
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(R.string.app_name),
                color = cs.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(end = 12.dp),
            )
        }

        val dialable = remember(state.number) { ContactNumber.dialable(state.number) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            QuickAction("Create new", dialable != null) { dialable?.let(onCreateContact) }
            QuickAction("Save existing", dialable != null) { dialable?.let(onAddToExistingContact) }
            QuickAction("Send SMS", dialable != null) {
                context.tryStartActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(dialable.orEmpty())}")))
            }
        }

        if (state.matches.isEmpty()) {
            Spacer(Modifier.weight(1f))
        } else {
            LazyColumn(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .glassSurface(RoundedCornerShape(20.dp), elevation = 0.dp),
            ) {
                items(state.matches, key = { "${it.contact.id}_${it.matchedNumber}" }) { match ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.onContactPicked(match.matchedNumber) }
                            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(match.contact.name, match.contact.photoUri, 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(match.contact.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            Text(
                                "${BdNumberUtils.formatDisplay(match.matchedNumber)} \u00B7 ${match.label}",
                                maxLines = 1,
                                fontSize = 12.sp,
                                color = cs.primary,
                            )
                        }
                        IconButton(onClick = { onOpenContact(match.contact) }) {
                            Icon(Icons.Default.Info, contentDescription = "Contact details", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        val formattedTyping = remember(state.number) { BdNumberUtils.formatTyping(state.number) }
        NumberDisplay(
            displayNumber = formattedTyping,
            hasNumber = state.number.isNotEmpty(),
            isSelected = state.numberSelected,
            onPickContact = {
                viewModel.clearSelection()
                pickContact()
            },
            onBackspace = viewModel::onBackspace,
            onClear = viewModel::onClear,
            onSelectAll = viewModel::onSelectAll,
            onClearSelection = viewModel::clearSelection,
            onCopy = viewModel::onCopy,
            onCut = viewModel::onCut,
            onPaste = viewModel::onPaste,
            modifier = Modifier
                .fillMaxWidth()
                .height(70.dp),
        )

        val opLabel = remember(state.number) { BdNumberUtils.identifyOperator(state.number) }
        if (opLabel != null) {
            Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                OperatorBadge(number = state.number)
            }
            Spacer(Modifier.height(8.dp))
        } else {
            Spacer(Modifier.height(14.dp))
        }

        Dialpad(
            onKey = viewModel::onDigit,
            onLongPressKey = viewModel::onLongPressKey,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(14.dp))

        val matchedName = state.matches.firstOrNull { it.matchedNumber == dialable }?.contact?.name
        Button(
            onClick = {
                viewModel.clearSelection()
                val target = dialable ?: state.number
                onRequestCallSheet(matchedName ?: BdNumberUtils.formatDisplay(target), target)
            },
            enabled = state.number.isNotEmpty(),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = glass.call,
                contentColor = glass.onCall,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Icon(Icons.Default.Call, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Text("SIM / IP Call", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }

    if (state.showVoicemailSheet) {
        ModalBottomSheet(onDismissRequest = viewModel::dismissVoicemailSheet) {
            Text(
                "Call Voicemail",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            state.sims.forEach { sim ->
                ListItem(
                    headlineContent = { Text(sim.label) },
                    leadingContent = { Icon(Icons.Default.Call, contentDescription = null) },
                    modifier = Modifier.clickable { viewModel.callVoicemail(sim) },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    state.assignSpeedDialDigit?.let { digit ->
        var speedNumber by remember(digit) { mutableStateOf(state.number) }
        AlertDialog(
            onDismissRequest = viewModel::dismissSpeedDialPrompt,
            title = { Text("Assign Speed Dial $digit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("No speed dial is assigned to key $digit. Enter a number to assign:")
                    OutlinedTextField(
                        value = speedNumber,
                        onValueChange = { speedNumber = PhoneNumberSanitizer.filterTyping(it) },
                        label = { Text("Phone number") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = PhoneNumberSanitizer.isValid(speedNumber),
                    onClick = { viewModel.assignSpeedDial(digit, speedNumber) },
                ) { Text("Assign") }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissSpeedDialPrompt) { Text("Cancel") } },
        )
    }
}

@Composable
private fun QuickAction(label: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) { Text(label, fontSize = 13.sp) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NumberDisplay(
    displayNumber: String,
    hasNumber: Boolean,
    isSelected: Boolean,
    onPickContact: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onPaste: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val cs = MaterialTheme.colorScheme
    var showContextMenu by remember { mutableStateOf(false) }

    Box(modifier) {
        Row(
            Modifier.fillMaxSize().glassSurface(RoundedCornerShape(28.dp), elevation = 0.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {
                showContextMenu = false
                onPickContact()
            }) {
                Icon(Icons.Default.Person, contentDescription = "Pick contact")
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = "Edit number",
                        onClick = {
                            showContextMenu = false
                            onClearSelection()
                        },
                        onLongClickLabel = "Copy, paste, or select all",
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            showContextMenu = true
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (!hasNumber) {
                    Text(
                        "Enter number",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Light,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                } else {
                    SingleLineNumber(displayNumber, isSelected = isSelected)
                }
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .combinedClickable(
                        enabled = hasNumber,
                        onClickLabel = "Delete last digit",
                        onClick = {
                            showContextMenu = false
                            onBackspace()
                        },
                        onLongClickLabel = "Clear number",
                        onLongClick = {
                            showContextMenu = false
                            onClear()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (hasNumber) Text("\u232B", fontSize = 22.sp, color = cs.onSurface)
            }
        }

        if (showContextMenu) {
            val offsetY = with(density) { (-54).dp.roundToPx() }
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, offsetY),
                onDismissRequest = {
                    showContextMenu = false
                    onClearSelection()
                },
                properties = PopupProperties(focusable = true),
            ) {
                ClipboardActionBar(
                    hasNumber = hasNumber,
                    isSelected = isSelected,
                    onCut = {
                        showContextMenu = false
                        onCut()
                    },
                    onCopy = {
                        showContextMenu = false
                        onCopy()
                    },
                    onPaste = {
                        showContextMenu = false
                        onPaste(readClipboardText(context))
                    },
                    onSelectAll = onSelectAll,
                )
            }
        }
    }
}

@Composable
private fun ClipboardActionBar(
    hasNumber: Boolean,
    isSelected: Boolean,
    onCut: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onSelectAll: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val g = MaterialTheme.glass
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .height(IntrinsicSize.Min)
            .clip(shape)
            .background(cs.surfaceContainerHigh.copy(alpha = 0.96f))
            .border(1.dp, g.borderTop, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasNumber && isSelected) {
            ToolbarAction("Cut", onCut)
            VerticalDivider(modifier = Modifier.fillMaxHeight().padding(vertical = 8.dp), color = cs.outlineVariant.copy(alpha = 0.5f))
        }
        if (hasNumber) {
            ToolbarAction("Copy", onCopy)
            VerticalDivider(modifier = Modifier.fillMaxHeight().padding(vertical = 8.dp), color = cs.outlineVariant.copy(alpha = 0.5f))
        }
        ToolbarAction("Paste", onPaste)
        if (hasNumber && !isSelected) {
            VerticalDivider(modifier = Modifier.fillMaxHeight().padding(vertical = 8.dp), color = cs.outlineVariant.copy(alpha = 0.5f))
            ToolbarAction("Select all", onSelectAll)
        }
    }
}

@Composable
private fun ToolbarAction(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

private fun readClipboardText(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = cm.primaryClip ?: return null
    if (clip.itemCount <= 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}

private fun numberStyle(size: TextUnit) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Light,
    fontSize = size,
    letterSpacing = 0.8.sp,
)

@Composable
private fun SingleLineNumber(number: String, isSelected: Boolean = false) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val cs = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val maxWidthPx = with(density) { maxWidth.roundToPx() }
        val fontSize = remember(number, maxWidthPx) { fitFontSize(measurer, number, maxWidthPx) }
        Text(
            text = number,
            style = numberStyle(fontSize),
            color = cs.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            textAlign = TextAlign.Center,
            modifier = if (isSelected) {
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(cs.primary.copy(alpha = 0.24f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            } else {
                Modifier
            },
        )
    }
}

private fun fitFontSize(measurer: TextMeasurer, text: String, maxWidthPx: Int): TextUnit {
    val available = maxWidthPx * 0.94f
    var size = MAX_FONT_SP
    while (size > MIN_FONT_SP) {
        val width = measurer.measure(
            text = text,
            style = numberStyle(size.sp),
            softWrap = false,
            maxLines = 1,
        ).size.width
        if (width <= available) break
        size--
    }
    return size.sp
}