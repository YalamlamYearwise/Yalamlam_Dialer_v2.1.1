package com.example.securedialer.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Zero-composed lightweight glass surface for lag-free 120fps scrolling. */
@Composable
fun Modifier.glassSurface(
    shape: Shape = RoundedCornerShape(24.dp),
    @Suppress("UNUSED_PARAMETER") elevation: Dp = 0.dp,
): Modifier {
    val g = MaterialTheme.glass
    val fillBrush = remember(g) { Brush.verticalGradient(listOf(g.fillTop, g.fillBottom)) }
    val borderBrush = remember(g) {
        Brush.verticalGradient(
            listOf(
                g.borderTop,
                g.borderTop.copy(alpha = 0.35f),
                g.borderBottom,
            )
        )
    }
    return this.clip(shape)
        .background(fillBrush)
        .border(0.85.dp, borderBrush, shape)
}

@Composable
fun GlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val g = MaterialTheme.glass
    Box(
        modifier = modifier
            .drawWithCache {
                val bgBrush = Brush.verticalGradient(listOf(g.backdropTop, g.backdropBottom))
                val radius = size.maxDimension * 0.62f
                val a = Offset(size.width * 0.9f, size.height * 0.08f)
                val b = Offset(size.width * 0.05f, size.height * 0.78f)
                val glowA = Brush.radialGradient(
                    listOf(g.glowPrimary, g.glowPrimary.copy(alpha = 0f)),
                    center = a,
                    radius = radius,
                )
                val glowB = Brush.radialGradient(
                    listOf(g.glowSecondary, g.glowSecondary.copy(alpha = 0f)),
                    center = b,
                    radius = radius,
                )
                onDrawBehind {
                    drawRect(bgBrush)
                    drawCircle(brush = glowA, radius = radius, center = a)
                    drawCircle(brush = glowB, radius = radius, center = b)
                }
            },
        content = content,
    )
}