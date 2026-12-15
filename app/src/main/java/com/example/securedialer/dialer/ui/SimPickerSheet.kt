package com.example.securedialer.dialer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.securedialer.sim.SimInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimPickerSheet(
    sims: List<SimInfo>,
    onSelect: (SimInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = "Call with",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        sims.forEach { sim ->
            ListItem(
                headlineContent = { Text(sim.label) },
                leadingContent = { Icon(Icons.Default.Call, contentDescription = null) },
                modifier = Modifier.clickable { onSelect(sim) },
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
