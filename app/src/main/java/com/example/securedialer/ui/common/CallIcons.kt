package com.example.securedialer.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
fun BlockGlyph(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.13f
        val r = size.minDimension * 0.36f
        drawCircle(color, radius = r, style = Stroke(stroke))
        val d = r * 0.707f
        drawLine(color, Offset(center.x - d, center.y - d), Offset(center.x + d, center.y + d), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
fun PauseGlyph(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val barW = size.width * 0.20f
        val barH = size.height * 0.60f
        val top = (size.height - barH) / 2f
        val gap = size.width * 0.18f
        val startX = (size.width - (barW * 2 + gap)) / 2f
        val cr = CornerRadius(barW * 0.3f)
        drawRoundRect(color, Offset(startX, top), Size(barW, barH), cr)
        drawRoundRect(color, Offset(startX + barW + gap, top), Size(barW, barH), cr)
    }
}

@Composable
fun StopGlyph(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val s = size.minDimension * 0.56f
        val off = (size.minDimension - s) / 2f
        drawRoundRect(color, Offset(off, off), Size(s, s), CornerRadius(s * 0.18f))
    }
}

@Composable
fun MicGlyph(muted: Boolean = false, modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.10f
        val w = size.width
        val h = size.height
        val capW = w * 0.30f
        val capH = h * 0.44f
        drawRoundRect(
            color = color,
            topLeft = Offset((w - capW) / 2f, h * 0.14f),
            size = Size(capW, capH),
            cornerRadius = CornerRadius(capW / 2f),
            style = Stroke(stroke),
        )
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.25f, h * 0.34f),
            size = Size(w * 0.50f, h * 0.36f),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
        drawLine(color, Offset(w * 0.5f, h * 0.70f), Offset(w * 0.5f, h * 0.86f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.34f, h * 0.86f), Offset(w * 0.66f, h * 0.86f), strokeWidth = stroke, cap = StrokeCap.Round)
        if (muted) {
            drawLine(color, Offset(w * 0.18f, h * 0.18f), Offset(w * 0.82f, h * 0.82f), strokeWidth = stroke * 1.15f, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun SpeakerGlyph(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.10f
        val w = size.width
        val h = size.height
        val cone = Path().apply {
            moveTo(w * 0.16f, h * 0.38f)
            lineTo(w * 0.34f, h * 0.38f)
            lineTo(w * 0.54f, h * 0.20f)
            lineTo(w * 0.54f, h * 0.80f)
            lineTo(w * 0.34f, h * 0.62f)
            lineTo(w * 0.16f, h * 0.62f)
            close()
        }
        drawPath(cone, color, style = Stroke(stroke, join = StrokeJoin.Round))
        drawArc(
            color, startAngle = -45f, sweepAngle = 90f, useCenter = false,
            topLeft = Offset(w * 0.54f, h * 0.32f), size = Size(w * 0.22f, h * 0.36f),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
        drawArc(
            color, startAngle = -45f, sweepAngle = 90f, useCenter = false,
            topLeft = Offset(w * 0.58f, h * 0.20f), size = Size(w * 0.32f, h * 0.60f),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun RecordWaveGlyph(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = size.minDimension * 0.10f
        val heights = floatArrayOf(0.26f, 0.48f, 0.72f, 0.48f, 0.26f)
        for (i in heights.indices) {
            val x = w * (0.18f + i * 0.16f)
            val bh = h * heights[i]
            drawLine(color, Offset(x, (h - bh) / 2f), Offset(x, (h + bh) / 2f), strokeWidth = sw, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun MessageGlyph(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.10f
        val w = size.width
        val h = size.height
        val bubble = Path().apply {
            moveTo(w * 0.16f, h * 0.20f)
            lineTo(w * 0.84f, h * 0.20f)
            lineTo(w * 0.84f, h * 0.68f)
            lineTo(w * 0.42f, h * 0.68f)
            lineTo(w * 0.22f, h * 0.84f)
            lineTo(w * 0.22f, h * 0.68f)
            lineTo(w * 0.16f, h * 0.68f)
            close()
        }
        drawPath(bubble, color, style = Stroke(stroke, join = StrokeJoin.Round))
    }
}

@Composable
fun CopyGlyph(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.10f
        val w = size.width
        val h = size.height
        drawRoundRect(
            color,
            topLeft = Offset(w * 0.30f, h * 0.16f),
            size = Size(w * 0.52f, h * 0.58f),
            cornerRadius = CornerRadius(w * 0.08f),
            style = Stroke(stroke),
        )
        val back = Path().apply {
            moveTo(w * 0.30f, h * 0.30f)
            lineTo(w * 0.18f, h * 0.30f)
            lineTo(w * 0.18f, h * 0.84f)
            lineTo(w * 0.66f, h * 0.84f)
            lineTo(w * 0.66f, h * 0.74f)
        }
        drawPath(back, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun QrGlyph(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val s = size.minDimension * 0.11f
        val box = w * 0.30f
        drawRect(color, Offset(w * 0.14f, h * 0.14f), Size(box, box), style = Stroke(s))
        drawRect(color, Offset(w * 0.56f, h * 0.14f), Size(box, box), style = Stroke(s))
        drawRect(color, Offset(w * 0.14f, h * 0.56f), Size(box, box), style = Stroke(s))
        drawRect(color, Offset(w * 0.56f, h * 0.56f), Size(w * 0.12f, h * 0.12f))
        drawRect(color, Offset(w * 0.72f, h * 0.72f), Size(w * 0.14f, h * 0.14f))
    }
}

@Composable
fun DragHandleGlyph(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = size.minDimension * 0.13f
        drawLine(color, Offset(w * 0.15f, h * 0.36f), Offset(w * 0.85f, h * 0.36f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.15f, h * 0.64f), Offset(w * 0.85f, h * 0.64f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}
