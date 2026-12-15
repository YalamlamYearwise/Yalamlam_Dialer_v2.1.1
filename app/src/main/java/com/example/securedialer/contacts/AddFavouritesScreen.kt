package com.example.securedialer.contacts

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.securedialer.ui.common.Avatar
import com.example.securedialer.ui.common.GlassSearchField

@Composable
fun AddFavouritesScreen(
    contacts: List<Contact>,
    onClose: () -> Unit,
    onConfirm: (Set<Long>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(contacts.filter { it.starred }.map { it.id }.toSet()) }
    BackHandler(onBack = onClose)

    val visible = remember(contacts, query) {
        val q = query.trim()
        val digits = q.filter { it in '0'..'9' }
        if (q.isEmpty()) contacts else contacts.filter { c ->
            c.name.contains(q, ignoreCase = true) ||
                (digits.isNotEmpty() && c.phones.any { p -> p.raw.filter { it in '0'..'9' }.contains(digits) })
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } }
            .systemBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Close") }
            Text("Add to favourites", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Light, modifier = Modifier.weight(1f))
            IconButton(onClick = { onConfirm(selected) }) {
                Icon(Icons.Default.Check, contentDescription = "Save favourites", tint = MaterialTheme.colorScheme.primary)
            }
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            GlassSearchField(value = query, onValueChange = { query = it.take(60) }, placeholder = "Search contacts")
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            items(visible, key = { it.id }) { c ->
                val checked = c.id in selected
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { selected = if (checked) selected - c.id else selected + c.id }
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(c.name, c.photoUri, 40.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.name, fontWeight = FontWeight.Medium, maxLines = 1)
                        c.primary?.let {
                            Text(it.raw, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Checkbox(checked = checked, onCheckedChange = null)
                }
            }
        }
    }
}
