package com.example.securedialer.ui.common

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.example.securedialer.ip.IpApp
import com.example.securedialer.ip.IpAppRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val ipLogoCache = HashMap<String, ImageBitmap?>()
private var cachedInstalledApps: Set<IpApp>? = null

private val IpApp.shortName: String
    get() = when (this) {
        IpApp.BRILLIANT -> "Brilliant"
        else -> label
    }

@Composable
fun IpAppRow(onSelect: (IpApp) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val installed by produceState(initialValue = cachedInstalledApps ?: IpApp.entries.toSet()) {
        if (cachedInstalledApps == null) {
            value = withContext(Dispatchers.IO) {
                val repo = IpAppRepository(context)
                IpApp.entries.filter { repo.isInstalled(it) }.toSet().also { cachedInstalledApps = it }
            }
        }
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        IpApp.entries.forEach { app ->
            val isInstalled = app in installed
            Column(
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClickLabel = if (isInstalled) "Call with ${app.label}" else "Install ${app.label}") { onSelect(app) }
                    .semantics { contentDescription = if (isInstalled) app.label else "${app.label}, not installed" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box {
                    IpLogo(app.packageName, Modifier.size(52.dp).alpha(if (isInstalled) 1f else 0.4f))
                    if (!isInstalled) {
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    app.shortName,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(width = 60.dp, height = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun IpLogo(packageName: String, modifier: Modifier) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val bitmap by produceState(initialValue = ipLogoCache[packageName], key1 = packageName) {
        if (!ipLogoCache.containsKey(packageName)) {
            value = withContext(Dispatchers.IO) {
                loadAppIcon(context, packageName).also { ipLogoCache[packageName] = it }
            }
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier,
        )
    } else {
        Box(modifier.clip(CircleShape).background(cs.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Call, contentDescription = null, tint = cs.onSurfaceVariant)
        }
    }
}

private fun loadAppIcon(context: Context, packageName: String): ImageBitmap? =
    runCatching { context.packageManager.getApplicationIcon(packageName).toBitmap(128, 128).asImageBitmap() }.getOrNull()
