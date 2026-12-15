package com.example.securedialer.calllog

import android.content.Intent
import android.provider.ContactsContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securedialer.contacts.ContactNumber
import com.example.securedialer.ui.common.Avatar
import com.example.securedialer.ui.common.tryStartActivity
import com.example.securedialer.ui.theme.glass

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallDetailsSheet(
    detail: CallDetail,
    onDismiss: () -> Unit,
    onCall: () -> Unit,
    blocked: Boolean,
    onToggleBlock: () -> Unit,
) {
    val context = LocalContext.current
    val g = MaterialTheme.glass
    val cs = MaterialTheme.colorScheme
    val group = detail.group
    val dialable = ContactNumber.dialable(group.number)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(group.title, null, 56.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(group.title, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                    if (group.name != null && group.number.isNotEmpty()) {
                        Text(group.number, color = cs.onSurfaceVariant)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        onDismiss()
                        onCall()
                    },
                    enabled = group.number.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = g.call, contentColor = g.onCall),
                ) {
                    Icon(Icons.Default.Call, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Call")
                }
                if (group.name == null && dialable != null) {
                    FilledTonalButton(onClick = {
                        val insert = Intent(ContactsContract.Intents.Insert.ACTION).apply {
                            type = ContactsContract.RawContacts.CONTENT_TYPE
                            putExtra(ContactsContract.Intents.Insert.PHONE, dialable)
                        }
                        context.tryStartActivity(insert)
                    }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add contact")
                    }
                }
            }

            if (group.number.isNotEmpty() && dialable != null) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onToggleBlock,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = if (blocked) cs.primary else g.missed),
                ) { Text(if (blocked) "Unblock number" else "Block number") }
            }

            Spacer(Modifier.height(20.dp))
            Text("History", style = MaterialTheme.typography.titleSmall, color = cs.primary)
            Spacer(Modifier.height(4.dp))
        }

        LazyColumn(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp),
        ) {
            items(detail.history, key = { it.id }) { entry ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val missed = entry.kind == CallKind.MISSED
                    CallTypeBadge(entry.kind, size = 32.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${entry.kind.label} call",
                            color = if (missed) g.missed else cs.onSurface,
                        )
                        Text(
                            formatCallDateTime(context, entry.timestamp),
                            fontSize = 13.sp,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(formatDuration(entry.durationSec), fontSize = 13.sp, color = cs.onSurfaceVariant)
                        Text(entry.source.tag, fontSize = 12.sp, color = cs.onSurfaceVariant)
                    }
                }
                HorizontalDivider(
                    Modifier.padding(horizontal = 24.dp),
                    color = cs.outlineVariant.copy(alpha = 0.5f),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
