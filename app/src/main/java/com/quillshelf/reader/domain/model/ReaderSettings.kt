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

enum class AccentPreset(
    val lightHex: Long,
    val darkHex: Long,
    val label: String
) {
    OCEAN(0xFF30568B, 0xFFA7C8FF, "Quill Blue"),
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
    val libraryLayoutMode: LibraryLayoutMode = LibraryLayoutMode.GRID
)

data class ReadingStats(
    val streakDays: Int = 0,
    val weeklyReadingMinutes: Int = 0
)
