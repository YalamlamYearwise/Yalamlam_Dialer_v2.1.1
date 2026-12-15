package com.example.securedialer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Extra tokens for the frosted-glass look that Material's ColorScheme has no slot for. */
@Immutable
data class GlassColors(
    val backdropTop: Color,
    val backdropBottom: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val fillTop: Color,
    val fillBottom: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val shadow: Color,
    val call: Color,
    val onCall: Color,
    val missed: Color,
    val star: Color,
)

private val DarkGlass = GlassColors(
    backdropTop = Color(0xFF000000),
    backdropBottom = Color(0xFF000000),
    glowPrimary = Color(0x1F6C9EFF),   // subtle midnight sapphire refraction on pure AMOLED black
    glowSecondary = Color(0x142FD38A), // subtle emerald whisper
    fillTop = Color(0x1EFFFFFF),       // crisp obsidian frost (~12% sheen)
    fillBottom = Color(0x09FFFFFF),    // deep smoked obsidian fade into #000000
    borderTop = Color(0x4DFFFFFF),     // luminous top crystal rim
    borderBottom = Color(0x14FFFFFF),
    shadow = Color(0xAA000000),
    call = Color(0xFF2FD38A),
    onCall = Color(0xFF032115),
    missed = Color(0xFFFF5E5E),
    star = Color(0xFFF5C451),
)

private val LightGlass = GlassColors(
    backdropTop = Color(0xFFF8F5EF),
    backdropBottom = Color(0xFFE9E4DA),
    glowPrimary = Color(0x66E3C58A),
    glowSecondary = Color(0x4D9DB8E8),
    fillTop = Color(0xCCFFFFFF),
    fillBottom = Color(0x80FFFFFF),
    borderTop = Color(0xFFFFFFFF),
    borderBottom = Color(0x22000000),
    shadow = Color(0x33000000),
    call = Color(0xFF14A76C),
    onCall = Color(0xFFFFFFFF),
    missed = Color(0xFFC62F2F),
    star = Color(0xFFB8860B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9EC2FF),
    onPrimary = Color(0xFF061B3A),
    primaryContainer = Color(0xFF16243B),
    onPrimaryContainer = Color(0xFFE3EDFF),
    secondary = Color(0xFF7DD3FC),
    onSecondary = Color(0xFF072333),
    secondaryContainer = Color(0xFF112231),
    onSecondaryContainer = Color(0xFFCFF0FF),
    tertiary = Color(0xFF2FD38A),
    onTertiary = Color(0xFF032115),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF5F7FB),
    surface = Color(0xFF06070A),
    onSurface = Color(0xFFF5F7FB),
    surfaceVariant = Color(0xFF141822),
    onSurfaceVariant = Color(0xFFA0A8B8),
    outline = Color(0xFF4A5164),
    outlineVariant = Color(0xFF1F2433),
    error = Color(0xFFFF5E5E),
    onError = Color(0xFF3B0909),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF080A0F),
    surfaceContainer = Color(0xFF0E1118),
    surfaceContainerHigh = Color(0xFF151924),
    surfaceContainerHighest = Color(0xFF1C2130),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF8A5F14),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF6E3B9),
    onPrimaryContainer = Color(0xFF2B1E05),
    secondary = Color(0xFF3F5E96),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE6FA),
    onSecondaryContainer = Color(0xFF0A1F44),
    tertiary = Color(0xFF0F8F5C),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF6F3ED),
    onBackground = Color(0xFF1B1F2A),
    surface = Color(0xFFFBF9F5),
    onSurface = Color(0xFF1B1F2A),
    surfaceVariant = Color(0xFFECE7DD),
    onSurfaceVariant = Color(0xFF575C6B),
    outline = Color(0xFF8B8F9C),
    outlineVariant = Color(0xFFD9D3C6),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F5EF),
    surfaceContainer = Color(0xFFF3EFE7),
    surfaceContainerHigh = Color(0xFFEDE8DE),
    surfaceContainerHighest = Color(0xFFE7E1D5),
)

private val LocalGlassColors = staticCompositionLocalOf { DarkGlass }

val MaterialTheme.glass: GlassColors
    @Composable
    @ReadOnlyComposable
    get() = LocalGlassColors.current

/** Luxury light/dark theme. Follows the system setting; no dynamic color so the brand palette stays intact. */
@Composable
fun SecureDialerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val scheme = if (darkTheme) DarkColors else LightColors
    CompositionLocalProvider(
        LocalGlassColors provides if (darkTheme) DarkGlass else LightGlass,
        // Without this, Text outside a Surface/Scaffold defaults to BLACK: invisible on the dark backdrop.
        LocalContentColor provides scheme.onBackground,
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}