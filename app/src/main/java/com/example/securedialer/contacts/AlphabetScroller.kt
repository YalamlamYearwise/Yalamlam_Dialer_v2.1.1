package com.example.securedialer.contacts

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val ALPHABET: List<Char> = ('A'..'Z').toList() + '#'

/** Vertical A-Z index. Tap or drag; unavailable letters are dimmed. Reports every letter touched. */
@Composable
fun AlphabetScroller(
    available: Set<Char>,
    onLetter: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var heightPx by remember { mutableIntStateOf(0) }
    var active by remember { mutableStateOf<Char?>(null) }
    val latestOnLetter by rememberUpdatedState(onLetter)

    fun pick(y: Float) {
        if (heightPx <= 0) return
        val index = (y / heightPx * ALPHABET.size).toInt().coerceIn(0, ALPHABET.lastIndex)
        val letter = ALPHABET[index]
        active = letter
        latestOnLetter(letter)
    }

    Box(modifier) {
        Column(
            Modifier
                .fillMaxHeight()
                .width(24.dp)
                .onSizeChanged { heightPx = it.height }
                .pointerInput(Unit) {
                    detectTapGestures(onPress = { offset ->
                        pick(offset.y)
                        tryAwaitRelease()
                        active = null
                    })
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { pick(it.y) },
                        onDragEnd = { active = null },
                        onDragCancel = { active = null },
                        onVerticalDrag = { change, _ ->
                            pick(change.position.y)
                            change.consume()
                        },
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            ALPHABET.forEach { letter ->
                Text(
                    letter.toString(),
                    fontSize = 10.sp,
                    fontWeight = if (letter in available) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (letter in available) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.4f),
                )
            }
        }

        active?.let { letter ->
            Box(
                Modifier
                    .align(Alignment.Center)
                    .offset(x = (-64).dp)
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(letter.toString(), fontSize = 26.sp, color = cs.onPrimaryContainer)
            }
        }
    }
}
