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
    OCEAN(0xFF1E3A5F, 0xFF8AB4F8, "Deep Navy"),
    SAGE(0xFF5B8A72, 0xFF8FBFA3, "Sage"),
    AMBER(0xFF8B5E30, 0xFFFFCA8A, "Amber"),
    PLUM(0xFF6B4C8A, 0xFFD4B5FF, "Plum"),
    SLATE(0xFF4A5568, 0xFFB8C4D4, "Slate")
}

data class ReaderSettings(
    val fontSizeSp: Float = 17f,
    val reflowEnabled: Boolean = true,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.SERIF,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentPreset: AccentPreset = AccentPreset.OCEAN,
    val libraryLayoutMode: LibraryLayoutMode = LibraryLayoutMode.GRID,
    val autoStartScan: Boolean = true,
    val scanHiddenFiles: Boolean = false,
    val scanExclusions: Set<String> = emptySet(),
    val autoBackupEnabled: Boolean = true,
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
    val interfaceLanguage: String = "system"
)

data class ReadingStats(
    val streakDays: Int = 0,
    val weeklyReadingMinutes: Int = 0,
    val dailyReadingMinutes: Int = 0
)
