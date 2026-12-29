package com.quillshelf.reader.data.tts

object TtsVoiceCatalog {

    const val KOKORO_PACK_ID = "kokoro_en"
    const val PIPER_US_LESSAC_PACK_ID = "piper_us_lessac"
    const val PIPER_GB_ALBA_PACK_ID = "piper_gb_alba"
    const val SYSTEM_PACK_ID = "system"

    const val DEFAULT_VOICE_ID = "kokoro_af_bella"
    const val SYSTEM_DEFAULT_VOICE_ID = "system_default"

    private const val KOKORO_ARCHIVE_URL =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-int8-en-v0_19.tar.bz2"
    private const val PIPER_US_LESSAC_ARCHIVE_URL =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_US-lessac-medium-int8.tar.bz2"
    private const val PIPER_GB_ALBA_ARCHIVE_URL =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_GB-alba-medium-int8.tar.bz2"

    val kokoroVoices: List<TtsVoice> = listOf(
        TtsVoice(
            id = "kokoro_af",
            packId = KOKORO_PACK_ID,
            label = "Default (US)",
            shortLabel = "Default",
            locale = "en-US",
            accent = "US",
            gender = "Female",
            engineType = TtsEngineType.KOKORO,
            speakerId = 0
        ),
        TtsVoice(
            id = "kokoro_af_bella",
            packId = KOKORO_PACK_ID,
            label = "Bella (US)",
            shortLabel = "Bella",
            locale = "en-US",
            accent = "US",
            gender = "Female",
            engineType = TtsEngineType.KOKORO,
            speakerId = 1
        ),
        TtsVoice(
            id = "kokoro_af_nicole",
            packId = KOKORO_PACK_ID,
            label = "Nicole (US)",
            shortLabel = "Nicole",
            locale = "en-US",
            accent = "US",
            gender = "Female",
            engineType = TtsEngineType.KOKORO,
            speakerId = 2
        ),
        TtsVoice(
            id = "kokoro_af_sarah",
            packId = KOKORO_PACK_ID,
            label = "Sarah (US)",
            shortLabel = "Sarah",
            locale = "en-US",
            accent = "US",
            gender = "Female",
            engineType = TtsEngineType.KOKORO,
            speakerId = 3
        ),
        TtsVoice(
            id = "kokoro_af_sky",
            packId = KOKORO_PACK_ID,
            label = "Sky (US)",
            shortLabel = "Sky",
            locale = "en-US",
            accent = "US",
            gender = "Female",
            engineType = TtsEngineType.KOKORO,
            speakerId = 4
        ),
        TtsVoice(
            id = "kokoro_am_adam",
            packId = KOKORO_PACK_ID,
            label = "Adam (US)",
            shortLabel = "Adam",
            locale = "en-US",
            accent = "US",
            gender = "Male",
            engineType = TtsEngineType.KOKORO,
            speakerId = 5
        ),
        TtsVoice(
            id = "kokoro_am_michael",
            packId = KOKORO_PACK_ID,
            label = "Michael (US)",
            shortLabel = "Michael",
            locale = "en-US",
            accent = "US",
            gender = "Male",
            engineType = TtsEngineType.KOKORO,
            speakerId = 6
        ),
        TtsVoice(
            id = "kokoro_bf_emma",
            packId = KOKORO_PACK_ID,
            label = "Emma (UK)",
            shortLabel = "Emma",
            locale = "en-GB",
            accent = "UK",
            gender = "Female",
            engineType = TtsEngineType.KOKORO,
            speakerId = 7
        ),
        TtsVoice(
            id = "kokoro_bf_isabella",
            packId = KOKORO_PACK_ID,
            label = "Isabella (UK)",
            shortLabel = "Isabella",
            locale = "en-GB",
            accent = "UK",
            gender = "Female",
            engineType = TtsEngineType.KOKORO,
            speakerId = 8
        ),
        TtsVoice(
            id = "kokoro_bm_george",
            packId = KOKORO_PACK_ID,
            label = "George (UK)",
            shortLabel = "George",
            locale = "en-GB",
            accent = "UK",
            gender = "Male",
            engineType = TtsEngineType.KOKORO,
            speakerId = 9
        ),
        TtsVoice(
            id = "kokoro_bm_lewis",
            packId = KOKORO_PACK_ID,
            label = "Lewis (UK)",
            shortLabel = "Lewis",
            locale = "en-GB",
            accent = "UK",
            gender = "Male",
            engineType = TtsEngineType.KOKORO,
            speakerId = 10
        )
    )

    val piperUsLessacVoice = TtsVoice(
        id = "piper_en_us_lessac",
        packId = PIPER_US_LESSAC_PACK_ID,
        label = "Lessac (US)",
        shortLabel = "Lessac",
        locale = "en-US",
        accent = "US",
        gender = "Female",
        engineType = TtsEngineType.PIPER,
        speakerId = 0
    )

    val piperGbAlbaVoice = TtsVoice(
        id = "piper_en_gb_alba",
        packId = PIPER_GB_ALBA_PACK_ID,
        label = "Alba (UK)",
        shortLabel = "Alba",
        locale = "en-GB",
        accent = "UK",
        gender = "Female",
        engineType = TtsEngineType.PIPER,
        speakerId = 0
    )

    val systemDefaultVoice = TtsVoice(
        id = SYSTEM_DEFAULT_VOICE_ID,
        packId = SYSTEM_PACK_ID,
        label = "Device Default",
        shortLabel = "System",
        locale = "en-US",
        accent = "Device",
        gender = "Neutral",
        engineType = TtsEngineType.SYSTEM,
        speakerId = 0
    )

    val kokoroPack = TtsVoicePack(
        id = KOKORO_PACK_ID,
        displayName = "Studio Audiobook Voices (Kokoro-82M)",
        engineType = TtsEngineType.KOKORO,
        archiveUrl = KOKORO_ARCHIVE_URL,
        approxSizeBytes = 103_284_736L, // ~98.5 MB
        archiveFileName = "kokoro-int8-en-v0_19.tar.bz2",
        voices = kokoroVoices,
        language = "en",
        description = "11 natural US and UK audiobook narrator voices powered by Kokoro-82M."
    )

    val piperUsLessacPack = TtsVoicePack(
        id = PIPER_US_LESSAC_PACK_ID,
        displayName = "English (US) Lessac",
        engineType = TtsEngineType.PIPER,
        archiveUrl = PIPER_US_LESSAC_ARCHIVE_URL,
        approxSizeBytes = 20_971_520L, // ~20 MB
        archiveFileName = "vits-piper-en_US-lessac-medium-int8.tar.bz2",
        voices = listOf(piperUsLessacVoice),
        language = "en-US",
        description = "Fast, lightweight offline US English neural voice."
    )

    val piperGbAlbaPack = TtsVoicePack(
        id = PIPER_GB_ALBA_PACK_ID,
        displayName = "English (UK) Alba",
        engineType = TtsEngineType.PIPER,
        archiveUrl = PIPER_GB_ALBA_ARCHIVE_URL,
        approxSizeBytes = 20_971_520L, // ~20 MB
        archiveFileName = "vits-piper-en_GB-alba-medium-int8.tar.bz2",
        voices = listOf(piperGbAlbaVoice),
        language = "en-GB",
        description = "Fast, lightweight offline UK English neural voice."
    )

    val systemPack = TtsVoicePack(
        id = SYSTEM_PACK_ID,
        displayName = "Device System Voice",
        engineType = TtsEngineType.SYSTEM,
        archiveUrl = "",
        approxSizeBytes = 0L,
        archiveFileName = "",
        voices = listOf(systemDefaultVoice),
        language = "system",
        description = "Built-in Android Text-to-Speech fallback requiring no download."
    )

    val downloadablePacks: List<TtsVoicePack> = listOf(
        kokoroPack,
        piperUsLessacPack,
        piperGbAlbaPack
    )

    val allPacks: List<TtsVoicePack> = downloadablePacks + systemPack

    val allVoices: List<TtsVoice> = allPacks.flatMap { it.voices }

    private val packsById: Map<String, TtsVoicePack> = allPacks.associateBy { it.id }
    private val voicesById: Map<String, TtsVoice> = allVoices.associateBy { it.id }

    fun findPack(packId: String): TtsVoicePack? = packsById[packId]

    fun findVoice(voiceId: String): TtsVoice? = voicesById[voiceId]

    fun packForVoice(voiceId: String): TtsVoicePack? {
        val voice = findVoice(voiceId) ?: return null
        return findPack(voice.packId)
    }

    fun defaultVoiceOrSystem(availableChecker: (String) -> Boolean): TtsVoice {
        if (availableChecker(DEFAULT_VOICE_ID)) return voicesById.getValue(DEFAULT_VOICE_ID)
        return allVoices.firstOrNull { it.engineType != TtsEngineType.SYSTEM && availableChecker(it.id) }
            ?: systemDefaultVoice
    }
}
