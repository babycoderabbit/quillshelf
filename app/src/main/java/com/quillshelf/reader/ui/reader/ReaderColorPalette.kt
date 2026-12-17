package com.quillshelf.reader.ui.reader

import androidx.compose.ui.graphics.Color
import com.quillshelf.reader.domain.model.ReaderColorMode
import com.quillshelf.reader.ui.theme.QuillshelfGlassColors

data class ReaderPageColors(
    val background: Color,
    val text: Color,
    val secondaryText: Color,
    val accent: Color
)

/**
 * Resolves the reading page's background and text colors for all 6 reader color modes.
 * Floating Liquid Glass headers, toolbars, and sheets continue using LocalGlassColors.
 */
fun resolveReaderPageColors(
    mode: ReaderColorMode,
    glassColors: QuillshelfGlassColors
): ReaderPageColors = when (mode) {
    ReaderColorMode.WHITE -> ReaderPageColors(
        background = Color(0xFFFFFFFF),
        text = Color(0xFF111317),
        secondaryText = Color(0xFF5A5F6A),
        accent = Color(0xFF30568B)
    )
    ReaderColorMode.BLACK -> ReaderPageColors(
        background = Color(0xFF000000),
        text = Color(0xFFF2F2F7),
        secondaryText = Color(0xFFA0A5B1),
        accent = Color(0xFFA7C8FF)
    )
    ReaderColorMode.SEPIA -> ReaderPageColors(
        background = Color(0xFFF4ECD8),
        text = Color(0xFF3B2F23),
        secondaryText = Color(0xFF6E5C49),
        accent = Color(0xFF8B5E30)
    )
    ReaderColorMode.GRAY_SOFT -> ReaderPageColors(
        background = Color(0xFF2B2D30),
        text = Color(0xFFD4D6DC),
        secondaryText = Color(0xFF9AA0AC),
        accent = Color(0xFFA7C8FF)
    )
    ReaderColorMode.HIGH_CONTRAST -> ReaderPageColors(
        background = Color(0xFF000000),
        text = Color(0xFFFFFFFF),
        secondaryText = Color(0xFFE5E5EA),
        accent = Color(0xFFFFD60A)
    )
    ReaderColorMode.FOLLOW_SYSTEM -> ReaderPageColors(
        background = glassColors.background,
        text = glassColors.textPrimary,
        secondaryText = glassColors.textSecondary,
        accent = glassColors.primaryAccent
    )
}
