package com.quillshelf.reader.data.tts

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.k2fsa.sherpa.onnx.GeneratedAudio
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import com.quillshelf.reader.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

@Singleton
class KokoroSherpaEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadManager: TtsModelDownloadManager,
    private val audioCache: TtsAudioCache,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    private val engineLock = Any()
    private val audioTrackLock = Any()
    private var loadedEngineKey: String? = null
    private var offlineTts: OfflineTts? = null
    private val optimalThreads: Int = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)

    @Volatile
    private var activeAudioTrack: AudioTrack? = null

    @Volatile
    private var systemTts: TextToSpeech? = null
    @Volatile
    private var loadedSystemEnginePackage: String? = null
    private val systemTtsMutex = Mutex()
    private val systemTtsReady = AtomicBoolean(false)
    private val stopRequested = AtomicBoolean(false)

    fun discoverSystemEngines(): List<InstalledTtsEngine> {
        return runCatching {
            val pm = context.packageManager
            val defaultEngine = runCatching {
                android.provider.Settings.Secure.getString(
                    context.contentResolver,
                    android.provider.Settings.Secure.TTS_DEFAULT_SYNTH
                )
            }.getOrNull()
            val intent = Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE)
            val resolved = pm.queryIntentServices(intent, PackageManager.MATCH_DEFAULT_ONLY)
            resolved.mapNotNull { info ->
                val svc = info.serviceInfo ?: return@mapNotNull null
                val pkg = svc.packageName ?: return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                InstalledTtsEngine(
                    packageName = pkg,
                    label = label,
                    isDefault = pkg == defaultEngine
                )
            }.distinctBy { it.packageName }
                .sortedWith(compareByDescending<InstalledTtsEngine> { it.isDefault }.thenBy { it.label })
        }.getOrDefault(emptyList())
    }

    suspend fun synthesizeToWavFile(
        text: String,
        voice: TtsVoice,
        cacheKey: String
    ): Result<File> = withContext(ioDispatcher) {
        try {
            // Always generate Piper audio at natural 1.0x prosody; pitch-preserving speed is applied in TtsAudioPlayerPool.
            val audio = synthesizeWithSherpa(text, voice, speed = 1.0f)
            val wavFile = audioCache.writePcm16Wav(cacheKey, audio.samples, audio.sampleRate)
            Result.success(wavFile)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            handleNativeOrGenericError(t)
        }
    }

    suspend fun speakDirect(
        text: String,
        voice: TtsVoice,
        speed: Float,
        pitch: Float = 1.0f,
        enginePackage: String? = null
    ): Result<Unit> = withContext(ioDispatcher) {
        if (text.isBlank()) return@withContext Result.success(Unit)
        stopRequested.set(false)
        try {
            speakWithSystemTts(
                text = text,
                localeTag = voice.locale,
                speed = speed.coerceIn(0.5f, 3.0f),
                pitch = pitch.coerceIn(0.7f, 1.3f),
                enginePackage = enginePackage?.takeIf { it.isNotBlank() } ?: voice.systemEnginePackage
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            handleNativeOrGenericError(t)
        }
    }

    /**
     * Progressive chunking for fast neural TTS startup:
     * first chunk targets 40..55 chars (speaks in ~1-2s), subsequent chunks up to 100 chars.
     */
    fun splitProgressiveChunks(text: String): List<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.length <= 65) return listOf(trimmed)

        val chunks = mutableListOf<String>()
        var remaining = trimmed
        var isFirst = true
        while (remaining.isNotEmpty()) {
            val targetMax = if (isFirst) 55 else 100
            val minSplit = if (isFirst) 30 else 50
            if (remaining.length <= targetMax + (if (isFirst) 10 else 20)) {
                chunks.add(remaining)
                break
            }
            val window = remaining.substring(0, targetMax.coerceAtMost(remaining.length))
            val clauseIdx = listOf("; ", ": ", " — ", " – ", ", ", " - ", ". ", "? ", "! ")
                .map { delim -> window.lastIndexOf(delim).let { if (it >= minSplit) it + delim.length else -1 } }
                .maxOrNull() ?: -1
            val splitAt = if (clauseIdx >= minSplit) {
                clauseIdx
            } else {
                window.lastIndexOf(' ').takeIf { it >= minSplit } ?: targetMax.coerceAtMost(remaining.length)
            }
            val piece = remaining.substring(0, splitAt).trim()
            if (piece.isNotEmpty()) chunks.add(piece)
            remaining = remaining.substring(splitAt).trim()
            isFirst = false
        }
        return chunks
    }

    suspend fun prewarm(voice: TtsVoice) = withContext(ioDispatcher) {
        runCatching {
            if (voice.engineType == TtsEngineType.SYSTEM) {
                ensureSystemTtsInitialized(voice.locale)
            } else if (downloadManager.isPackDownloaded(voice.packId)) {
                synchronized(engineLock) {
                    ensureOfflineTtsLocked(voice)
                }
            }
        }
    }

    suspend fun synthesize(
        text: String,
        voice: TtsVoice,
        speed: Float
    ): Result<GeneratedAudio> = withContext(ioDispatcher) {
        try {
            val clampedSpeed = speed.coerceIn(0.5f, 2.5f)
            val audio = synthesizeWithSherpa(text, voice, clampedSpeed)
            Result.success(audio)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            handleNativeOrGenericError(t)
        }
    }

    suspend fun playGeneratedAudio(audio: GeneratedAudio): Result<Unit> = withContext(ioDispatcher) {
        stopRequested.set(false)
        try {
            if (!stopRequested.get()) {
                playPcm16(audio.samples, audio.sampleRate)
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            handleNativeOrGenericError(t)
        }
    }

    suspend fun speak(
        text: String,
        voice: TtsVoice,
        speed: Float,
        onSynthesizing: (Boolean) -> Unit = {}
    ): Result<Unit> = withContext(ioDispatcher) {
        if (text.isBlank()) return@withContext Result.success(Unit)
        stopRequested.set(false)
        val clampedSpeed = speed.coerceIn(0.5f, 2.5f)

        try {
            if (voice.engineType == TtsEngineType.SYSTEM) {
                onSynthesizing(false)
                speakWithSystemTts(text, voice.locale, clampedSpeed)
            } else {
                val chunks = splitIntoSpeakableChunks(text)
                if (chunks.isEmpty()) return@withContext Result.success(Unit)
                coroutineScope {
                    onSynthesizing(true)
                    var currentAudio = synthesizeWithSherpa(chunks[0], voice, clampedSpeed)
                    onSynthesizing(false)
                    coroutineContext.ensureActive()

                    for (i in chunks.indices) {
                        if (stopRequested.get()) break
                        val nextDeferred = if (i + 1 < chunks.size && !stopRequested.get()) {
                            async(ioDispatcher) {
                                synthesizeWithSherpa(chunks[i + 1], voice, clampedSpeed)
                            }
                        } else {
                            null
                        }
                        if (!stopRequested.get()) {
                            playPcm16(currentAudio.samples, currentAudio.sampleRate)
                        }
                        if (nextDeferred != null) {
                            if (stopRequested.get()) {
                                nextDeferred.cancel()
                                break
                            }
                            onSynthesizing(!nextDeferred.isCompleted)
                            currentAudio = nextDeferred.await()
                            onSynthesizing(false)
                            coroutineContext.ensureActive()
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            onSynthesizing(false)
            throw ce
        } catch (t: Throwable) {
            onSynthesizing(false)
            handleNativeOrGenericError(t)
        }
    }

    private fun <T> handleNativeOrGenericError(t: Throwable): Result<T> {
        return if (t is OutOfMemoryError || t is UnsatisfiedLinkError || t is LinkageError) {
            synchronized(engineLock) {
                releaseOfflineTtsLocked()
                loadedEngineKey = null
            }
            Result.failure(
                IllegalStateException(
                    "This voice ran out of memory or could not start on this device. Try Device System Voice in Voice Manager."
                )
            )
        } else if (stopRequested.get()) {
            Result.failure(CancellationException("Playback stopped"))
        } else {
            Result.failure(if (t is Exception) t else IllegalStateException(t.message ?: "Speech synthesis failed."))
        }
    }

    suspend fun previewVoice(
        voiceId: String,
        speed: Float = 1.0f
    ): Result<Unit> {
        val voice = TtsVoiceCatalog.findVoice(voiceId) ?: return Result.failure(
            IllegalArgumentException("Unknown voice: $voiceId")
        )
        stopPlayback()
        return speak(
            text = voice.previewText,
            voice = voice,
            speed = speed
        )
    }

    fun stopPlayback() {
        stopRequested.set(true)
        synchronized(audioTrackLock) {
            val track = activeAudioTrack
            if (track != null) {
                runCatching {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.pause()
                        track.flush()
                    }
                    track.stop()
                }
            }
        }
        runCatching {
            systemTts?.stop()
        }
    }

    fun unloadPack(packId: String) {
        val matchesLoaded = synchronized(engineLock) {
            val key = loadedEngineKey
            key == packId || (key != null && key.startsWith("$packId:"))
        }
        if (matchesLoaded) {
            stopPlayback()
            synchronized(engineLock) {
                releaseOfflineTtsLocked()
                loadedEngineKey = null
            }
        }
    }

    fun release() {
        stopPlayback()
        synchronized(engineLock) {
            releaseOfflineTtsLocked()
            loadedEngineKey = null
        }
        runCatching {
            systemTts?.shutdown()
        }
        systemTts = null
        systemTtsReady.set(false)
    }

    private fun synthesizeWithSherpa(
        text: String,
        voice: TtsVoice,
        speed: Float
    ): GeneratedAudio {
        synchronized(engineLock) {
            val tts = ensureOfflineTtsLocked(voice)
            return tts.generate(
                text = text,
                sid = voice.speakerId,
                speed = speed
            )
        }
    }

    private fun splitIntoSpeakableChunks(text: String, maxChunkChars: Int = 180): List<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.length <= maxChunkChars) return listOf(trimmed)

        val chunks = mutableListOf<String>()
        var remaining = trimmed
        while (remaining.length > maxChunkChars) {
            val window = remaining.substring(0, maxChunkChars)
            val clauseIdx = listOf("; ", ": ", " — ", " – ", ", ", " - ")
                .map { delim -> window.lastIndexOf(delim).let { if (it >= 50) it + delim.length else -1 } }
                .maxOrNull() ?: -1
            val splitAt = if (clauseIdx >= 50) {
                clauseIdx
            } else {
                window.lastIndexOf(' ').takeIf { it >= 40 } ?: maxChunkChars
            }
            val piece = remaining.substring(0, splitAt).trim()
            if (piece.isNotEmpty()) chunks.add(piece)
            remaining = remaining.substring(splitAt).trim()
        }
        if (remaining.isNotEmpty()) chunks.add(remaining)
        return chunks
    }

    private fun ensureOfflineTtsLocked(voice: TtsVoice): OfflineTts {
        val engineKey = voice.packId
        if (loadedEngineKey == engineKey && offlineTts != null) {
            return offlineTts!!
        }

        releaseOfflineTtsLocked()
        loadedEngineKey = null

        val packDir = downloadManager.getPackDir(voice.packId)
        if (!downloadManager.isPackDownloaded(voice.packId)) {
            throw IllegalStateException("Voice pack '${voice.packId}' is not downloaded.")
        }

        if (voice.engineType != TtsEngineType.PIPER) {
            error("System voice does not use OfflineTts.")
        }

        val config = buildVitsConfig(packDir)
        val instance = OfflineTts(assetManager = null, config = config)
        offlineTts = instance
        loadedEngineKey = engineKey
        return instance
    }

    private fun buildVitsConfig(packDir: File): OfflineTtsConfig {
        val modelFile = findModelOnnxFile(packDir)
            ?: throw IllegalStateException("Missing Piper .onnx model file.")
        val tokensFile = File(packDir, "tokens.txt")
        val dataDir = File(packDir, "espeak-ng-data")
        val lexiconFile = findLexiconFile(packDir)

        return OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = modelFile.absolutePath,
                    lexicon = lexiconFile?.absolutePath ?: "",
                    tokens = tokensFile.absolutePath,
                    dataDir = if (dataDir.exists()) dataDir.absolutePath else "",
                    lengthScale = 1.0f
                ),
                numThreads = optimalThreads,
                provider = "cpu"
            )
        )
    }

    private fun findModelOnnxFile(dir: File): File? {
        val onnxFiles = dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".onnx", ignoreCase = true) }
            .orEmpty()
        return onnxFiles.firstOrNull { !it.name.contains("int8", ignoreCase = true) }
            ?: onnxFiles.firstOrNull()
    }

    private fun findLexiconFile(dir: File): File? {
        val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
        return files.firstOrNull { it.name.equals("lexicon-us-en.txt", ignoreCase = true) }
            ?: files.firstOrNull { it.name.equals("lexicon.txt", ignoreCase = true) }
            ?: files.firstOrNull {
                it.name.startsWith("lexicon", ignoreCase = true) &&
                    it.name.endsWith(".txt", ignoreCase = true)
            }
    }

    private suspend fun playPcm16(samples: FloatArray, sampleRate: Int) {
        if (samples.isEmpty() || sampleRate <= 0) return

        val pcm16 = ShortArray(samples.size) { i ->
            val raw = samples[i]
            val clean = if (raw.isFinite()) raw.coerceIn(-0.98f, 0.98f) else 0f
            (clean * 32767f).toInt().toShort()
        }

        val minBufferBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val audioFormat = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(audioAttributes)
            .setAudioFormat(audioFormat)
            .setBufferSizeInBytes(minBufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        synchronized(audioTrackLock) {
            activeAudioTrack = track
        }
        try {
            track.play()
            val chunkSize = 2048
            var offset = 0
            while (offset < pcm16.size && !stopRequested.get()) {
                coroutineContext.ensureActive()
                val count = minOf(chunkSize, pcm16.size - offset)
                val written = track.write(
                    pcm16,
                    offset,
                    count,
                    AudioTrack.WRITE_BLOCKING
                )
                if (written < 0) break
                offset += written
            }
            if (!stopRequested.get()) {
                runCatching { track.stop() }
            }
        } finally {
            synchronized(audioTrackLock) {
                if (activeAudioTrack === track) {
                    activeAudioTrack = null
                }
            }
            runCatching { track.release() }
        }
    }

    private suspend fun ensureSystemTtsInitialized(
        localeTag: String,
        enginePackage: String? = null
    ): TextToSpeech =
        systemTtsMutex.withLock {
            val normalizedPkg = enginePackage?.takeIf { it.isNotBlank() }
            val existing = systemTts
            if (existing != null && systemTtsReady.get() && loadedSystemEnginePackage == normalizedPkg) {
                val locale = Locale.forLanguageTag(localeTag)
                runCatching { existing.language = locale }
                return@withLock existing
            }

            if (existing != null) {
                systemTts = null
                loadedSystemEnginePackage = null
                systemTtsReady.set(false)
                runCatching { existing.shutdown() }
            }

            val readyDeferred = CompletableDeferred<Boolean>()
            val initListener = TextToSpeech.OnInitListener { status ->
                if (status == TextToSpeech.SUCCESS) {
                    readyDeferred.complete(true)
                } else {
                    readyDeferred.completeExceptionally(
                        IllegalStateException("System Text-to-Speech failed to initialize (status=$status).")
                    )
                }
            }
            val instance = if (normalizedPkg != null) {
                TextToSpeech(context, initListener, normalizedPkg)
            } else {
                TextToSpeech(context, initListener)
            }
            try {
                readyDeferred.await()
                systemTts = instance
                loadedSystemEnginePackage = normalizedPkg
                systemTtsReady.set(true)
                runCatching { instance.language = Locale.forLanguageTag(localeTag) }
                instance
            } catch (t: Throwable) {
                systemTts = null
                loadedSystemEnginePackage = null
                systemTtsReady.set(false)
                runCatching { instance.shutdown() }
                throw t
            }
        }

    private suspend fun speakWithSystemTts(
        text: String,
        localeTag: String,
        speed: Float,
        pitch: Float = 1.0f,
        enginePackage: String? = null
    ) {
        val tts = ensureSystemTtsInitialized(localeTag, enginePackage)
        val utteranceId = UUID.randomUUID().toString()
        val done = CompletableDeferred<Unit>()

        tts.setSpeechRate(speed)
        tts.setPitch(pitch.coerceIn(0.7f, 1.3f))
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit

            override fun onDone(id: String?) {
                if (id == utteranceId) done.complete(Unit)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) done.complete(Unit)
            }

            override fun onError(id: String?, errorCode: Int) {
                if (id == utteranceId) done.complete(Unit)
            }

            override fun onStop(id: String?, interrupted: Boolean) {
                if (id == utteranceId) done.complete(Unit)
            }
        })

        val params = Bundle()
        val result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        if (result == TextToSpeech.ERROR) {
            throw IllegalStateException("System Text-to-Speech failed to speak utterance.")
        }
        done.await()
    }

    private fun releaseOfflineTtsLocked() {
        val current = offlineTts ?: return
        offlineTts = null
        runCatching { current.release() }
    }
}
