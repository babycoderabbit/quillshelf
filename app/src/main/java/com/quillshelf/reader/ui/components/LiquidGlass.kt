package com.quillshelf.reader.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quillshelf.reader.ui.theme.LocalGlassColors

/**
 * Liquid Glass container inspired by iOS 26/27:
 * - On Android 12+ (API 31+): renders a frosted blurred & graphicsLayer-clipped backdrop layer.
 * - On Android 11 (API 30): falls back to a simplified semi-transparent surface without blur.
 * - Always draws a 1px white inner-edge highlight at 20% opacity along its top edge.
 */
@Composable
fun LiquidGlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tintAlpha: Float = 0.68f,
    blurRadius: Dp = 20.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val glassColors = LocalGlassColors.current
    val clampedAlpha = tintAlpha.coerceIn(0.60f, 0.75f)
    val isApi31Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val panelBackgroundColor = if (isApi31Plus) {
        glassColors.glassTint.copy(alpha = clampedAlpha)
    } else {
        // API 30 fallback: slightly higher opacity semi-transparent tint without real blur
        glassColors.glassTint.copy(alpha = (clampedAlpha + 0.17f).coerceAtMost(0.92f))
    }

    val subtleBorderColor = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.White.copy(alpha = 0.45f)
    }

    Box(
        modifier = modifier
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
            .border(width = 0.5.dp, color = subtleBorderColor, shape = shape)
    ) {
        // Backdrop frosted layer separated from foreground content so text remains sharp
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
