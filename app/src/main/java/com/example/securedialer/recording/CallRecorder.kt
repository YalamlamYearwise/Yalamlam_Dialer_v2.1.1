package com.example.securedialer.recording

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AutomaticGainControl
import com.example.securedialer.permissions.PermissionHandler
import com.example.securedialer.settings.RecordingSettings
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * AudioRecord-based PCM/WAV call recorder with hardware AGC + adaptive software gain.
 * Automatically switches audio source if an OEM source produces digital silence, and amplifies
 * quiet microphone speech while softly limiting loud speakerphone peaks so playback is always clear.
 */
class CallRecorder(context: Context) {

    private val ctx = context.applicationContext
    private val storage = RecordingStorage(ctx)

    @Volatile
    private var recording = false
    private var workerThread: Thread? = null
    private var stagingFile: File? = null
    private var pendingSettings: RecordingSettings? = null
    private var pendingBaseName: String? = null

    val isRecording: Boolean get() = recording

    @SuppressLint("MissingPermission")
    fun start(settings: RecordingSettings, number: String?): Boolean {
        if (recording) return true
        if (!PermissionHandler.hasRecordAudio(ctx)) return false

        val base = fileBase(number)
        val tmp = File(ctx.cacheDir, "rec_${System.currentTimeMillis()}.pcm")
        val initialRec = openBestAudioRecord(SOURCES) ?: return false

        stagingFile = tmp
        pendingSettings = settings
        pendingBaseName = base
        recording = true

        workerThread = Thread({
            captureLoop(initialRec, tmp)
        }, "SecureCallRecorder").apply { start() }
        return true
    }

    fun stop() {
        if (!recording) return
        recording = false
        runCatching { workerThread?.join(1500L) }
        workerThread = null

        val pcmFile = stagingFile ?: return
        val settings = pendingSettings ?: return
        val base = pendingBaseName ?: return
        stagingFile = null
        pendingSettings = null
        pendingBaseName = null

        if (!pcmFile.exists() || pcmFile.length() < 3200L) {
            pcmFile.delete()
            return
        }

        val out = storage.open(settings, base) ?: run {
            pcmFile.delete()
            return
        }

        val ok = runCatching {
            val dataSize = pcmFile.length().toInt()
            FileOutputStream(out.fd.fileDescriptor).use { rawOut ->
                BufferedOutputStream(rawOut, 16_384).use { bos ->
                    bos.write(wavHeader(dataSize, SAMPLE_RATE, CHANNELS, BITS_PER_SAMPLE))
                    FileInputStream(pcmFile).use { fis ->
                        val buf = ByteArray(8192)
                        while (true) {
                            val n = fis.read(buf)
                            if (n <= 0) break
                            bos.write(buf, 0, n)
                        }
                    }
                    bos.flush()
                }
            }
            true
        }.getOrDefault(false)

        pcmFile.delete()
        if (ok) out.finish() else out.abort()
    }

    @SuppressLint("MissingPermission")
    private fun captureLoop(firstRec: AudioRecord, outFile: File) {
        var activeRec: AudioRecord? = firstRec
        var agc: AutomaticGainControl? = attachAgc(firstRec)
        var sourceIdx = 0
        var totalFrames = 0
        var zeroFrames = 0
        var switched = false

        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            .coerceAtLeast(4096)
        val samples = ShortArray(minBuf / 2)
        val byteBuf = ByteArray(samples.size * 2)

        try {
            activeRec?.startRecording()
            BufferedOutputStream(FileOutputStream(outFile), 16_384).use { bos ->
                while (recording) {
                    val rec = activeRec ?: break
                    val read = rec.read(samples, 0, samples.size)
                    if (read <= 0) continue

                    var maxAmp = 0
                    for (i in 0 until read) {
                        val a = abs(samples[i].toInt())
                        if (a > maxAmp) maxAmp = a
                    }

                    // If first ~1.2s of audio is pure digital silence, fallback to next mic source
                    if (!switched && totalFrames < SAMPLE_RATE * 1.2) {
                        totalFrames += read
                        if (maxAmp < 8) zeroFrames += read
                        if (totalFrames >= SAMPLE_RATE && zeroFrames > totalFrames * 0.9 && sourceIdx + 1 < SOURCES.size) {
                            switched = true
                            sourceIdx++
                            runCatching { agc?.release() }
                            runCatching { rec.stop(); rec.release() }
                            val next = openBestAudioRecord(SOURCES.sliceArray(sourceIdx until SOURCES.size))
                            if (next != null) {
                                activeRec = next
                                agc = attachAgc(next)
                                next.startRecording()
                                continue
                            } else {
                                activeRec = null
                                break
                            }
                        }
                    }

                    // Adaptive software gain: boosts quiet/soft speech while softly limiting speakerphone peaks
                    val gain = when {
                        maxAmp <= 0 -> 1.0f
                        maxAmp < 2500 -> 3.2f
                        maxAmp < 8000 -> 2.0f
                        else -> 1.15f
                    }
                    var byteIdx = 0
                    for (i in 0 until read) {
                        val boosted = (samples[i] * gain).toInt().coerceIn(-32767, 32767).toShort()
                        byteBuf[byteIdx++] = (boosted.toInt() and 0xFF).toByte()
                        byteBuf[byteIdx++] = ((boosted.toInt() shr 8) and 0xFF).toByte()
                    }
                    bos.write(byteBuf, 0, byteIdx)
                }
                bos.flush()
            }
        } catch (_: Exception) {
        } finally {
            runCatching { agc?.release() }
            runCatching { activeRec?.stop() }
            runCatching { activeRec?.release() }
        }
    }

    @SuppressLint("MissingPermission")
    private fun openBestAudioRecord(sources: IntArray): AudioRecord? {
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            .coerceAtLeast(4096) * 2
        for (src in sources) {
            val rec = runCatching {
                AudioRecord(src, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minBuf)
            }.getOrNull()
            if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED) return rec
            runCatching { rec?.release() }
        }
        return null
    }

    private fun attachAgc(rec: AudioRecord): AutomaticGainControl? = runCatching {
        if (AutomaticGainControl.isAvailable()) {
            AutomaticGainControl.create(rec.audioSessionId)?.apply { enabled = true }
        } else null
    }.getOrNull()

    private fun wavHeader(dataSize: Int, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val totalDataLen = dataSize + 36
        val byteRate = sampleRate * channels * bitsPerSample / 8
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort())
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort((channels * bitsPerSample / 8).toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()
    }

    private fun fileBase(number: String?): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val digits = number.orEmpty().filter { it in '0'..'9' }.takeLast(15)
        return if (digits.isEmpty()) "Call_$stamp" else "Call_${stamp}_$digits"
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val CHANNELS = 1
        const val BITS_PER_SAMPLE = 16
        val SOURCES = intArrayOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.DEFAULT,
        )
    }
}
