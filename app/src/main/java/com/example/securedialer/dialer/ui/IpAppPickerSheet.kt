package com.example.securedialer.dialer.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.securedialer.ip.IpApp
import com.example.securedialer.ip.IpAppRepository
import com.example.securedialer.ui.common.IpAppRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IpAppPickerSheet(
    apps: List<IpApp>,
    onSelect: (IpApp) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            Text("IP Call", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            IpAppRow(onSelect = onSelect)
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun InstallBadge() {
    val cs = MaterialTheme.colorScheme
    Text(
        text = "Install",
        style = MaterialTheme.typography.labelMedium,
        color = cs.onPrimaryContainer,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(cs.primaryContainer)
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

@Composable
private fun AppIcon(packageName: String) {
    val context = LocalContext.current
    val bitmap = remember(packageName) {
        runCatching {
            context.packageManager.getApplicationIcon(packageName).toBitmap(96, 96).asImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(40.dp))
    } else {
        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(40.dp))
    }
}
