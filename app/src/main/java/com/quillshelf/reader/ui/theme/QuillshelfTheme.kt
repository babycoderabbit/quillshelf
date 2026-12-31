package com.quillshelf.reader.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsControllerCompat
import com.quillshelf.reader.domain.model.AccentPreset
import com.quillshelf.reader.domain.model.ThemeMode

@Immutable
data class QuillshelfGlassColors(
    val background: Color,
    val glassTint: Color,
    val primaryAccent: Color,
    val secondaryTint: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val isDark: Boolean,
    val subtleSurface: Color = if (isDark) DarkSubtle else LightSubtle,
    val divider: Color = if (isDark) DarkDivider else LightDivider,
    val streak: Color = if (isDark) DarkSecondaryTint else LightSecondaryTint
)

val LocalGlassColors = staticCompositionLocalOf {
    QuillshelfGlassColors(
        background = LightBackground,
        glassTint = LightGlassTint,
        primaryAccent = LightPrimaryAccent,
        secondaryTint = LightSecondaryTint,
        textPrimary = LightText,
        textSecondary = LightTextSecondary,
        isDark = false,
        subtleSurface = LightSubtle,
        divider = LightDivider,
        streak = LightSecondaryTint
    )
}

val LocalWindowWidthSizeClass = staticCompositionLocalOf {
    WindowWidthSizeClass.Compact
}

val LocalExtraBottomBarPadding = compositionLocalOf { 0.dp }

private val QuillshelfTypography = Typography().let { base ->
    base.copy(
        labelSmall = base.labelSmall.copy(
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium
        ),
        labelMedium = base.labelMedium.copy(
            fontSize = 12.sp,
            lineHeight = 16.sp
        ),
        bodySmall = base.bodySmall.copy(
            fontSize = 12.sp,
            lineHeight = 16.sp
        ),
        bodyMedium = base.bodyMedium.copy(
            fontSize = 14.sp,
            lineHeight = 20.sp
        ),
        titleSmall = base.titleSmall.copy(
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold
        ),
        titleMedium = base.titleMedium.copy(
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.SemiBold
        ),
        titleLarge = base.titleLarge.copy(
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Bold
        )
    )
}

@Composable
fun QuillshelfTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentPreset: AccentPreset = AccentPreset.OCEAN,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val primaryAccent = if (accentPreset == AccentPreset.OCEAN) {
        if (isDark) DarkPrimaryAccent else LightPrimaryAccent
    } else {
        Color(if (isDark) accentPreset.darkHex else accentPreset.lightHex)
    }

    val glassColors = if (isDark) {
        QuillshelfGlassColors(
            background = DarkBackground,
            glassTint = DarkGlassTint,
            primaryAccent = primaryAccent,
            secondaryTint = DarkSecondaryTint,
            textPrimary = DarkText,
            textSecondary = DarkTextSecondary,
            isDark = true,
            subtleSurface = DarkSubtle,
            divider = DarkDivider,
            streak = DarkSecondaryTint
        )
    } else {
        QuillshelfGlassColors(
            background = LightBackground,
            glassTint = LightGlassTint,
            primaryAccent = primaryAccent,
            secondaryTint = LightSecondaryTint,
            textPrimary = LightText,
            textSecondary = LightTextSecondary,
            isDark = false,
            subtleSurface = LightSubtle,
            divider = LightDivider,
            streak = LightSecondaryTint
        )
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = glassColors.primaryAccent,
            onPrimary = DarkBackground,
            secondary = glassColors.secondaryTint,
            onSecondary = DarkBackground,
            background = DarkBackground,
            onBackground = DarkText,
            surface = DarkGlassTint,
            onSurface = DarkText,
            surfaceVariant = DarkSubtle,
            onSurfaceVariant = DarkTextSecondary,
            outline = DarkDivider,
            outlineVariant = DarkDivider
        )
    } else {
        lightColorScheme(
            primary = glassColors.primaryAccent,
            onPrimary = Color.White,
            secondary = glassColors.secondaryTint,
            onSecondary = Color.White,
            background = LightBackground,
            onBackground = LightText,
            surface = LightGlassTint,
            onSurface = LightText,
            surfaceVariant = LightSubtle,
            onSurfaceVariant = LightTextSecondary,
            outline = LightDivider,
            outlineVariant = LightDivider
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowInsetsControllerCompat(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalGlassColors provides glassColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = QuillshelfTypography,
            content = content
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
