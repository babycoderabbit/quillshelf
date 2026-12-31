package com.quillshelf.reader.data.tts

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import kotlinx.coroutines.CompletableDeferred
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Dual-MediaPlayer pool for gapless buffered TTS playback with
 * pitch-preserving speed and pitch adjustments via [PlaybackParams].
 */
@Singleton
class TtsAudioPlayerPool @Inject constructor() {

    private val lock = Any()
    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private var activePlayer: MediaPlayer? = null
    private var preloadedPlayer: MediaPlayer? = null
    private var preloadedKey: String? = null
    private var preloadedReady = false
    private var activeCompletion: CompletableDeferred<Unit>? = null

    /**
     * Preloads [file] on the idle player so the next [playFile] transition is gapless.
     */
    fun preloadNext(key: String, file: File, speed: Float, pitch: Float) {
        if (!file.exists() || file.length() <= 44L) return
        synchronized(lock) {
            if (preloadedKey == key && preloadedPlayer != null) return
            releasePreloadedLocked()
            val player = MediaPlayer()
            preloadedPlayer = player
            preloadedKey = key
            preloadedReady = false
            runCatching {
                player.setAudioAttributes(audioAttributes)
                player.setDataSource(file.absolutePath)
                player.setOnPreparedListener { mp ->
                    synchronized(lock) {
                        if (preloadedPlayer === mp) {
                            applyPlaybackParams(mp, speed, pitch)
                            preloadedReady = true
                        }
                    }
                }
                player.setOnErrorListener { mp, _, _ ->
                    synchronized(lock) {
                        if (preloadedPlayer === mp) {
                            releasePreloadedLocked()
                        }
                    }
                    true
                }
                player.prepareAsync()
            }.onFailure {
                releasePreloadedLocked()
            }
        }
    }

    /**
     * Plays [file] immediately (reusing the preloaded player if it matches [key])
     * and suspends until playback completes or [stop] is called.
     */
    suspend fun playFile(key: String, file: File, speed: Float, pitch: Float): Result<Unit> {
        val done = CompletableDeferred<Unit>()
        var reusePreloaded: MediaPlayer? = null
        var startImmediately = false

        synchronized(lock) {
            releaseActiveLocked()
            activeCompletion = done
            if (preloadedKey == key && preloadedPlayer != null) {
                reusePreloaded = preloadedPlayer
                startImmediately = preloadedReady
                preloadedPlayer = null
                preloadedKey = null
                preloadedReady = false
            }
        }

        val player = reusePreloaded ?: MediaPlayer()
        synchronized(lock) {
            activePlayer = player
        }

        try {
            player.setOnCompletionListener { mp ->
                val toComplete = synchronized(lock) {
                    if (activePlayer === mp) {
                        activePlayer = null
                        activeCompletion.also { activeCompletion = null }
                    } else null
                }
                runCatching { mp.release() }
                toComplete?.complete(Unit)
            }
            player.setOnErrorListener { mp, what, extra ->
                val toComplete = synchronized(lock) {
                    if (activePlayer === mp) {
                        activePlayer = null
                        activeCompletion.also { activeCompletion = null }
                    } else null
                }
                runCatching { mp.release() }
                toComplete?.completeExceptionally(
                    IllegalStateException("Audio playback error ($what/$extra)")
                )
                true
            }

            if (reusePreloaded != null) {
                if (startImmediately) {
                    applyPlaybackParams(player, speed, pitch)
                    player.start()
                } else {
                    player.setOnPreparedListener { mp ->
                        synchronized(lock) {
                            if (activePlayer !== mp) return@setOnPreparedListener
                        }
                        runCatching {
                            applyPlaybackParams(mp, speed, pitch)
                            mp.start()
                        }.onFailure { err ->
                            done.completeExceptionally(err)
                        }
                    }
                }
            } else {
                player.setAudioAttributes(audioAttributes)
                player.setDataSource(file.absolutePath)
                player.setOnPreparedListener { mp ->
                    synchronized(lock) {
                        if (activePlayer !== mp) return@setOnPreparedListener
                    }
                    runCatching {
                        applyPlaybackParams(mp, speed, pitch)
                        mp.start()
                    }.onFailure { err ->
                        done.completeExceptionally(err)
                    }
                }
                player.prepareAsync()
            }

            done.await()
            return Result.success(Unit)
        } catch (t: Throwable) {
            synchronized(lock) {
                if (activePlayer === player) {
                    activePlayer = null
                }
                if (activeCompletion === done) {
                    activeCompletion = null
                }
            }
            runCatching { player.release() }
            return Result.failure(t)
        }
    }

    fun updateActiveParams(speed: Float, pitch: Float) {
        synchronized(lock) {
            activePlayer?.let { applyPlaybackParams(it, speed, pitch) }
            if (preloadedReady) {
                preloadedPlayer?.let { applyPlaybackParams(it, speed, pitch) }
            }
        }
    }

    fun stop() {
        val toCancel = synchronized(lock) {
            releaseActiveLocked()
            releasePreloadedLocked()
            activeCompletion.also { activeCompletion = null }
        }
        toCancel?.cancel()
    }

    fun release() {
        stop()
    }

    private fun releaseActiveLocked() {
        val p = activePlayer
        activePlayer = null
        if (p != null) {
            runCatching {
                p.setOnCompletionListener(null)
                p.setOnErrorListener(null)
                p.setOnPreparedListener(null)
                if (p.isPlaying) p.stop()
                p.release()
            }
        }
    }

    private fun releasePreloadedLocked() {
        val p = preloadedPlayer
        preloadedPlayer = null
        preloadedKey = null
        preloadedReady = false
        if (p != null) {
            runCatching {
                p.setOnCompletionListener(null)
                p.setOnErrorListener(null)
                p.setOnPreparedListener(null)
                p.release()
            }
        }
    }

    private fun applyPlaybackParams(player: MediaPlayer, speed: Float, pitch: Float) {
        val safeSpeed = speed.coerceIn(0.5f, 3.0f)
        val safePitch = pitch.coerceIn(0.7f, 1.3f)
        if (safeSpeed == 1.0f && safePitch == 1.0f) return
        runCatching {
            player.playbackParams = PlaybackParams()
                .setSpeed(safeSpeed)
                .setPitch(safePitch)
        }
    }
}
