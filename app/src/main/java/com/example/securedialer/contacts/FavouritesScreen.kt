package com.example.securedialer.contacts

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securedialer.calllog.callKey
import com.example.securedialer.permissions.DialerPermissionState
import com.example.securedialer.ui.common.Avatar
import com.example.securedialer.ui.common.DragHandleGlyph
import com.example.securedialer.ui.common.EmptyState
import com.example.securedialer.ui.common.PermissionPrompt
import com.example.securedialer.ui.theme.glass
import com.example.securedialer.ui.theme.glassSurface
import com.example.securedialer.util.BdNumberUtils

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FavouritesScreen(
    viewModel: ContactsViewModel,
    permissions: DialerPermissionState,
    favouriteOrder: List<Long>,
    hiddenKeys: Set<String>,
    onSaveOrder: (List<Long>) -> Unit,
    onRequestCall: (String, String, String?) -> Unit,
    onOpenContact: (Contact) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val g = MaterialTheme.glass
    val cs = MaterialTheme.colorScheme
    val listState = rememberLazyListState()

    val visibleAll = remember(state.all, hiddenKeys) {
        if (hiddenKeys.isEmpty()) state.all
        else state.all.filterNot { c -> c.phones.any { callKey(it.raw) in hiddenKeys } }
    }

    val orderedFavourites = remember(visibleAll, favouriteOrder) {
        val starred = visibleAll.filter { it.starred }
        val rank = favouriteOrder.withIndex().associate { it.value to it.index }
        starred.sortedWith(compareBy<Contact> { rank[it.id] ?: Int.MAX_VALUE }.thenBy { it.name.lowercase() })
    }
    val frequent = remember(visibleAll) {
        visibleAll.filter { !it.starred && it.timesContacted > 0 && it.primary != null }
            .sortedByDescending { it.timesContacted }
            .take(10)
    }

    var editMode by remember { mutableStateOf(false) }
    var workingOrder by remember(orderedFavourites, editMode) { mutableStateOf(orderedFavourites) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    BackHandler(enabled = editMode) {
        editMode = false
        selectedIds = emptySet()
    }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (editMode) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { editMode = false; selectedIds = emptySet() }) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel")
                }
                Text(
                    if (selectedIds.isEmpty()) "Reorder or select" else "${selectedIds.size} selected",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (selectedIds.isNotEmpty()) {
                    TextButton(onClick = {
                        val remaining = workingOrder.filterNot { it.id in selectedIds }
                        onSaveOrder(remaining.map { it.id })
                        viewModel.applyFavourites(remaining.map { it.id }.toSet())
                        editMode = false
                        selectedIds = emptySet()
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = g.missed, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Remove", color = g.missed)
                    }
                }
                IconButton(onClick = {
                    onSaveOrder(workingOrder.map { it.id })
                    editMode = false
                    selectedIds = emptySet()
                }) { Icon(Icons.Default.Check, contentDescription = "Save order", tint = cs.primary) }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Favourites",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                if (orderedFavourites.isNotEmpty()) {
                    TextButton(onClick = {
                        workingOrder = orderedFavourites
                        selectedIds = emptySet()
                        editMode = true
                    }) { Text("Edit", color = cs.primary) }
                }
            }
        }

        when {
            state.permissionMissing -> Box(Modifier.weight(1f).fillMaxWidth().glassSurface(RoundedCornerShape(28.dp), 0.dp), contentAlignment = Alignment.Center) {
                PermissionPrompt(Icons.Default.Star, "Contacts are off", "Allow contacts access to see your favourites.", permissions)
            }
            state.loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            orderedFavourites.isEmpty() && frequent.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth().glassSurface(RoundedCornerShape(28.dp), 0.dp), contentAlignment = Alignment.Center) {
                EmptyState(Icons.Default.Star, "No favourites yet", "Tap the + button below to add favourites.")
            }
            editMode -> {
                var rowHeightPx by remember { mutableIntStateOf(0) }
                var draggedId by remember { mutableStateOf<Long?>(null) }
                var dragOffsetY by remember { mutableFloatStateOf(0f) }

                LazyColumn(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    item(key = "edit_hdr") {
                        Text(
                            "DRAG = TO REORDER \u00B7 CHECK TO REMOVE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.primary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                    items(workingOrder, key = { "edit_${it.id}" }) { contact ->
                        val isDragging = draggedId == contact.id
                        val isChecked = contact.id in selectedIds
                        val latestList by rememberUpdatedState(workingOrder)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDragging) 1f else 0f)
                                .graphicsLayer { translationY = if (isDragging) dragOffsetY else 0f }
                                .onSizeChanged { if (it.height > 0) rowHeightPx = it.height }
                                .glassSurface(RoundedCornerShape(22.dp), elevation = 0.dp)
                                .clickable { selectedIds = if (isChecked) selectedIds - contact.id else selectedIds + contact.id }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(38.dp)
                                    .pointerInput(contact.id) {
                                        detectVerticalDragGestures(
                                            onDragStart = { draggedId = contact.id; dragOffsetY = 0f },
                                            onDragEnd = { draggedId = null; dragOffsetY = 0f },
                                            onDragCancel = { draggedId = null; dragOffsetY = 0f },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetY += dragAmount
                                                val threshold = (rowHeightPx.takeIf { it > 0 } ?: 140) * 0.7f
                                                if (kotlin.math.abs(dragOffsetY) > threshold) {
                                                    val current = latestList
                                                    val idx = current.indexOfFirst { it.id == contact.id }
                                                    val dir = if (dragOffsetY > 0f) 1 else -1
                                                    val targetIdx = idx + dir
                                                    if (idx >= 0 && targetIdx in current.indices) {
                                                        val mutable = current.toMutableList()
                                                        val moved = mutable.removeAt(idx)
                                                        mutable.add(targetIdx, moved)
                                                        workingOrder = mutable
                                                        dragOffsetY -= dir * threshold
                                                    }
                                                }
                                            },
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) { DragHandleGlyph(Modifier.size(20.dp), color = cs.onSurfaceVariant) }
                            Spacer(Modifier.width(8.dp))
                            Avatar(contact.name, contact.photoUri, 42.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(contact.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                contact.primary?.let { Text(BdNumberUtils.formatDisplay(it.raw), fontSize = 12.sp, color = cs.onSurfaceVariant) }
                            }
                            Checkbox(checked = isChecked, onCheckedChange = {
                                selectedIds = if (isChecked) selectedIds - contact.id else selectedIds + contact.id
                            })
                        }
                    }
                }
            }
            else -> LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
            ) {
                if (orderedFavourites.isNotEmpty()) {
                    item(key = "hdr_starred", contentType = "hdr") {
                        Text(
                            "STARRED (${orderedFavourites.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.primary,
                            modifier = Modifier.padding(bottom = 2.dp, start = 4.dp),
                        )
                    }
                    items(orderedFavourites, key = { "fav_${it.id}" }, contentType = { "card" }) { contact ->
                        FavouriteRowCard(
                            contact = contact,
                            isStarred = true,
                            onCall = { num -> onRequestCall(contact.name, num, null) },
                            onOpen = { onOpenContact(contact) },
                        )
                    }
                }
                if (frequent.isNotEmpty()) {
                    item(key = "hdr_freq", contentType = "hdr") {
                        Text(
                            "FREQUENT (${frequent.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp),
                        )
                    }
                    items(frequent, key = { "freq_${it.id}" }, contentType = { "card" }) { contact ->
                        FavouriteRowCard(
                            contact = contact,
                            isStarred = false,
                            onCall = { num -> onRequestCall(contact.name, num, null) },
                            onOpen = { onOpenContact(contact) },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.padding(bottom = 8.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavouriteRowCard(
    contact: Contact,
    isStarred: Boolean,
    onCall: (String) -> Unit,
    onOpen: () -> Unit,
) {
    val g = MaterialTheme.glass
    val cs = MaterialTheme.colorScheme
    val number = contact.primary?.dialable
    Row(
        Modifier
            .fillMaxWidth()
            .glassSurface(RoundedCornerShape(24.dp), elevation = 0.dp)
            .combinedClickable(
                onClickLabel = if (number != null) "Call ${contact.name}" else "Open ${contact.name}",
                onClick = { if (number != null) onCall(number) else onOpen() },
                onLongClickLabel = "Open contact",
                onLongClick = onOpen,
            )
            .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(contact.name, contact.photoUri, 46.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                contact.name,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            contact.primary?.let {
                Text(
                    "${it.label} \u00B7 ${BdNumberUtils.formatDisplay(it.raw)}",
                    fontSize = 13.sp,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (isStarred) {
            Icon(
                Icons.Default.Star,
                contentDescription = "Favourite",
                tint = g.star,
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(onClick = onOpen) {
            Icon(
                Icons.Default.Info,
                contentDescription = "Details for ${contact.name}",
                tint = cs.onSurfaceVariant,
            )
        }
    }
}