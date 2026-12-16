package com.quillshelf.reader.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quillshelf.reader.ui.theme.LocalGlassColors

/**
 * Ambient tonal backdrop so frosted Liquid Glass panels visibly catch light and depth
 * while preserving the exact light (#F9F9FE) and dark (#121317) base surface.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glassColors = LocalGlassColors.current
    val primaryGlow = glassColors.primaryAccent.copy(alpha = if (glassColors.isDark) 0.28f else 0.22f)
    val secondaryGlow = glassColors.secondaryTint.copy(alpha = if (glassColors.isDark) 0.24f else 0.20f)
    val violetGlow = Color(0xFF7B68EE).copy(alpha = if (glassColors.isDark) 0.18f else 0.14f)
    val warmGlow = Color(0xFFE09F67).copy(alpha = if (glassColors.isDark) 0.14f else 0.12f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glassColors.background)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow, Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.10f),
                        radius = size.maxDimension * 0.58f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(violetGlow, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.22f),
                        radius = size.maxDimension * 0.48f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryGlow, Color.Transparent),
                        center = Offset(size.width * 0.82f, size.height * 0.78f),
                        radius = size.maxDimension * 0.55f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(warmGlow, Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.65f),
                        radius = size.maxDimension * 0.44f
                    )
                )
            },
        content = content
    )
}

/**
 * Liquid Glass container inspired by Apple iOS 26/27:
 * - On Android 12+ (API 31+): frosted blurred & graphicsLayer-clipped backdrop layer.
 * - On Android 11 (API 30): simplified semi-transparent fallback without blur.
 * - Specular gradient rim (brighter top/bottom catchlight) + 1px white inner-edge highlight
 *   at ~20% opacity along its top edge + soft ambient shadow.
 */
@Composable
fun LiquidGlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tintAlpha: Float = 0.68f,
    blurRadius: Dp = 22.dp,
    shadowElevation: Dp = 10.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val glassColors = LocalGlassColors.current
    val clampedAlpha = tintAlpha.coerceIn(0.60f, 0.75f)
    val isApi31Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val panelBackgroundColor = if (isApi31Plus) {
        glassColors.glassTint.copy(alpha = clampedAlpha)
    } else {
        glassColors.glassTint.copy(alpha = (clampedAlpha + 0.17f).coerceAtMost(0.92f))
    }

    val specularRimBrush = if (glassColors.isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.06f),
                Color.White.copy(alpha = 0.18f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.75f),
                Color.White.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.55f)
            )
        )
    }

    val shadowColor = Color.Black.copy(alpha = if (glassColors.isDark) 0.45f else 0.10f)

    Box(
        modifier = modifier
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(shape)
            .drawWithContent {
                drawContent()
                // 1px white inner-edge highlight at ~20% opacity along the top edge
                drawLine(
                    color = Color.White.copy(alpha = 0.20f),
                    start = Offset(0f, 0.5f),
                    end = Offset(size.width, 0.5f),
                    strokeWidth = 1f
                )
            }
            .border(width = 0.85.dp, brush = specularRimBrush, shape = shape)
    ) {
        val backdropModifier = Modifier
            .matchParentSize()
            .graphicsLayer {
                this.shape = shape
                this.clip = true
            }
            .let { base ->
                if (isApi31Plus) {
                    base.blur(blurRadius)
                } else {
                    base
                }
            }
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        panelBackgroundColor,
                        panelBackgroundColor.copy(alpha = (panelBackgroundColor.alpha - 0.05f).coerceAtLeast(0.55f))
                    )
                )
            )

        Box(modifier = backdropModifier)

        Box(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

/**
 * Circular Liquid Glass orb button (used for iOS 26/27 detached Search orb & circular Close 'X').
 */
@Composable
fun LiquidGlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    tint: Color? = null
) {
    val glassColors = LocalGlassColors.current
    LiquidGlassPanel(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        tintAlpha = 0.72f,
        blurRadius = 24.dp,
        shadowElevation = 10.dp,
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint ?: glassColors.textPrimary,
                modifier = Modifier.size(size * 0.45f)
            )
        }
    }
}

/**
 * Capsule Liquid Glass search field matching the iOS 26/27 44dp Search Bar accessory.
 */
@Composable
fun LiquidGlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    placeholder: String = "Search books, authors, formats...",
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    LiquidGlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp),
        shape = CircleShape,
        tintAlpha = 0.72f,
        blurRadius = 22.dp,
        shadowElevation = 6.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = glassColors.textSecondary,
                modifier = Modifier.size(19.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = glassColors.textPrimary,
                        fontSize = MaterialTheme.typography.bodyMedium.fontSize
                    ),
                    cursorBrush = SolidColor(glassColors.primaryAccent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            IconButton(
                onClick = {
                    if (query.isNotEmpty()) onQueryChange("") else onClose()
                },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear or close search",
                    tint = glassColors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Capsule Liquid Glass segmented control with a frosted inner selection pill.
 */
@Composable
fun <T> LiquidGlassSegmentedControl(
    options: List<T>,
    selectedOption: T,
    labelProvider: (T) -> String,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val activePillColor = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.78f)
    }

    LiquidGlassPanel(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        tintAlpha = 0.64f,
        blurRadius = 18.dp,
        shadowElevation = 2.dp,
        contentPadding = PaddingValues(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { option ->
                val isSelected = option == selectedOption
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (isSelected) activePillColor else Color.Transparent)
                        .clickable { onOptionSelected(option) }
                        .padding(vertical = 8.dp, horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelProvider(option),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) glassColors.primaryAccent else glassColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

fun Modifier.readingBackdropBlur(
    enabled: Boolean,
    blurRadius: Dp = 16.dp
): Modifier {
    return if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.blur(blurRadius)
    } else {
        this
    }
}

@Composable
fun ComingSoonBadge(
    text: String,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(glassColors.secondaryTint.copy(alpha = 0.16f))
            .border(
                width = 0.5.dp,
                color = glassColors.secondaryTint.copy(alpha = 0.4f),
                shape = RoundedCornerShape(999.dp)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = glassColors.secondaryTint
        )
    }
}
