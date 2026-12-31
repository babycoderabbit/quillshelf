package com.quillshelf.reader.data.tts

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Manages temporary WAV audio files for buffered neural TTS playback.
 */
@Singleton
class TtsAudioCache @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val cacheDir: File by lazy {
        File(context.cacheDir, "tts_audio_cache").apply {
            if (!exists()) mkdirs()
        }
    }

    private fun sanitizeKey(key: String): String {
        return key.replace(Regex("""[^a-zA-Z0-9._-]"""), "_").take(80)
    }

    fun allocateFile(key: String): File {
        if (!cacheDir.exists()) cacheDir.mkdirs()
        return File(cacheDir, "${sanitizeKey(key)}.wav")
    }

    fun getFile(key: String): File? {
        val file = allocateFile(key)
        return file.takeIf { it.exists() && it.length() > WAV_HEADER_BYTES }
    }

    fun writePcm16Wav(key: String, samples: FloatArray, sampleRate: Int): File {
        val target = allocateFile(key)
        val temp = File(cacheDir, "${sanitizeKey(key)}.tmp")
        val dataSize = samples.size * 2
        val header = buildWavHeader(dataSize = dataSize, sampleRate = sampleRate, channels = 1, bitsPerSample = 16)

        val pcmBuffer = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in samples) {
            val clamped = sample.coerceIn(-1.0f, 1.0f)
            pcmBuffer.putShort((clamped * 32767.0f).roundToInt().toShort())
        }

        BufferedOutputStream(FileOutputStream(temp)).use { out ->
            out.write(header)
            out.write(pcmBuffer.array())
        }
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        return target
    }

    fun evictExcept(keepKeys: Set<String>) {
        val keepNames = keepKeys.mapTo(HashSet()) { "${sanitizeKey(it)}.wav" }
        runCatching {
            cacheDir.listFiles()?.forEach { file ->
                if (file.name !in keepNames) {
                    file.delete()
                }
            }
        }
    }

    fun clearAll() {
        runCatching {
            cacheDir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun buildWavHeader(
        dataSize: Int,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = channels * (bitsPerSample / 8)
        val buf = ByteBuffer.allocate(WAV_HEADER_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray(Charsets.US_ASCII))
        buf.putInt(36 + dataSize)
        buf.put("WAVE".toByteArray(Charsets.US_ASCII))
        buf.put("fmt ".toByteArray(Charsets.US_ASCII))
        buf.putInt(16)
        buf.putShort(1.toShort()) // PCM
        buf.putShort(channels.toShort())
        buf.putInt(sampleRate)
        buf.putInt(byteRate)
        buf.putShort(blockAlign.toShort())
        buf.putShort(bitsPerSample.toShort())
        buf.put("data".toByteArray(Charsets.US_ASCII))
        buf.putInt(dataSize)
        return buf.array()
    }

    companion object {
        private const val WAV_HEADER_BYTES = 44
    }
}
