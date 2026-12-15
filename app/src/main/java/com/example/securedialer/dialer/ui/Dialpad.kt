package com.example.securedialer.dialer.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securedialer.ui.theme.glassSurface

private val ROWS = listOf("123", "456", "789", "*0#")
private val LETTERS = mapOf(
    '1' to "VM",
    '2' to "ABC", '3' to "DEF", '4' to "GHI", '5' to "JKL",
    '6' to "MNO", '7' to "PQRS", '8' to "TUV", '9' to "WXYZ", '0' to "+",
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Dialpad(
    onKey: (Char) -> Unit,
    onLongPressKey: ((Char) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ROWS.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { key ->
                    val longPressAction: (() -> Unit)? = when {
                        onLongPressKey != null && (key == '0' || key in '1'..'9') -> ({ onLongPressKey(key) })
                        key == '0' -> ({ onKey('+') })
                        else -> null
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(62.dp)
                            .glassSurface(shape, elevation = 0.dp)
                            .combinedClickable(
                                onClick = { onKey(key) },
                                onLongClick = longPressAction,
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            key.toString(),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Light,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        LETTERS[key]?.let {
                            Text(it, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
