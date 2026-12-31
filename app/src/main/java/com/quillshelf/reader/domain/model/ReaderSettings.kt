package com.quillshelf.reader.domain.model

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class LibraryLayoutMode {
    GRID,
    LIST
}

enum class ReaderFontFamily {
    SERIF,
    SANS_SERIF,
    MONOSPACE
}

enum class ReaderOrientation(val label: String, val shortLabel: String) {
    AUTO("Auto", "Auto"),
    PORTRAIT("Portrait", "Portrait"),
    LANDSCAPE_LEFT("Landscape Left", "Left"),
    LANDSCAPE_RIGHT("Landscape Right", "Right")
}

enum class AccentPreset(
    val lightHex: Long,
    val darkHex: Long,
    val label: String
) {
    OCEAN(0xFF1D3557, 0xFF8AB4F8, "Deep Navy"),
    SAGE(0xFF2D6A4F, 0xFF8FBFA3, "Sage"),
    TERRACOTTA(0xFFB54B24, 0xFFF2A65A, "Terracotta"),
    AMBER(0xFFB45309, 0xFFFBBF24, "Amber"),
    PLUM(0xFF6B4C8A, 0xFFD4B5FF, "Plum"),
    CRIMSON(0xFF9B2226, 0xFFF28482, "Crimson"),
    TEAL(0xFF0F766E, 0xFF5EEAD4, "Teal"),
    INDIGO(0xFF3730A3, 0xFFA5B4FC, "Indigo"),
    ROSE(0xFF9D174D, 0xFFF9A8D4, "Rose"),
    SLATE(0xFF4A5568, 0xFFB8C4D4, "Slate")
}

enum class BackupFrequency(val hours: Long, val label: String) {
    DAILY(24L, "Daily"),
    EVERY_3_DAYS(72L, "Every 3 days"),
    WEEKLY(168L, "Weekly")
}

data class ReaderSettings(
    val fontSizeSp: Float = 17f,
    val reflowEnabled: Boolean = true,
    val docxReflowEnabled: Boolean = false,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.SERIF,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentPreset: AccentPreset = AccentPreset.OCEAN,
    val libraryLayoutMode: LibraryLayoutMode = LibraryLayoutMode.GRID,
    val autoStartScan: Boolean = true,
    val scanHiddenFiles: Boolean = false,
    val scanExclusions: Set<String> = emptySet(),
    val autoBackupEnabled: Boolean = true,
    val backupFolderUri: String? = null,
    val backupFrequency: BackupFrequency = BackupFrequency.DAILY,
    val readBookOnStart: Boolean = false,
    val defaultFlipAnimation: Boolean = true,
    val defaultVolumeButtonsFlip: Boolean = false,
    val defaultVerticalFlip: Boolean = false,
    val tapToTurnPages: Boolean = true,
    val defaultProgressIndicatorMode: ProgressIndicatorMode = ProgressIndicatorMode.LINE,
    val translatorBaseUrl: String = "https://translate.google.com/?sl=auto&tl=en&text=",
    val useExternalDictionaryApp: Boolean = false,
    val fullScreenReading: Boolean = false,
    val readerOrientation: ReaderOrientation = ReaderOrientation.AUTO,
    val multiDocumentMode: Boolean = false,
    val screenOnExtraMinutes: Int = 10,
    val interfaceLanguage: String = "system",
    val ttsVoiceId: String = "piper_en_us_amy",
    val ttsSpeed: Float = 1.0f,
    val ttsPitch: Float = 1.0f,
    val ttsSleepTimerMinutes: Int = 0,
    val ttsAutoTurnPages: Boolean = true,
    val ttsHighlightSentence: Boolean = true,
    val ttsSystemEnginePackage: String = "",
    val ttsFilterSymbolsEnabled: Boolean = true,
    val ttsCustomFilterRules: String = "",
    val ttsHighlightColorHex: Long = 0L,
    val ttsLanguageVoiceMap: String = ""
)

data class DailyReadingPoint(
    val epochDay: Long,
    val dayLabel: String,
    val minutes: Int,
    val isToday: Boolean
)

data class ReadingStats(
    val streakDays: Int = 0,
    val weeklyReadingMinutes: Int = 0,
    val dailyReadingMinutes: Int = 0,
    val dailyHistory: List<DailyReadingPoint> = emptyList()
)
