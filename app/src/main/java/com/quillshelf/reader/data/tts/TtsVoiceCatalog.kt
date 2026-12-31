package com.quillshelf.reader.data.tts

object TtsVoiceCatalog {

    const val PIPER_US_AMY_PACK_ID = "piper_us_amy"
    const val PIPER_US_LESSAC_PACK_ID = "piper_us_lessac"
    const val PIPER_GB_CORI_PACK_ID = "piper_gb_cori"
    const val PIPER_GB_ALBA_PACK_ID = "piper_gb_alba"
    const val PIPER_US_RYAN_PACK_ID = "piper_us_ryan"
    const val PIPER_GB_ALAN_PACK_ID = "piper_gb_alan"
    const val SYSTEM_PACK_ID = "system"

    const val DEFAULT_PACK_ID = PIPER_US_AMY_PACK_ID
    const val DEFAULT_VOICE_ID = "piper_en_us_amy"
    const val SYSTEM_DEFAULT_VOICE_ID = "system_default"

    private const val PIPER_US_AMY_ARCHIVE_URL =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_US-amy-medium.tar.bz2"
    private const val PIPER_US_LESSAC_ARCHIVE_URL =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_US-lessac-medium.tar.bz2"
    private const val PIPER_GB_CORI_ARCHIVE_URL =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_GB-cori-medium.tar.bz2"
    private const val PIPER_GB_ALBA_ARCHIVE_URL =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_GB-alba-medium.tar.bz2"
    private const val PIPER_US_RYAN_ARCHIVE_URL =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_US-ryan-medium.tar.bz2"
    private const val PIPER_GB_ALAN_ARCHIVE_URL =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_GB-alan-medium.tar.bz2"

    val piperUsAmyVoice = TtsVoice(
        id = "piper_en_us_amy",
        packId = PIPER_US_AMY_PACK_ID,
        label = "Amy (US)",
        shortLabel = "Amy",
        locale = "en-US",
        accent = "US",
        gender = "Female",
        engineType = TtsEngineType.PIPER,
        speakerId = 0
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

    val piperGbCoriVoice = TtsVoice(
        id = "piper_en_gb_cori",
        packId = PIPER_GB_CORI_PACK_ID,
        label = "Cori (UK)",
        shortLabel = "Cori",
        locale = "en-GB",
        accent = "UK",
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

    val piperUsRyanVoice = TtsVoice(
        id = "piper_en_us_ryan",
        packId = PIPER_US_RYAN_PACK_ID,
        label = "Ryan (US)",
        shortLabel = "Ryan",
        locale = "en-US",
        accent = "US",
        gender = "Male",
        engineType = TtsEngineType.PIPER,
        speakerId = 0
    )

    val piperGbAlanVoice = TtsVoice(
        id = "piper_en_gb_alan",
        packId = PIPER_GB_ALAN_PACK_ID,
        label = "Alan (UK)",
        shortLabel = "Alan",
        locale = "en-GB",
        accent = "UK",
        gender = "Male",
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

    val piperUsAmyPack = TtsVoicePack(
        id = PIPER_US_AMY_PACK_ID,
        displayName = "English (US) · Amy",
        engineType = TtsEngineType.PIPER,
        archiveUrl = PIPER_US_AMY_ARCHIVE_URL,
        approxSizeBytes = 67_223_746L,
        archiveFileName = "vits-piper-en_US-amy-medium.tar.bz2",
        voices = listOf(piperUsAmyVoice),
        language = "en-US",
        description = "Warm, natural American female voice."
    )

    val piperUsLessacPack = TtsVoicePack(
        id = PIPER_US_LESSAC_PACK_ID,
        displayName = "English (US) · Lessac",
        engineType = TtsEngineType.PIPER,
        archiveUrl = PIPER_US_LESSAC_ARCHIVE_URL,
        approxSizeBytes = 67_230_653L,
        archiveFileName = "vits-piper-en_US-lessac-medium.tar.bz2",
        voices = listOf(piperUsLessacVoice),
        language = "en-US",
        description = "Crisp, clear American female audiobook narrator."
    )

    val piperGbCoriPack = TtsVoicePack(
        id = PIPER_GB_CORI_PACK_ID,
        displayName = "English (UK) · Cori",
        engineType = TtsEngineType.PIPER,
        archiveUrl = PIPER_GB_CORI_ARCHIVE_URL,
        approxSizeBytes = 67_257_412L,
        archiveFileName = "vits-piper-en_GB-cori-medium.tar.bz2",
        voices = listOf(piperGbCoriVoice),
        language = "en-GB",
        description = "Expressive British female neural voice."
    )

    val piperGbAlbaPack = TtsVoicePack(
        id = PIPER_GB_ALBA_PACK_ID,
        displayName = "English (UK) · Alba",
        engineType = TtsEngineType.PIPER,
        archiveUrl = PIPER_GB_ALBA_ARCHIVE_URL,
        approxSizeBytes = 67_212_349L,
        archiveFileName = "vits-piper-en_GB-alba-medium.tar.bz2",
        voices = listOf(piperGbAlbaVoice),
        language = "en-GB",
        description = "Clear British/Scottish female neural voice."
    )

    val piperUsRyanPack = TtsVoicePack(
        id = PIPER_US_RYAN_PACK_ID,
        displayName = "English (US) · Ryan",
        engineType = TtsEngineType.PIPER,
        archiveUrl = PIPER_US_RYAN_ARCHIVE_URL,
        approxSizeBytes = 67_213_100L,
        archiveFileName = "vits-piper-en_US-ryan-medium.tar.bz2",
        voices = listOf(piperUsRyanVoice),
        language = "en-US",
        description = "Smooth American male neural voice."
    )

    val piperGbAlanPack = TtsVoicePack(
        id = PIPER_GB_ALAN_PACK_ID,
        displayName = "English (UK) · Alan",
        engineType = TtsEngineType.PIPER,
        archiveUrl = PIPER_GB_ALAN_ARCHIVE_URL,
        approxSizeBytes = 67_220_121L,
        archiveFileName = "vits-piper-en_GB-alan-medium.tar.bz2",
        voices = listOf(piperGbAlanVoice),
        language = "en-GB",
        description = "Natural British male neural voice."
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
        description = "Built-in Android Text-to-Speech requiring no download."
    )

    val downloadablePacks: List<TtsVoicePack> = listOf(
        piperUsAmyPack,
        piperUsLessacPack,
        piperGbCoriPack,
        piperGbAlbaPack,
        piperUsRyanPack,
        piperGbAlanPack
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
