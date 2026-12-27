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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.quillshelf.reader.ui.theme.LocalGlassColors

/**
 * Ambient tonal backdrop so frosted Liquid Glass panels visibly catch light and depth
 * while preserving the exact light (#FAF7F2) and dark (#111317) base surface.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glassColors = LocalGlassColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glassColors.background)
    ) {
        content()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(glassColors.background)
                .align(Alignment.TopCenter)
                .zIndex(10f)
        )
    }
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
    useFrostedGlass: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val glassColors = LocalGlassColors.current
    val isApi31Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val clampedAlpha = if (useFrostedGlass) {
        tintAlpha.coerceIn(0.76f, 0.94f)
    } else {
        1f
    }

    val panelBackgroundColor = if (!useFrostedGlass) {
        glassColors.glassTint
    } else if (isApi31Plus) {
        glassColors.glassTint.copy(alpha = clampedAlpha)
    } else {
        glassColors.glassTint.copy(alpha = (clampedAlpha + 0.10f).coerceAtMost(0.96f))
    }

    val specularRimBrush = if (useFrostedGlass) {
        if (glassColors.isDark) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.22f),
                    Color.White.copy(alpha = 0.06f),
                    Color.White.copy(alpha = 0.14f)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.10f),
                    Color.Black.copy(alpha = 0.05f),
                    Color.Black.copy(alpha = 0.08f)
                )
            )
        }
    } else {
        val subtleBorder = if (glassColors.isDark) {
            Color.White.copy(alpha = 0.09f)
        } else {
            Color.Black.copy(alpha = 0.07f)
        }
        SolidColor(subtleBorder)
    }

    val shadowColor = Color.Black.copy(alpha = if (glassColors.isDark) 0.40f else 0.08f)

    Box(
        modifier = modifier
            .shadow(
                elevation = if (useFrostedGlass) shadowElevation else shadowElevation.coerceAtMost(4.dp),
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(shape)
            .then(
                if (useFrostedGlass) {
                    val highlightColor = if (glassColors.isDark) {
                        Color.White.copy(alpha = 0.20f)
                    } else {
                        Color.Black.copy(alpha = 0.08f)
                    }
                    Modifier.drawWithContent {
                        drawContent()
                        val insetPx = 12.dp.toPx()
                        val strokePx = 1.dp.toPx()
                        val yPx = strokePx / 2f
                        drawLine(
                            color = highlightColor,
                            start = Offset(insetPx, yPx),
                            end = Offset((size.width - insetPx).coerceAtLeast(insetPx), yPx),
                            strokeWidth = strokePx
                        )
                    }
                } else {
                    Modifier
                }
            )
            .border(width = if (useFrostedGlass) 0.65.dp else 1.dp, brush = specularRimBrush, shape = shape)
    ) {
        val backdropModifier = Modifier
            .matchParentSize()
            .graphicsLayer {
                this.shape = shape
                this.clip = true
            }
            .background(
                color = panelBackgroundColor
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
    tint: Color? = null,
    tintAlpha: Float = 0.72f,
    useFrostedGlass: Boolean = false
) {
    val glassColors = LocalGlassColors.current
    LiquidGlassPanel(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        tintAlpha = tintAlpha,
        blurRadius = 24.dp,
        shadowElevation = 10.dp,
        useFrostedGlass = useFrostedGlass,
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
        useFrostedGlass = true,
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
                modifier = Modifier.size(44.dp)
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
    val troughColor = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }
    val troughBorderColor = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }
    val activePillColor = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.18f)
    } else {
        Color.White
    }
    val activePillBorderColor = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.20f)
    } else {
        Color.Black.copy(alpha = 0.12f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(troughColor)
            .border(width = 0.75.dp, color = troughBorderColor, shape = CircleShape)
            .padding(4.dp)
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
                        .then(
                            if (isSelected) {
                                Modifier
                                    .background(activePillColor)
                                    .border(
                                        width = 0.75.dp,
                                        color = activePillBorderColor,
                                        shape = CircleShape
                                    )
                            } else {
                                Modifier
                            }
                        )
                        .semantics {
                            role = Role.RadioButton
                            selected = isSelected
                        }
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
    val badgeColor = if (glassColors.isDark) glassColors.primaryAccent else Color(0xFF92400E)
    val bgAlpha = if (glassColors.isDark) 0.16f else 0.14f
    val borderAlpha = if (glassColors.isDark) 0.45f else 0.4f
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(badgeColor.copy(alpha = bgAlpha))
            .border(
                width = 0.5.dp,
                color = badgeColor.copy(alpha = borderAlpha),
                shape = RoundedCornerShape(999.dp)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = badgeColor
        )
    }
}
