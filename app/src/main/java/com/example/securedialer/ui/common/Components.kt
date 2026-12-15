package com.example.securedialer.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.securedialer.permissions.DialerPermissionState
import com.example.securedialer.permissions.PermissionStatus
import com.example.securedialer.ui.theme.glassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

fun Context.tryStartActivity(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

@Composable
fun rememberRighteousFont(): FontFamily {
    val context = LocalContext.current
    return remember {
        val id = context.resources.getIdentifier("righteous", "font", context.packageName)
        if (id != 0) {
            runCatching { ResourcesCompat.getFont(context, id)?.let { FontFamily(it) } }.getOrNull() ?: FontFamily.SansSerif
        } else {
            FontFamily.SansSerif
        }
    }
}

@Composable
fun RefreshOnResume(onResume: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val latest by rememberUpdatedState(onResume)
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) latest()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

private val photoCache = LruCache<String, ImageBitmap>(150)

@Composable
fun rememberContactPhoto(uriString: String?): ImageBitmap? {
    if (uriString == null) return null
    val context = LocalContext.current
    val cached = photoCache.get(uriString)
    if (cached != null) return cached
    val photo by produceState<ImageBitmap?>(initialValue = null, key1 = uriString) {
        value = withContext(Dispatchers.IO) { loadPhoto(context, uriString) }?.also { photoCache.put(uriString, it) }
    }
    return photo
}

private fun loadPhoto(context: Context, uriString: String): ImageBitmap? = try {
    val uri = Uri.parse(uriString)
    if (uri.scheme != "content" || uri.authority != ContactsContract.AUTHORITY) null
    else context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
}

@Composable
fun Avatar(name: String, photoUri: String?, size: Dp, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val photo = rememberContactPhoto(photoUri)
    val initial = name.trim().firstOrNull()?.takeIf { it.isLetter() }?.uppercaseChar()
    val bgBrush = remember(cs) {
        Brush.verticalGradient(listOf(cs.primary.copy(alpha = 0.24f), cs.primary.copy(alpha = 0.09f)))
    }
    val rimColor = remember(cs) { cs.onSurface.copy(alpha = 0.14f) }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgBrush)
            .border(0.85.dp, rimColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        when {
            photo != null -> Image(bitmap = photo, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            initial != null -> Text(initial.toString(), color = cs.onSurface, fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Medium)
            else -> Icon(Icons.Default.Person, contentDescription = null, tint = cs.onSurface.copy(alpha = 0.8f), modifier = Modifier.size(size * 0.55f))
        }
    }
}

@Composable
fun DialpadGlyph(modifier: Modifier = Modifier, color: Color = LocalContentColor.current, description: String? = null) {
    Canvas(modifier = modifier.then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)) {
        val r = size.minDimension / 11f
        for (row in 0..2) for (col in 0..2) {
            drawCircle(color = color, radius = r, center = Offset(size.width * (2 * col + 1) / 6f, size.height * (2 * row + 1) / 6f))
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

@Composable
fun PermissionPrompt(
    icon: ImageVector,
    title: String,
    message: String,
    permissions: DialerPermissionState,
    modifier: Modifier = Modifier,
) {
    val permanent = permissions.status == PermissionStatus.PERMANENTLY_DENIED
    EmptyState(icon, title, message, modifier) {
        Button(onClick = {
            if (permanent) permissions.openSettings()
            else if (permissions.missing.isNotEmpty()) permissions.request()
        }) { Text(if (permanent) "Open settings" else "Allow access") }
    }
}

@Composable
fun GlassSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = cs.onSurface, fontSize = 16.sp),
        cursorBrush = SolidColor(cs.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = modifier.fillMaxWidth().glassSurface(RoundedCornerShape(28.dp), elevation = 0.dp),
        decorationBox = { inner ->
            Row(Modifier.padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, color = cs.onSurfaceVariant, fontSize = 15.sp)
                    inner()
                }
                if (value.isNotEmpty()) {
                    IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                    }
                }
            }
        },
    )
}