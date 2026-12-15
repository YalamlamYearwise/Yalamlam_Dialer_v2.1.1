package com.example.securedialer.calllog

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securedialer.permissions.DialerPermissionState
import com.example.securedialer.ui.common.Avatar
import com.example.securedialer.ui.common.EmptyState
import com.example.securedialer.ui.common.PermissionPrompt
import com.example.securedialer.ui.common.rememberRighteousFont
import com.example.securedialer.ui.theme.glass
import com.example.securedialer.ui.theme.glassSurface
import com.example.securedialer.util.BdNumberUtils
import com.example.securedialer.util.OperatorBadge

@Composable
fun RecentsScreen(
    viewModel: RecentsViewModel,
    permissions: DialerPermissionState,
    onRequestCall: (String, String, String?) -> Unit,
    onOpenDetail: (CallGroup) -> Unit,
    onOpenRecordings: () -> Unit,
    onOpenBlocked: () -> Unit,
    onOpenSettings: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val righteousFont = rememberRighteousFont()
    var menuOpen by remember { mutableStateOf(false) }

    BackHandler(enabled = state.selectionMode) { viewModel.exitSelectionMode() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { onMessage(it) }
    }

    val brandText = remember(righteousFont) {
        buildAnnotatedString {
            withStyle(SpanStyle(fontFamily = righteousFont, fontWeight = FontWeight.Normal, letterSpacing = 0.4.sp)) {
                append("Yalamlam")
            }
            withStyle(SpanStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Light)) {
                append(" Dialer")
            }
        }
    }

    fun request(group: CallGroup) {
        val latest = group.latest
        val displayTitle = group.name ?: BdNumberUtils.formatDisplay(group.number).ifEmpty { "Unknown" }
        val sub = "${latest.kind.label} \u00B7 ${latest.source.tag} \u00B7 ${formatCallTime(context, latest.timestamp)}"
        onRequestCall(displayTitle, group.number, sub)
    }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (state.selectionMode) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = viewModel::exitSelectionMode) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel")
                }
                Text(
                    if (state.selectedGroupIds.isEmpty()) "None selected" else "${state.selectedGroupIds.size} selected",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = viewModel::toggleSelectAll) {
                    Text(
                        if (state.groups.isNotEmpty() && state.selectedGroupIds.size == state.groups.size) "Deselect all"
                        else "Select all"
                    )
                }
                IconButton(enabled = state.selectedGroupIds.isNotEmpty(), onClick = viewModel::deleteSelected) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.glass.missed)
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = brandText,
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, contentDescription = "More options") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Call recordings") }, onClick = { menuOpen = false; onOpenRecordings() })
                        DropdownMenuItem(text = { Text("Delete entries") }, onClick = { menuOpen = false; viewModel.enterSelectionMode() })
                        DropdownMenuItem(text = { Text("Block") }, onClick = { menuOpen = false; onOpenBlocked() })
                        DropdownMenuItem(text = { Text("Settings") }, onClick = { menuOpen = false; onOpenSettings() })
                    }
                }
            }

            FilterStrip(selected = state.filter, onSelect = viewModel::setFilter)
            Spacer(Modifier.height(8.dp))
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            Box(Modifier.matchParentSize().glassSurface(RoundedCornerShape(28.dp), elevation = 0.dp))
            Box(Modifier.fillMaxSize().padding(vertical = 8.dp).clipToBounds()) {
            when {
                state.permissionMissing -> PermissionPrompt(
                    icon = Icons.Default.Call,
                    title = "Call history is off",
                    message = "Allow call log access to see your recent and missed calls.",
                    permissions = permissions,
                    modifier = Modifier.align(Alignment.Center),
                )
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.groups.isEmpty() -> EmptyState(
                    icon = Icons.Default.Call,
                    title = "No ${state.filter.label.lowercase()} calls",
                    subtitle = "SIM, Alaap, Brilliant & OrbiTalk calls will show up here.",
                    modifier = Modifier.align(Alignment.Center),
                )
                else -> LazyColumn(state = listState, contentPadding = PaddingValues(top = 2.dp, bottom = 90.dp)) {
                    items(state.groups, key = { it.latest.id }, contentType = { "call_row" }) { group ->
                        val isChecked = group.latest.id in state.selectedGroupIds
                        CallRow(
                            group = group,
                            selectionMode = state.selectionMode,
                            checked = isChecked,
                            onCall = {
                                if (state.selectionMode) viewModel.toggleSelect(group.latest.id)
                                else request(group)
                            },
                            onLongPress = {
                                if (!state.selectionMode) viewModel.enterSelectionMode()
                                viewModel.toggleSelect(group.latest.id)
                            },
                            onInfo = { onOpenDetail(group) },
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 72.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        )
                    }
                }
            }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun FilterStrip(selected: CallFilter, onSelect: (CallFilter) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CallFilter.entries.forEach { filter ->
            val isSelected = filter == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) cs.primaryContainer else cs.surfaceVariant.copy(alpha = 0.40f))
                    .border(
                        0.75.dp,
                        if (isSelected) cs.primary.copy(alpha = 0.45f) else cs.onSurface.copy(alpha = 0.12f),
                        RoundedCornerShape(50),
                    )
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(filter) })
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    filter.label,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = if (isSelected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CallRow(
    group: CallGroup,
    selectionMode: Boolean,
    checked: Boolean,
    onCall: () -> Unit,
    onLongPress: () -> Unit,
    onInfo: () -> Unit,
) {
    val g = MaterialTheme.glass
    val cs = MaterialTheme.colorScheme
    val latest = group.latest
    val missed = latest.kind == CallKind.MISSED
    val canCall = group.number.isNotEmpty() || selectionMode
    val baseTitle = group.name ?: group.formattedNumber.ifEmpty { "Unknown" }
    val title = if (group.entries.size > 1) "$baseTitle (${group.entries.size})" else baseTitle

    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                enabled = canCall,
                onClickLabel = if (selectionMode) "Select" else "Call options",
                onClick = onCall,
                onLongClick = onLongPress,
            )
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Avatar(name = baseTitle, photoUri = null, size = 44.dp)
            CallTypeBadge(kind = latest.kind, size = 20.dp, modifier = Modifier.align(Alignment.BottomEnd))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (missed) g.missed else cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CallSourceBadge(latest.source)
                Spacer(Modifier.width(7.dp))
                Text(
                    group.formattedTime,
                    fontSize = 12.sp,
                    color = if (missed) g.missed else cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val opLabel = group.operatorLabel
                if (opLabel != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = opLabel,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = cs.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .background(cs.surfaceVariant.copy(alpha = 0.65f), RoundedCornerShape(50))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
        if (selectionMode) {
            Checkbox(checked = checked, onCheckedChange = { onCall() })
        } else {
            IconButton(onClick = onInfo) {
                Icon(Icons.Default.Info, contentDescription = "Call details for $baseTitle", tint = cs.onSurfaceVariant)
            }
        }
    }
}