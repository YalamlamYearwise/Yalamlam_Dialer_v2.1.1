package com.example.securedialer.contacts

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrCode {

    private const val BLACK = 0xFF000000.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val MAX_NUMBERS = 3

    fun escape(s: String): String = buildString(s.length) {
        for (ch in s) when (ch) {
            '\\' -> append("\\\\")
            ';' -> append("\\;")
            ',' -> append("\\,")
            '\n' -> append("\\n")
            '\r' -> {}
            else -> append(ch)
        }
    }

    private fun rfcPhoneType(label: String): String = when {
        label.contains("work", ignoreCase = true) && label.contains("fax", ignoreCase = true) -> "work,fax"
        label.contains("home", ignoreCase = true) && label.contains("fax", ignoreCase = true) -> "home,fax"
        label.contains("fax", ignoreCase = true) -> "fax"
        label.contains("work", ignoreCase = true) -> "work,voice"
        label.contains("home", ignoreCase = true) -> "home,voice"
        label.contains("pager", ignoreCase = true) -> "pager"
        else -> "cell"
    }

    private fun rfcEmailType(label: String): String = when {
        label.contains("work", ignoreCase = true) -> "work"
        label.contains("home", ignoreCase = true) -> "home"
        else -> "internet"
    }

    /** Builds an RFC 6350 (vCard 4.0) payload. */
    fun vCard4(
        fn: String,
        family: String = "",
        given: String = "",
        middle: String = "",
        prefix: String = "",
        suffix: String = "",
        phones: List<Pair<String, String>> = emptyList(),
        emails: List<Pair<String, String>> = emptyList(),
        org: String = "",
        title: String = "",
        address: String = "",
        url: String = "",
        note: String = "",
        birthday: String = "",
    ): String = buildString {
        val safeFn = fn.ifBlank { phones.firstOrNull()?.second.orEmpty() }.ifBlank { "Contact" }
        append("BEGIN:VCARD\r\n")
        append("VERSION:4.0\r\n")
        append("FN:").append(escape(safeFn)).append("\r\n")
        if (family.isNotBlank() || given.isNotBlank() || middle.isNotBlank() || prefix.isNotBlank() || suffix.isNotBlank()) {
            append("N:")
                .append(escape(family)).append(';')
                .append(escape(given)).append(';')
                .append(escape(middle)).append(';')
                .append(escape(prefix)).append(';')
                .append(escape(suffix)).append("\r\n")
        } else {
            append("N:;").append(escape(safeFn)).append(";;;\r\n")
        }
        if (org.isNotBlank()) append("ORG:").append(escape(org)).append("\r\n")
        if (title.isNotBlank()) append("TITLE:").append(escape(title)).append("\r\n")
        phones.forEach { (label, number) ->
            if (number.isNotBlank()) {
                append("TEL;TYPE=").append(rfcPhoneType(label)).append(':').append(number).append("\r\n")
            }
        }
        emails.forEach { (label, addr) ->
            if (addr.isNotBlank()) {
                append("EMAIL;TYPE=").append(rfcEmailType(label)).append(':').append(escape(addr)).append("\r\n")
            }
        }
        if (address.isNotBlank()) append("ADR;TYPE=home:;;").append(escape(address)).append(";;;;\r\n")
        if (url.isNotBlank()) append("URL:").append(escape(url)).append("\r\n")
        if (birthday.isNotBlank()) append("BDAY:").append(escape(birthday)).append("\r\n")
        if (note.isNotBlank()) append("NOTE:").append(escape(note)).append("\r\n")
        append("END:VCARD\r\n")
    }

    /** vCard 4.0 (RFC 6350) for a Contact. Numbers are strictly dialable ones. */
    fun vCard(contact: Contact): String = vCard4(
        fn = contact.name,
        phones = contact.phones.mapNotNull { p -> p.dialable?.let { p.label to it } }.take(MAX_NUMBERS),
        org = contact.organization,
        title = contact.title,
    )

    /** Black-on-white (scans reliably in dark mode too). Null if the content is too large to encode. */
    fun render(text: String, sizePx: Int = 720): Bitmap? = try {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2,
        )
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val w = matrix.width
        val h = matrix.height
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val offset = y * w
            for (x in 0 until w) pixels[offset + x] = if (matrix.get(x, y)) BLACK else WHITE
        }
        Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    } catch (e: WriterException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }
}