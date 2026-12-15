package com.example.securedialer.calllog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securedialer.ip.IpApp
import com.example.securedialer.sim.SimInfo
import com.example.securedialer.ui.common.Avatar
import com.example.securedialer.ui.common.IpAppRow
import com.example.securedialer.ui.theme.glass
import com.example.securedialer.util.BdNumberUtils
import com.example.securedialer.util.OperatorBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallBackSheet(
    title: String,
    number: String,
    subtitle: String?,
    sims: List<SimInfo>,
    onSim: (SimInfo) -> Unit,
    onIp: (IpApp) -> Unit,
    onDismiss: () -> Unit,
) {
    val g = MaterialTheme.glass
    val cs = MaterialTheme.colorScheme
    val formattedNum = remember(number) { BdNumberUtils.formatDisplay(number) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(title, null, 52.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                    if (title != formattedNum && title != number) {
                        Text(formattedNum, color = cs.onSurfaceVariant, fontSize = 14.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (subtitle != null) Text(subtitle, color = cs.onSurfaceVariant, fontSize = 12.sp)
                        OperatorBadge(number = number, fontSize = 10.sp)
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text("SIM Call", style = MaterialTheme.typography.titleSmall, color = cs.primary)
            Spacer(Modifier.height(8.dp))
            if (sims.isEmpty()) {
                Text("No active SIM detected", color = cs.onSurfaceVariant)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    sims.forEach { sim ->
                        Button(
                            onClick = { onSim(sim) },
                            colors = ButtonDefaults.buttonColors(containerColor = g.call, contentColor = g.onCall),
                            modifier = Modifier.weight(1f).height(50.dp),
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(sim.carrierName.ifBlank { "SIM ${sim.slotIndex + 1}" }, maxLines = 1)
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text("IP Call", style = MaterialTheme.typography.titleSmall, color = cs.primary)
            Spacer(Modifier.height(10.dp))
            IpAppRow(onSelect = onIp)
            Spacer(Modifier.height(26.dp))
        }
    }
}
