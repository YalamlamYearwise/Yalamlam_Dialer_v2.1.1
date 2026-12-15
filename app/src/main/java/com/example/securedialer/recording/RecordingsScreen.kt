package com.example.securedialer.recording

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.securedialer.ui.common.EmptyState
import com.example.securedialer.ui.common.GlassSearchField
import com.example.securedialer.ui.common.RefreshOnResume
import com.example.securedialer.ui.theme.glass
import com.example.securedialer.ui.theme.glassSurface
import kotlinx.coroutines.delay

private enum class RecSort(val label: String) { NEWEST("Newest"), LARGEST("Largest"), NAME("Name") }

private fun stripAudioExt(name: String): String =
    name.removeSuffix(".wav").removeSuffix(".m4a")

@Composable
fun RecordingsScreen(
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val vm: RecordingsViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val player = remember { AudioPlayer(context) }
    val cs = MaterialTheme.colorScheme

    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(RecSort.NEWEST) }
    var renaming by remember { mutableStateOf<RecordingItem?>(null) }
    var deleting by remember { mutableStateOf<RecordingItem?>(null) }

    val filtered = remember(state.items, query, sort) {
        val q = query.trim()
        val list = if (q.isEmpty()) state.items else state.items.filter { it.name.contains(q, ignoreCase = true) }
        when (sort) {
            RecSort.NEWEST -> list.sortedByDescending { it.dateMs }
            RecSort.LARGEST -> list.sortedByDescending { it.sizeBytes }
            RecSort.NAME -> list.sortedBy { it.name.lowercase() }
        }
    }

    DisposableEffect(player) { onDispose { player.release() } }
    BackHandler(onBack = onBack)
    RefreshOnResume { vm.refresh() }

    LaunchedEffect(player.playing) {
        while (player.playing) {
            player.poll()
            delay(250)
        }
    }
    LaunchedEffect(player.error) { player.error?.let { onMessage(it); player.error = null } }

    var exporting by remember { mutableStateOf<RecordingItem?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(RecordingStorage.MIME)) { uri ->
        val item = exporting
        exporting = null
        if (uri != null && item != null) {
            vm.export(item, uri) { ok -> onMessage(if (ok) "Saved" else "Couldn't save the recording") }
        }
    }

    Column(modifier.fillMaxSize().systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Column(Modifier.weight(1f)) {
                Text("Call recordings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Light)
                Text("${state.items.size} files", fontSize = 12.sp, color = cs.onSurfaceVariant)
            }
        }

        Column(Modifier.padding(horizontal = 16.dp)) {
            GlassSearchField(value = query, onValueChange = { query = it }, placeholder = "Search recordings")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecSort.entries.forEach { s ->
                    val active = sort == s
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) cs.primaryContainer else Color.Transparent)
                            .then(if (active) Modifier else Modifier.glassSurface(RoundedCornerShape(50), 0.dp))
                            .clickable { sort = s }
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(s.label, fontSize = 12.sp, color = if (active) cs.onPrimaryContainer else cs.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .glassSurface(RoundedCornerShape(28.dp), elevation = 0.dp),
        ) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                filtered.isEmpty() -> EmptyState(
                    icon = Icons.Default.PlayArrow,
                    title = if (query.isBlank()) "No recordings yet" else "No matching recordings",
                    subtitle = "Turn on Auto call recording in Settings or tap Record during a call.",
                    modifier = Modifier.align(Alignment.Center),
                )
                else -> LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
                    items(filtered, key = { it.uri.toString() }) { item ->
                        val isCurrent = player.current?.uri == item.uri
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(onClickLabel = "Play") { player.play(item) }
                                .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    stripAudioExt(item.name),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isCurrent) cs.primary else cs.onSurface,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    listOf(
                                        DateUtils.formatDateTime(
                                            context, item.dateMs,
                                            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
                                        ),
                                        Formatter.formatShortFileSize(context, item.sizeBytes),
                                        originLabel(item.origin),
                                    ).joinToString(" \u00B7 "),
                                    color = cs.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            IconButton(onClick = { renaming = item }) { Icon(Icons.Default.Edit, contentDescription = "Rename") }
                            IconButton(onClick = {
                                exporting = item
                                exportLauncher.launch(item.name)
                            }) { Icon(Icons.Default.Share, contentDescription = "Save to Drive or another place") }
                            IconButton(onClick = { deleting = item }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.glass.missed)
                            }
                        }
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))
                    }
                }
            }
        }

        player.current?.let { item -> PlayerBar(player, item) }
        Spacer(Modifier.height(8.dp))
    }

    renaming?.let { item ->
        var newName by remember(item) { mutableStateOf(stripAudioExt(item.name)) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename recording") },
            text = {
                OutlinedTextField(value = newName, onValueChange = { newName = it.take(50) }, label = { Text("File name") }, singleLine = true)
            },
            confirmButton = {
                TextButton(enabled = newName.isNotBlank(), onClick = {
                    val target = item
                    renaming = null
                    vm.rename(target, newName) { ok -> onMessage(if (ok) "Renamed" else "Couldn't rename recording") }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } },
        )
    }

    deleting?.let { item ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete recording?") },
            text = { Text("${item.name} will be permanently removed.") },
            confirmButton = {
                TextButton(onClick = {
                    val target = item
                    deleting = null
                    if (player.current?.uri == target.uri) player.release()
                    vm.delete(target) { ok -> if (!ok) onMessage("Couldn't delete recording") }
                }) { Text("Delete", color = MaterialTheme.glass.missed) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PlayerBar(player: AudioPlayer, item: RecordingItem) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .glassSurface(RoundedCornerShape(24.dp), elevation = 0.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(stripAudioExt(item.name), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
        Slider(
            value = player.positionMs.toFloat(),
            onValueChange = { player.seekTo(it.toInt()) },
            valueRange = 0f..player.durationMs.coerceAtLeast(1).toFloat(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${clock(player.positionMs)} / ${clock(player.durationMs)}", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { player.toggle() }) { Text(if (player.playing) "Pause" else "Play") }
            Spacer(Modifier.width(4.dp))
            TextButton(onClick = { player.release() }) { Text("Close") }
        }
    }
}

private fun clock(ms: Int): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

private fun originLabel(origin: RecordingOrigin) = when (origin) {
    RecordingOrigin.MEDIA_STORE -> "Internal"
    RecordingOrigin.SD_TREE -> "SD card"
    RecordingOrigin.APP_PRIVATE -> "Pending Drive"
}
