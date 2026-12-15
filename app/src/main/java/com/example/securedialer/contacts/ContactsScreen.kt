package com.example.securedialer.contacts

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securedialer.calllog.callKey
import com.example.securedialer.permissions.DialerPermissionState
import com.example.securedialer.settings.ContactNameFormat
import com.example.securedialer.settings.ContactSortOrder
import com.example.securedialer.settings.MyCardData
import com.example.securedialer.ui.common.Avatar
import com.example.securedialer.ui.common.EmptyState
import com.example.securedialer.ui.common.GlassSearchField
import com.example.securedialer.ui.common.PermissionPrompt
import com.example.securedialer.ui.theme.glass
import com.example.securedialer.ui.theme.glassSurface

import kotlinx.coroutines.launch
import java.text.Normalizer

private sealed interface ContactRow {
    val key: String

    data class Header(val letter: Char) : ContactRow {
        override val key get() = "h_$letter"
    }

    data class Item(val contact: Contact, val displayName: String) : ContactRow {
        override val key get() = "c_${contact.id}"
    }
}

private class Sections(val rows: List<ContactRow>, val letterIndex: Map<Char, Int>)

private fun letterOf(name: String): Char {
    val base = Normalizer.normalize(name.trim().take(1), Normalizer.Form.NFD)
        .firstOrNull()?.uppercaseChar() ?: return '#'
    return if (base in 'A'..'Z') base else '#'
}

private fun buildSections(
    all: List<Contact>,
    query: String,
    accountFilter: String,
    sortOrder: ContactSortOrder,
    nameFormat: ContactNameFormat,
    hiddenKeys: Set<String>,
): Sections {
    val visible = if (hiddenKeys.isEmpty()) all else all.filterNot { c ->
        c.phones.any { callKey(it.raw) in hiddenKeys }
    }

    val accountFiltered = when (accountFilter) {
        "ALL" -> visible
        "PHONE" -> visible.filter { it.accountName.isNullOrBlank() }
        else -> visible.filter { it.accountName.equals(accountFilter, ignoreCase = true) }
    }

    val q = query.trim()
    val qDigits = q.filter { it in '0'..'9' }
    val filtered = if (q.isEmpty()) accountFiltered else accountFiltered.filter { c ->
        c.name.contains(q, ignoreCase = true) ||
            (qDigits.isNotEmpty() && c.phones.any { p -> p.raw.filter { it in '0'..'9' }.contains(qDigits) })
    }

    val sorted = when (sortOrder) {
        ContactSortOrder.FIRST_NAME -> filtered.sortedBy { it.name.lowercase() }
        ContactSortOrder.LAST_NAME -> filtered.sortedBy { it.sortKeyLast.lowercase() }
    }

    val grouped = sorted.groupBy { c ->
        val keyStr = if (sortOrder == ContactSortOrder.LAST_NAME) c.sortKeyLast else c.name
        letterOf(keyStr)
    }

    val rows = ArrayList<ContactRow>()
    val index = HashMap<Char, Int>()
    for (letter in ALPHABET) {
        val list = grouped[letter] ?: continue
        index[letter] = rows.size
        rows.add(ContactRow.Header(letter))
        list.forEach { contact ->
            val label = if (nameFormat == ContactNameFormat.LAST_FIRST) contact.sortKeyLast else contact.name
            rows.add(ContactRow.Item(contact, label))
        }
    }
    return Sections(rows, index)
}

@Composable
fun ContactsScreen(
    viewModel: ContactsViewModel,
    permissions: DialerPermissionState,
    myCard: MyCardData,
    simpleView: Boolean,
    accountFilter: String,
    sortOrder: ContactSortOrder,
    nameFormat: ContactNameFormat,
    hiddenKeys: Set<String>,
    onOpenContact: (Contact) -> Unit,
    onOpenGroups: () -> Unit,
    onOpenMyCard: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenContactsSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sections = remember(state.all, state.query, accountFilter, sortOrder, nameFormat, hiddenKeys) {
        buildSections(state.all, state.query, accountFilter, sortOrder, nameFormat, hiddenKeys)
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val shownCount = remember(sections) { sections.rows.count { it is ContactRow.Item } }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    "Contacts",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!state.permissionMissing && !state.loading) {
                    Text(
                        "$shownCount contacts",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, contentDescription = "More options") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Private vault") }, onClick = { menuOpen = false; onOpenVault() })
                    DropdownMenuItem(text = { Text("Settings") }, onClick = { menuOpen = false; onOpenContactsSettings() })
                }
            }
        }
        GlassSearchField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            placeholder = "Search name or number",
        )
        Spacer(Modifier.height(10.dp))

        Box(Modifier.weight(1f).fillMaxWidth()) {
            Box(Modifier.matchParentSize().glassSurface(RoundedCornerShape(28.dp), elevation = 0.dp))
            Box(Modifier.fillMaxSize().padding(vertical = 8.dp).clipToBounds()) {
            when {
                state.permissionMissing -> PermissionPrompt(
                    icon = Icons.Default.Person,
                    title = "Contacts are off",
                    message = "Allow contacts access to browse and call your contacts.",
                    permissions = permissions,
                    modifier = Modifier.align(Alignment.Center),
                )
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                sections.rows.isEmpty() && state.query.isNotBlank() -> EmptyState(
                    icon = Icons.Default.Person,
                    title = "No matches",
                    subtitle = "Try a different name or number.",
                    modifier = Modifier.align(Alignment.Center),
                )
                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(top = 2.dp, end = 28.dp, bottom = 90.dp),
                    ) {
                        if (state.query.isBlank()) {
                            item(key = "groups", contentType = "special") {
                                SpecialRow("Groups", "${state.groups.size} groups", simpleView, onOpenGroups)
                            }
                            item(key = "mycard", contentType = "special") {
                                SpecialRow(myCard.name, "My card", simpleView, onOpenMyCard)
                            }
                        }
                        items(
                            sections.rows,
                            key = { it.key },
                            contentType = { if (it is ContactRow.Header) "header" else "contact" },
                        ) { row ->
                            when (row) {
                                is ContactRow.Header -> LetterHeader(row.letter)
                                is ContactRow.Item -> ContactListItem(row.contact, row.displayName, simpleView) {
                                    onOpenContact(row.contact)
                                }
                            }
                        }
                    }
                    if (sections.letterIndex.isNotEmpty()) {
                        val headerOffset = if (state.query.isBlank()) 2 else 0
                        AlphabetScroller(
                            available = sections.letterIndex.keys,
                            onLetter = { letter ->
                                val from = ALPHABET.indexOf(letter)
                                val target = ALPHABET.drop(from).firstNotNullOfOrNull { sections.letterIndex[it] }
                                    ?: sections.letterIndex.values.maxOrNull()
                                if (target != null) scope.launch { listState.scrollToItem(target + headerOffset) }
                            },
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 4.dp, top = 8.dp, bottom = 8.dp),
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
private fun SpecialRow(title: String, subtitle: String, simpleView: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!simpleView) {
            Avatar(title, null, 42.dp)
            Spacer(Modifier.width(12.dp))
        }
        Column {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = cs.onSurface)
            Text(subtitle, fontSize = 13.sp, color = cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun LetterHeader(letter: Char) {
    Text(
        letter.toString(),
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun ContactListItem(contact: Contact, displayName: String, simpleView: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!simpleView) {
            Avatar(displayName, contact.photoUri, 42.dp)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                displayName,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!simpleView) {
                contact.primary?.let {
                    Text(
                        "${it.label} \u00B7 ${it.formatted}",
                        fontSize = 13.sp,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (contact.starred) {
            Icon(
                Icons.Default.Star,
                contentDescription = "Favourite",
                tint = MaterialTheme.glass.star,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}