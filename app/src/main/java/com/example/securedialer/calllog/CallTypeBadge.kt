package com.example.securedialer.calllog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securedialer.ui.theme.glass

private val OutgoingTeal = Color(0xFF14A38B)

@Composable
fun CallTypeBadge(kind: CallKind, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val g = MaterialTheme.glass
    val cs = MaterialTheme.colorScheme
    val accent = when (kind) {
        CallKind.MISSED -> g.missed
        CallKind.INCOMING -> g.call
        CallKind.OUTGOING -> OutgoingTeal
        else -> cs.onSurfaceVariant
    }
    val solid = kind == CallKind.MISSED
    val bg = if (solid) accent else accent.copy(alpha = 0.16f)
    val fg = if (solid) Color.White else accent
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .semantics { contentDescription = "${kind.label} call" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * 0.5f)) {
            when (kind) {
                CallKind.INCOMING, CallKind.MISSED -> arrow(incoming = true, color = fg)
                CallKind.OUTGOING -> arrow(incoming = false, color = fg)
                CallKind.REJECTED, CallKind.BLOCKED -> cross(fg)
                else -> drawCircle(fg, radius = this.size.minDimension * 0.12f)
            }
        }
    }
}

/** Miniature SIM card icon with 1 or 2 inside (matching Image 1) or IP app tag pill. */
@Composable
fun CallSourceBadge(source: CallSource, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    when (source) {
        is CallSource.Sim -> {
            val digit = source.slot?.let { (it + 1).toString() } ?: "S"
            val fillColor = cs.onSurfaceVariant.copy(alpha = 0.22f)
            val textColor = cs.onSurfaceVariant
            Box(
                modifier
                    .size(width = 16.dp, height = 18.dp)
                    .semantics { contentDescription = source.tag },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .matchParentSize()
                        .drawWithCache {
                            val w = size.width
                            val h = size.height
                            val cut = w * 0.32f
                            val simShape = Path().apply {
                                moveTo(0f, 2f)
                                lineTo(w - cut, 0f)
                                lineTo(w, cut)
                                lineTo(w, h)
                                lineTo(0f, h)
                                close()
                            }
                            onDrawBehind { drawPath(simShape, fillColor) }
                        }
                )
                Text(
                    text = digit,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    lineHeight = 10.sp,
                )
            }
        }
        is CallSource.Ip -> {
            Text(
                source.tag,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = cs.onPrimaryContainer,
                modifier = modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(cs.primaryContainer)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}

private fun DrawScope.arrow(incoming: Boolean, color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.14f
    val tail = if (incoming) Offset(w * 0.85f, h * 0.15f) else Offset(w * 0.15f, h * 0.85f)
    val head = if (incoming) Offset(w * 0.15f, h * 0.85f) else Offset(w * 0.85f, h * 0.15f)
    val armA = if (incoming) Offset(w * 0.15f, h * 0.35f) else Offset(w * 0.85f, h * 0.65f)
    val armB = if (incoming) Offset(w * 0.65f, h * 0.85f) else Offset(w * 0.35f, h * 0.15f)
    drawLine(color, tail, head, strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(color, head, armA, strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(color, head, armB, strokeWidth = sw, cap = StrokeCap.Round)
}

private fun DrawScope.cross(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.14f
    drawLine(color, Offset(w * 0.2f, h * 0.2f), Offset(w * 0.8f, h * 0.8f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.8f, h * 0.2f), Offset(w * 0.2f, h * 0.8f), strokeWidth = sw, cap = StrokeCap.Round)
}
