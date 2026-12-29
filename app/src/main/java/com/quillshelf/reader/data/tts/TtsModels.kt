package com.quillshelf.reader.data.tts

enum class TtsEngineType {
    KOKORO,
    PIPER,
    SYSTEM
}

data class TtsVoice(
    val id: String,
    val packId: String,
    val label: String,
    val shortLabel: String,
    val locale: String,
    val accent: String,
    val gender: String,
    val engineType: TtsEngineType,
    val speakerId: Int = 0,
    val previewText: String = "Welcome to Quillshelf. Enjoy your audiobook offline."
)

data class TtsVoicePack(
    val id: String,
    val displayName: String,
    val engineType: TtsEngineType,
    val archiveUrl: String,
    val approxSizeBytes: Long,
    val archiveFileName: String,
    val voices: List<TtsVoice>,
    val language: String,
    val description: String
)

sealed interface TtsModelDownloadState {
    data object Idle : TtsModelDownloadState

    data class Downloading(
        val progress: Float,
        val bytesDownloaded: Long,
        val totalBytes: Long
    ) : TtsModelDownloadState

    data object Extracting : TtsModelDownloadState

    data object Downloaded : TtsModelDownloadState

    data class Error(val message: String) : TtsModelDownloadState
}

data class TtsSentence(
    val index: Int,
    val text: String,
    val blockIndex: Int,
    val startCharInBlock: Int,
    val endCharInBlock: Int,
    val pdfPageIndex: Int? = null
)

data class TtsPlaybackState(
    val bookId: String? = null,
    val bookTitle: String = "",
    val coverPath: String? = null,
    val voiceId: String = TtsVoiceCatalog.DEFAULT_VOICE_ID,
    val voiceLabel: String = "Bella (US)",
    val speed: Float = 1.0f,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val isSynthesizing: Boolean = false,
    val currentSentence: Int = 0,
    val totalSentences: Int = 0,
    val sleepTimerRemainingSec: Int = 0,
    val isVisible: Boolean = false,
    val errorMessage: String? = null
)
