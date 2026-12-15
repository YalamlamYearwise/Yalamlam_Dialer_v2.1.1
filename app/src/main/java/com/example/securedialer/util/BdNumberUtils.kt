package com.example.securedialer.util

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object BdNumberUtils {

    private val STRIP = Regex("[\\s\\-().\\u00A0\\u200E\\u200F\\u202A-\\u202E]")

    private val RULES: List<Pair<String, String>> = listOf(
        // All 096 Bangladeshi IPTSP numbers simply display "IP"
        "096" to "IP",
        // Mobile Operators
        "017" to "Grameenphone",
        "013" to "Grameenphone",
        "018" to "Robi",
        "016" to "Cirkle",
        "019" to "Banglalink",
        "014" to "Banglalink",
        "015" to "Teletalk",
        // BTCL Landline
        "031" to "Chattogram (BTCL)",
        "041" to "Khulna (BTCL)",
        "051" to "Bogura (BTCL)",
        "061" to "Mymensingh (BTCL)",
        "071" to "Rajshahi (BTCL)",
        "081" to "Cumilla (BTCL)",
        "091" to "Sylhet (BTCL)",
        "02" to "Dhaka (BTCL)",
    ).sortedByDescending { it.first.length }

    fun formatDisplay(raw: String): String {
        val clean = raw.replace(STRIP, "")
        return when {
            clean.length == 11 && clean.startsWith("0") && clean.all { it in '0'..'9' } ->
                "${clean.substring(0, 5)} ${clean.substring(5, 8)} ${clean.substring(8, 11)}"
            clean.length == 14 && clean.startsWith("+880") && clean.drop(1).all { it in '0'..'9' } -> {
                val local = clean.substring(3)
                "+88 ${local.substring(0, 5)} ${local.substring(5, 8)} ${local.substring(8, 11)}"
            }
            else -> raw
        }
    }

    fun formatTyping(raw: String): String {
        if (raw.isEmpty() || '*' in raw || '#' in raw) return raw
        return when {
            raw.startsWith("0") && raw.all { it in '0'..'9' } && raw.length <= 11 -> {
                when {
                    raw.length <= 5 -> raw
                    raw.length <= 8 -> "${raw.substring(0, 5)} ${raw.substring(5)}"
                    else -> "${raw.substring(0, 5)} ${raw.substring(5, 8)} ${raw.substring(8)}"
                }
            }
            raw.startsWith("+880") && raw.drop(1).all { it in '0'..'9' } && raw.length <= 14 -> {
                val local = raw.substring(3)
                when {
                    local.length <= 5 -> "+88 $local"
                    local.length <= 8 -> "+88 ${local.substring(0, 5)} ${local.substring(5)}"
                    else -> "+88 ${local.substring(0, 5)} ${local.substring(5, 8)} ${local.substring(8)}"
                }
            }
            else -> raw
        }
    }

    fun identifyOperator(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val clean = raw.replace(STRIP, "")
        if ('*' in clean || '#' in clean) return null
        val local = when {
            clean.startsWith("+880") && clean.drop(1).all { it in '0'..'9' } -> "0" + clean.drop(4)
            clean.startsWith("00880") && clean.all { it in '0'..'9' } -> "0" + clean.drop(5)
            clean.startsWith("0") && clean.all { it in '0'..'9' } -> clean
            else -> return null
        }
        return RULES.firstOrNull { (prefix, _) -> local.startsWith(prefix) }?.second
    }
}

@Composable
fun OperatorBadge(
    number: String?,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 10.sp,
) {
    val label = remember(number) { BdNumberUtils.identifyOperator(number) } ?: return
    val cs = MaterialTheme.colorScheme
    Text(
        text = label,
        fontSize = fontSize,
        lineHeight = (fontSize.value + 2f).sp,
        fontWeight = FontWeight.Medium,
        color = cs.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .background(cs.surfaceVariant.copy(alpha = 0.65f), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}
