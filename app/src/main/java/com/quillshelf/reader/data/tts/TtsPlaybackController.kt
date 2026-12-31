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
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TtsPlaybackController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val engine: KokoroSherpaEngine,
    private val downloadManager: TtsModelDownloadManager,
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

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (_previewingVoiceId.value != null) {
                    stopPreview()
                } else if (_state.value.isPlaying) {
                    pause()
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
        speed: Float? = null
    ) {
        if (sentences.isEmpty()) {
            _state.update {
                it.copy(errorMessage = "No readable text found on this page.")
            }
            return
        }

        cancelPlaybackLoop()
        previewJob?.cancel()
        _previewingVoiceId.value = null
        queue = sentences

        val clampedIndex = startIndex.coerceIn(0, sentences.lastIndex)
        val requestedVoiceId = voiceId ?: _state.value.voiceId
        val resolvedVoice = resolveAvailableVoice(requestedVoiceId)
        val resolvedSpeed = (speed ?: _state.value.speed).coerceIn(MIN_SPEED, MAX_SPEED)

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
        if (_state.value.isPlaying && queue.isNotEmpty()) {
            val currentIdx = _state.value.currentSentence.coerceIn(0, queue.lastIndex)
            cancelPlaybackLoop()
            launchPlaybackLoop(currentIdx)
        }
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
        val currentQueue = queue
        if (currentQueue.isEmpty() || startIndex !in currentQueue.indices) return

        playbackJob = applicationScope.launch {
            previousJob?.cancelAndJoin()
            playbackMutex.withLock {
                if (!isActive) return@withLock
                var index = startIndex
                var prefetched: Pair<Int, Deferred<Result<GeneratedAudio>>>? = null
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

                        val voice = resolveAvailableVoice(_state.value.voiceId)
                        val speed = _state.value.speed
                        val result: Result<Unit> = if (voice.engineType == TtsEngineType.PIPER) {
                            val existingPrefetch = prefetched?.takeIf { it.first == index }?.second
                            prefetched = null
                            val audioResult = if (existingPrefetch != null) {
                                _state.update { it.copy(isSynthesizing = !existingPrefetch.isCompleted) }
                                existingPrefetch.await()
                            } else {
                                _state.update { it.copy(isSynthesizing = true) }
                                engine.synthesize(sentence.text, voice, speed)
                            }
                            _state.update { it.copy(isSynthesizing = false) }
                            if (!isActive) break

                            val audio = audioResult.getOrNull()
                            if (audio != null) {
                                if (index + 1 < currentQueue.size && isActive) {
                                    val nextSentence = currentQueue[index + 1]
                                    prefetched = (index + 1) to async {
                                        engine.synthesize(nextSentence.text, voice, speed)
                                    }
                                }
                                engine.playGeneratedAudio(audio)
                            } else {
                                Result.failure(
                                    audioResult.exceptionOrNull() ?: IllegalStateException("Speech synthesis failed.")
                                )
                            }
                        } else {
                            engine.speak(
                                text = sentence.text,
                                voice = voice,
                                speed = speed,
                                onSynthesizing = { synthesizing ->
                                    _state.update { it.copy(isSynthesizing = synthesizing) }
                                }
                            )
                        }

                        if (!isActive) break

                        val failed = result.exceptionOrNull()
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

                        index++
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
                    prefetched?.second?.cancel()
                    _state.update { it.copy(isSynthesizing = false) }
                }
            }
        }
    }

    private fun cancelPlaybackLoop() {
        playbackJob?.cancel()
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
