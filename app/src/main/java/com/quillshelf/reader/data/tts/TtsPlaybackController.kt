package com.quillshelf.reader.data.tts

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.core.content.ContextCompat
import com.k2fsa.sherpa.onnx.GeneratedAudio
import com.quillshelf.reader.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TtsPlaybackController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val engine: KokoroSherpaEngine,
    private val downloadManager: TtsModelDownloadManager,
    private val audioCache: TtsAudioCache,
    private val audioPlayerPool: TtsAudioPlayerPool,
    @ApplicationScope private val applicationScope: CoroutineScope
) {

    private val _state = MutableStateFlow(TtsPlaybackState())
    val state: StateFlow<TtsPlaybackState> = _state.asStateFlow()

    private val _currentSentence = MutableStateFlow<TtsSentence?>(null)
    val currentSentence: StateFlow<TtsSentence?> = _currentSentence.asStateFlow()

    private val _previewingVoiceId = MutableStateFlow<String?>(null)
    val previewingVoiceId: StateFlow<String?> = _previewingVoiceId.asStateFlow()

    private val audioManager by lazy {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    @Volatile
    private var pausedByTransientAudioFocus = false
    @Volatile
    private var filterSymbolsEnabled = true
    @Volatile
    private var customFilterRules = ""

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                pausedByTransientAudioFocus = false
                if (_previewingVoiceId.value != null) {
                    stopPreview()
                } else if (_state.value.isPlaying) {
                    pause()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (_previewingVoiceId.value != null) {
                    stopPreview()
                } else if (_state.value.isPlaying) {
                    pausedByTransientAudioFocus = true
                    pause()
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (pausedByTransientAudioFocus) {
                    pausedByTransientAudioFocus = false
                    if (_state.value.isPaused && queue.isNotEmpty()) {
                        resume()
                    }
                }
            }
        }
    }

    private val audioFocusRequest: AudioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()
    }

    private fun requestAudioFocus(): Boolean {
        return runCatching {
            audioManager.requestAudioFocus(audioFocusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }.getOrDefault(true)
    }

    private fun abandonAudioFocus() {
        runCatching {
            audioManager.abandonAudioFocusRequest(audioFocusRequest)
        }
    }

    @Volatile
    private var queue: List<TtsSentence> = emptyList()

    private var playbackJob: Job? = null
    private val playbackMutex = Mutex()
    private var previewJob: Job? = null
    private var sleepTimerJob: Job? = null

    fun startReading(
        bookId: String,
        bookTitle: String,
        coverPath: String?,
        sentences: List<TtsSentence>,
        startIndex: Int = 0,
        voiceId: String? = null,
        speed: Float? = null,
        pitch: Float? = null,
        systemEnginePackage: String? = null,
        filterSymbols: Boolean? = null,
        customRules: String? = null
    ) {
        if (sentences.isEmpty()) {
            _state.update {
                it.copy(errorMessage = "No readable text found on this page.")
            }
            return
        }

        if (filterSymbols != null) filterSymbolsEnabled = filterSymbols
        if (customRules != null) customFilterRules = customRules

        cancelPlaybackLoop()
        previewJob?.cancel()
        _previewingVoiceId.value = null
        pausedByTransientAudioFocus = false
        queue = sentences

        val clampedIndex = startIndex.coerceIn(0, sentences.lastIndex)
        val requestedVoiceId = voiceId ?: _state.value.voiceId
        val resolvedVoice = resolveAvailableVoice(requestedVoiceId)
        val resolvedSpeed = (speed ?: _state.value.speed).coerceIn(MIN_SPEED, MAX_SPEED)
        val resolvedPitch = (pitch ?: _state.value.pitch).coerceIn(0.7f, 1.3f)
        val resolvedEngine = systemEnginePackage?.takeIf { it.isNotBlank() }

        if (!requestAudioFocus()) {
            _state.update {
                it.copy(errorMessage = "Audio focus unavailable right now.")
            }
            return
        }

        _currentSentence.value = sentences[clampedIndex]
        _state.update {
            it.copy(
                bookId = bookId,
                bookTitle = bookTitle,
                coverPath = coverPath,
                voiceId = resolvedVoice.id,
                voiceLabel = resolvedVoice.label,
                speed = resolvedSpeed,
                pitch = resolvedPitch,
                activeEnginePackage = resolvedEngine,
                isPlaying = true,
                isPaused = false,
                isSynthesizing = false,
                currentSentence = clampedIndex,
                totalSentences = sentences.size,
                isVisible = true,
                errorMessage = null
            )
        }

        ensureServiceStarted()
        launchPlaybackLoop(clampedIndex)
    }

    fun play() {
        resume()
    }

    fun resume() {
        val snapshot = _state.value
        if (queue.isEmpty()) return
        if (snapshot.isPlaying && !snapshot.isPaused) return

        val resumeIndex = snapshot.currentSentence.coerceIn(0, queue.lastIndex)
        previewJob?.cancel()
        _previewingVoiceId.value = null
        if (!requestAudioFocus()) {
            _state.update {
                it.copy(errorMessage = "Audio focus unavailable right now.")
            }
            return
        }
        _currentSentence.value = queue[resumeIndex]
        _state.update {
            it.copy(
                isPlaying = true,
                isPaused = false,
                isVisible = true,
                errorMessage = null
            )
        }
        ensureServiceStarted()
        launchPlaybackLoop(resumeIndex)
    }

    fun pause() {
        if (!_state.value.isPlaying && _state.value.isPaused) return
        cancelPlaybackLoop()
        abandonAudioFocus()
        _state.update {
            it.copy(
                isPlaying = false,
                isPaused = true,
                isSynthesizing = false
            )
        }
    }

    fun togglePlayPause() {
        if (_state.value.isPlaying) {
            pause()
        } else {
            resume()
        }
    }

    fun next() {
        if (queue.isEmpty()) return
        val nextIndex = (_state.value.currentSentence + 1).coerceAtMost(queue.lastIndex)
        jumpToIndex(nextIndex)
    }

    fun previous() {
        if (queue.isEmpty()) return
        val prevIndex = (_state.value.currentSentence - 1).coerceAtLeast(0)
        jumpToIndex(prevIndex)
    }

    fun seekToSentence(index: Int) {
        if (queue.isEmpty()) return
        jumpToIndex(index.coerceIn(0, queue.lastIndex))
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(MIN_SPEED, MAX_SPEED)
        _state.update { it.copy(speed = clamped) }
        val activeVoice = TtsVoiceCatalog.findVoice(_state.value.voiceId)
        if (activeVoice?.engineType == TtsEngineType.PIPER) {
            audioPlayerPool.updateActiveParams(clamped, _state.value.pitch)
        } else if (_state.value.isPlaying && queue.isNotEmpty()) {
            val currentIdx = _state.value.currentSentence.coerceIn(0, queue.lastIndex)
            cancelPlaybackLoop()
            launchPlaybackLoop(currentIdx)
        }
    }

    fun setPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.7f, 1.3f)
        _state.update { it.copy(pitch = clamped) }
        val activeVoice = TtsVoiceCatalog.findVoice(_state.value.voiceId)
        if (activeVoice?.engineType == TtsEngineType.PIPER) {
            audioPlayerPool.updateActiveParams(_state.value.speed, clamped)
        }
    }

    fun setStopAtChapterEnd(enabled: Boolean) {
        if (enabled) {
            sleepTimerJob?.cancel()
            sleepTimerJob = null
        }
        _state.update {
            it.copy(
                stopAtChapterEnd = enabled,
                sleepTimerRemainingSec = if (enabled) 0 else it.sleepTimerRemainingSec
            )
        }
    }

    fun setSystemEngine(packageName: String?) {
        _state.update { it.copy(activeEnginePackage = packageName?.takeIf { p -> p.isNotBlank() }) }
    }

    fun updateFilterConfig(enabled: Boolean, customRules: String) {
        filterSymbolsEnabled = enabled
        customFilterRules = customRules
    }

    fun getInstalledSystemEngines(): List<InstalledTtsEngine> {
        return engine.discoverSystemEngines()
    }

    fun setVoice(voiceId: String) {
        val voice = TtsVoiceCatalog.findVoice(voiceId) ?: return
        if (!downloadManager.isVoiceAvailable(voice.id)) {
            _state.update {
                it.copy(errorMessage = "Please download '${voice.label}' first.")
            }
            return
        }
        if (_previewingVoiceId.value != null) {
            stopPreview()
        }
        _state.update {
            it.copy(
                voiceId = voice.id,
                voiceLabel = voice.label,
                errorMessage = null
            )
        }
        if (_state.value.isPlaying && queue.isNotEmpty()) {
            val currentIdx = _state.value.currentSentence.coerceIn(0, queue.lastIndex)
            cancelPlaybackLoop()
            launchPlaybackLoop(currentIdx)
        }
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = 0) }
            return
        }

        val totalSeconds = minutes * 60
        _state.update { it.copy(sleepTimerRemainingSec = totalSeconds) }
        sleepTimerJob = applicationScope.launch {
            var remaining = totalSeconds
            while (remaining > 0 && isActive) {
                delay(1_000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            if (remaining <= 0 && isActive) {
                pause()
                _state.update { it.copy(sleepTimerRemainingSec = 0) }
            }
        }
    }

    fun previewVoice(voiceId: String, speed: Float = 1.0f) {
        val voice = TtsVoiceCatalog.findVoice(voiceId) ?: return
        if (!downloadManager.isVoiceAvailable(voice.id)) {
            _state.update {
                it.copy(errorMessage = "Download this voice pack to preview it.")
            }
            return
        }
        cancelPlaybackLoop()
        previewJob?.cancel()
        _previewingVoiceId.value = voice.id
        if (!requestAudioFocus()) {
            _previewingVoiceId.value = null
            _state.update {
                it.copy(errorMessage = "Audio focus unavailable right now.")
            }
            return
        }
        _state.update {
            it.copy(
                isPlaying = false,
                isPaused = queue.isNotEmpty(),
                isSynthesizing = false,
                errorMessage = null
            )
        }
        previewJob = applicationScope.launch {
            try {
                val result = engine.previewVoice(
                    voiceId = voice.id,
                    speed = speed.coerceIn(MIN_SPEED, MAX_SPEED)
                )
                result.onFailure { error ->
                    _state.update {
                        it.copy(errorMessage = error.message ?: "Voice preview failed.")
                    }
                }
            } finally {
                if (_previewingVoiceId.value == voice.id) {
                    _previewingVoiceId.value = null
                }
                if (!_state.value.isPlaying) {
                    abandonAudioFocus()
                }
            }
        }
    }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        _previewingVoiceId.value = null
        if (!_state.value.isPlaying) {
            engine.stopPlayback()
            abandonAudioFocus()
        }
    }

    fun stop() {
        cancelPlaybackLoop()
        previewJob?.cancel()
        previewJob = null
        _previewingVoiceId.value = null
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        abandonAudioFocus()
        queue = emptyList()
        _currentSentence.value = null
        _state.update {
            it.copy(
                isPlaying = false,
                isPaused = false,
                isSynthesizing = false,
                currentSentence = 0,
                totalSentences = 0,
                sleepTimerRemainingSec = 0,
                isVisible = false,
                errorMessage = null
            )
        }
        stopServiceSafe()
        audioCache.clearAll()
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun reportError(message: String) {
        _state.update { it.copy(errorMessage = message) }
    }

    fun prewarmVoice(voiceId: String) {
        val voice = resolveAvailableVoice(voiceId)
        applicationScope.launch {
            engine.prewarm(voice)
        }
    }

    fun stopIfUsingPack(packId: String) {
        val activeVoice = TtsVoiceCatalog.findVoice(_state.value.voiceId)
        val previewVoice = _previewingVoiceId.value?.let { TtsVoiceCatalog.findVoice(it) }
        if (previewVoice?.packId == packId) {
            stopPreview()
        }
        if (activeVoice?.packId == packId && (_state.value.isPlaying || _state.value.isVisible)) {
            stop()
        }
        engine.unloadPack(packId)
    }

    private fun jumpToIndex(targetIndex: Int) {
        val currentQueue = queue
        if (currentQueue.isEmpty() || targetIndex !in currentQueue.indices) return
        val wasPlaying = _state.value.isPlaying
        cancelPlaybackLoop()
        _currentSentence.value = currentQueue[targetIndex]
        _state.update {
            it.copy(
                currentSentence = targetIndex,
                errorMessage = null
            )
        }
        if (wasPlaying) {
            _state.update { it.copy(isPlaying = true, isPaused = false) }
            launchPlaybackLoop(targetIndex)
        }
    }

    private fun launchPlaybackLoop(startIndex: Int) {
        val previousJob = playbackJob
        previousJob?.cancel()
        engine.stopPlayback()
        audioPlayerPool.stop()
        val currentQueue = queue
        if (currentQueue.isEmpty() || startIndex !in currentQueue.indices) return

        playbackJob = applicationScope.launch {
            previousJob?.cancelAndJoin()
            playbackMutex.withLock {
                if (!isActive) return@withLock
                var index = startIndex
                var prefetchedWav: Pair<String, Deferred<Result<File>>>? = null
                try {
                    while (index < currentQueue.size && isActive) {
                        val sentence = currentQueue[index]
                        _currentSentence.value = sentence
                        _state.update {
                            it.copy(
                                currentSentence = index,
                                totalSentences = currentQueue.size,
                                isPlaying = true,
                                isPaused = false
                            )
                        }

                        val filteredText = TtsTextFilter.filter(
                            rawText = sentence.text,
                            enabled = filterSymbolsEnabled,
                            customRules = customFilterRules
                        )
                        if (filteredText.isBlank() || filteredText.none { it.isLetterOrDigit() }) {
                            index++
                            continue
                        }

                        val voice = resolveAvailableVoice(_state.value.voiceId)
                        val speed = _state.value.speed
                        val pitch = _state.value.pitch
                        val enginePkg = _state.value.activeEnginePackage
                        var failed: Throwable? = null

                        if (voice.engineType == TtsEngineType.PIPER) {
                            val chunks = engine.splitProgressiveChunks(filteredText)
                            for (chunkIdx in chunks.indices) {
                                if (!isActive) break
                                val chunkKey = "s${index}_c${chunkIdx}_${voice.id}"
                                val chunkText = chunks[chunkIdx]
                                val existingPrefetch = prefetchedWav?.takeIf { it.first == chunkKey }?.second
                                prefetchedWav = null
                                val wavResult = if (existingPrefetch != null) {
                                    _state.update { it.copy(isSynthesizing = !existingPrefetch.isCompleted) }
                                    existingPrefetch.await()
                                } else {
                                    _state.update { it.copy(isSynthesizing = true) }
                                    engine.synthesizeToWavFile(chunkText, voice, chunkKey)
                                }
                                _state.update { it.copy(isSynthesizing = false) }
                                if (!isActive) break

                                val wavFile = wavResult.getOrNull()
                                if (wavFile == null) {
                                    failed = wavResult.exceptionOrNull()
                                        ?: IllegalStateException("Speech synthesis failed.")
                                    break
                                }

                                // Determine next chunk (same sentence or start of next sentence) for prefetch + gapless preload.
                                val nextSpec: Pair<String, String>? = when {
                                    chunkIdx + 1 < chunks.size -> {
                                        "s${index}_c${chunkIdx + 1}_${voice.id}" to chunks[chunkIdx + 1]
                                    }
                                    index + 1 < currentQueue.size -> {
                                        val nextFiltered = TtsTextFilter.filter(
                                            currentQueue[index + 1].text,
                                            filterSymbolsEnabled,
                                            customFilterRules
                                        )
                                        val nextFirst = engine.splitProgressiveChunks(nextFiltered).firstOrNull()
                                        if (!nextFirst.isNullOrBlank()) {
                                            "s${index + 1}_c0_${voice.id}" to nextFirst
                                        } else null
                                    }
                                    else -> null
                                }

                                if (nextSpec != null && isActive) {
                                    val (nextKey, nextText) = nextSpec
                                    prefetchedWav = nextKey to async {
                                        val r = engine.synthesizeToWavFile(nextText, voice, nextKey)
                                        r.getOrNull()?.let { nextFile ->
                                            audioPlayerPool.preloadNext(nextKey, nextFile, _state.value.speed, _state.value.pitch)
                                        }
                                        r
                                    }
                                }

                                val playResult = audioPlayerPool.playFile(chunkKey, wavFile, _state.value.speed, _state.value.pitch)
                                val playErr = playResult.exceptionOrNull()
                                if (playErr != null && playErr !is CancellationException) {
                                    failed = playErr
                                    break
                                }
                                audioCache.evictExcept(setOfNotNull(chunkKey, nextSpec?.first))
                            }
                        } else {
                            val result = engine.speakDirect(
                                text = filteredText,
                                voice = voice,
                                speed = speed,
                                pitch = pitch,
                                enginePackage = enginePkg
                            )
                            failed = result.exceptionOrNull()
                        }

                        if (!isActive) break

                        if (failed != null && failed !is CancellationException) {
                            _state.update {
                                it.copy(
                                    isPlaying = false,
                                    isPaused = true,
                                    isSynthesizing = false,
                                    errorMessage = failed.message ?: "Speech synthesis failed."
                                )
                            }
                            return@launch
                        }

                        val nextIndex = index + 1
                        if (_state.value.stopAtChapterEnd &&
                            nextIndex < currentQueue.size &&
                            currentQueue[nextIndex].chapterIndex != sentence.chapterIndex
                        ) {
                            abandonAudioFocus()
                            _state.update {
                                it.copy(
                                    isPlaying = false,
                                    isPaused = true,
                                    isSynthesizing = false,
                                    stopAtChapterEnd = false,
                                    currentSentence = nextIndex
                                )
                            }
                            return@launch
                        }

                        index = nextIndex
                    }

                    if (isActive && index >= currentQueue.size) {
                        abandonAudioFocus()
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                isPaused = false,
                                isSynthesizing = false,
                                currentSentence = currentQueue.lastIndex.coerceAtLeast(0)
                            )
                        }
                    }
                } catch (_: CancellationException) {
                    // Cooperative pause/stop/skip
                } finally {
                    prefetchedWav?.second?.cancel()
                    _state.update { it.copy(isSynthesizing = false) }
                }
            }
        }
    }

    private fun cancelPlaybackLoop() {
        playbackJob?.cancel()
        audioPlayerPool.stop()
        engine.stopPlayback()
    }

    private fun resolveAvailableVoice(requestedVoiceId: String): TtsVoice {
        val requested = TtsVoiceCatalog.findVoice(requestedVoiceId)
        if (requested != null && downloadManager.isVoiceAvailable(requested.id)) {
            return requested
        }
        return TtsVoiceCatalog.defaultVoiceOrSystem(downloadManager::isVoiceAvailable)
    }

    private fun ensureServiceStarted() {
        runCatching {
            val intent = Intent(context, TtsPlaybackService::class.java).apply {
                action = TtsPlaybackService.ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }

    private fun stopServiceSafe() {
        runCatching {
            context.stopService(Intent(context, TtsPlaybackService::class.java))
        }
    }

    companion object {
        const val MIN_SPEED = 0.75f
        const val MAX_SPEED = 2.0f
    }
}
