package com.quillshelf.reader.ui.reader

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.quillshelf.reader.domain.model.BookReaderSettings
import com.quillshelf.reader.domain.model.PageFlipStyle
import com.quillshelf.reader.domain.model.ProgressIndicatorMode
import com.quillshelf.reader.domain.model.ReaderColorMode
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.ReaderOrientation
import com.quillshelf.reader.domain.model.ReaderTextDirection
import com.quillshelf.reader.ui.components.LiquidGlassCircleButton
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.components.LiquidGlassSegmentedControl
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalGlassColors

/**
 * Dedicated per-book settings Liquid Glass bottom sheet.
 * Always keeps the app's Liquid Glass theme regardless of the active reader color mode.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookReaderSettingsSheet(
    visible: Boolean,
    bookTitle: String,
    settings: BookReaderSettings,
    onSelectColorMode: (ReaderColorMode) -> Unit,
    onSelectPageFlipStyle: (PageFlipStyle) -> Unit,
    onToggleVolumeButtonsFlip: (Boolean) -> Unit,
    onAdjustFontSize: (Float) -> Unit,
    onSelectFontFamily: (ReaderFontFamily) -> Unit,
    onSelectTextDirection: (ReaderTextDirection) -> Unit,
    onSelectPageMarginDp: (Int) -> Unit,
    onSelectProgressMode: (ProgressIndicatorMode) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isPdf: Boolean = false,
    isScannedPdf: Boolean = false,
    reflowEnabled: Boolean = true,
    onToggleReflow: (Boolean) -> Unit = {},
    isDocx: Boolean = false,
    docxReflowEnabled: Boolean = false,
    onToggleDocxReflow: (Boolean) -> Unit = {},
    tapToTurnPages: Boolean = true,
    onToggleTapToTurnPages: (Boolean) -> Unit = {},
    readerOrientation: ReaderOrientation = ReaderOrientation.AUTO,
    onSelectReaderOrientation: (ReaderOrientation) -> Unit = {}
) {
    val glassColors = LocalGlassColors.current
    val nestedGroupBg = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.Black.copy(alpha = 0.05f)
    }
    val isOriginalPdf = isPdf && (isScannedPdf || !reflowEnabled)
    val isOriginalDocx = isDocx && !docxReflowEnabled
    val reflowOnlyDim = isOriginalPdf || isOriginalDocx

    BackHandler(enabled = visible) {
        onDismiss()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                var sheetDragY by remember(visible) { mutableFloatStateOf(0f) }
                LiquidGlassPanel(
                    modifier = Modifier
                        .offset { IntOffset(0, sheetDragY.roundToInt().coerceAtLeast(0)) }
                        .widthIn(max = 580.dp)
                        .fillMaxWidth()
                        .fillMaxHeight(0.78f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    tintAlpha = 1f,
                    blurRadius = 0.dp,
                    shadowElevation = 16.dp,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    state = rememberDraggableState { delta ->
                                        sheetDragY = (sheetDragY + delta).coerceAtLeast(0f)
                                    },
                                    onDragStopped = {
                                        if (sheetDragY > 140f) {
                                            onDismiss()
                                        }
                                        sheetDragY = 0f
                                    }
                                )
                                .padding(top = 12.dp, bottom = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(42.dp)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (glassColors.isDark) Color.White.copy(alpha = 0.28f)
                                        else Color.Black.copy(alpha = 0.20f)
                                    )
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 12.dp, start = 4.dp, end = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = LocalAppStrings.current.readerSettings,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = glassColors.textPrimary,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Text(
                                    text = "Per-book for $bookTitle",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glassColors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            LiquidGlassCircleButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Close reader settings",
                                onClick = onDismiss,
                                size = 44.dp,
                                tint = glassColors.textPrimary
                            )
                        }

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 18.dp)
                        ) {
                            // App-wide section (clearly separated from per-book controls)
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(nestedGroupBg)
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "App-wide",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = glassColors.primaryAccent,
                                        modifier = Modifier.semantics { heading() }
                                    )
                                    Text(
                                        text = "These settings apply across all books.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glassColors.textSecondary
                                    )
                                    if (isPdf || isDocx) {
                                        HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))
                                        Text(
                                            text = "Document Layout",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = glassColors.textPrimary
                                        )
                                        if (isPdf && isScannedPdf) {
                                            Text(
                                                text = "Image-only PDF detected — displaying original pages",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = glassColors.secondaryTint
                                            )
                                        } else {
                                            val isCurrentlyReflowed = if (isDocx) docxReflowEnabled else reflowEnabled
                                            val onToggleLayout: (Boolean) -> Unit = if (isDocx) onToggleDocxReflow else onToggleReflow
                                            LiquidGlassSegmentedControl(
                                                options = listOf(false, true),
                                                selectedOption = isCurrentlyReflowed,
                                                labelProvider = { reflow ->
                                                    if (reflow) "Reflowed" else "Original"
                                                },
                                                onOptionSelected = onToggleLayout
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))
                                    Text(
                                        text = "Screen Orientation",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = glassColors.textPrimary
                                    )
                                    LiquidGlassSegmentedControl(
                                        options = ReaderOrientation.entries,
                                        selectedOption = readerOrientation,
                                        labelProvider = { it.shortLabel },
                                        onOptionSelected = onSelectReaderOrientation
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .alpha(if (isOriginalDocx) 0.45f else 1f),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                            Text(
                                                text = "Tap edges to turn pages",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = glassColors.textPrimary
                                            )
                                            Text(
                                                text = if (isOriginalDocx) {
                                                    "Not available in Original DOCX mode"
                                                } else {
                                                    "Tap extreme left/right to flip pages"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isOriginalDocx) {
                                                    glassColors.primaryAccent
                                                } else {
                                                    glassColors.textSecondary
                                                }
                                            )
                                        }
                                        Switch(
                                            checked = tapToTurnPages,
                                            enabled = !isOriginalDocx,
                                            onCheckedChange = onToggleTapToTurnPages,
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                                checkedTrackColor = glassColors.primaryAccent
                                            )
                                        )
                                    }
                                }
                            }

                            // 1. Reader Color Modes
                            item {
                                DisableableSettingsBlock(enabled = !reflowOnlyDim) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(nestedGroupBg)
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Page Color Mode",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = glassColors.textPrimary
                                        )
                                        if (reflowOnlyDim) {
                                            Text(
                                                text = "Applies in Reflowed Text mode",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = glassColors.primaryAccent
                                            )
                                        }
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ReaderColorMode.entries.forEach { mode ->
                                                val preview = resolveReaderPageColors(mode, glassColors)
                                                val isSelected = settings.colorMode == mode
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(
                                                            if (isSelected) {
                                                                glassColors.primaryAccent.copy(alpha = 0.16f)
                                                            } else {
                                                                Color.Transparent
                                                            }
                                                        )
                                                        .border(
                                                            width = if (isSelected) 1.5.dp else 0.75.dp,
                                                            color = if (isSelected) {
                                                                glassColors.primaryAccent
                                                            } else {
                                                                glassColors.textSecondary.copy(alpha = 0.25f)
                                                            },
                                                            shape = RoundedCornerShape(14.dp)
                                                        )
                                                        .clickable(enabled = !reflowOnlyDim) {
                                                            onSelectColorMode(mode)
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .clip(CircleShape)
                                                            .background(preview.background)
                                                            .border(
                                                                width = 1.dp,
                                                                color = preview.text.copy(alpha = 0.45f),
                                                                shape = CircleShape
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = "A",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = preview.text
                                                        )
                                                    }
                                                    Text(
                                                        text = mode.label,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = if (isSelected) glassColors.primaryAccent else glassColors.textPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Page Flipping Style & Volume Buttons
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(nestedGroupBg)
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    DisableableSettingsBlock(enabled = !isOriginalDocx) {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(
                                                text = "Page Flipping",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = glassColors.textPrimary
                                            )
                                            if (isOriginalDocx) {
                                                Text(
                                                    text = "Original DOCX scrolls vertically",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = glassColors.primaryAccent
                                                )
                                            }
                                            LiquidGlassSegmentedControl(
                                                options = PageFlipStyle.entries,
                                                selectedOption = settings.pageFlipStyle,
                                                labelProvider = { it.label },
                                                onOptionSelected = onSelectPageFlipStyle
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .alpha(if (isOriginalDocx) 0.45f else 1f),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                            Text(
                                                text = "Volume buttons flip pages",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = glassColors.textPrimary
                                            )
                                            Text(
                                                text = if (isOriginalDocx) {
                                                    "Not available in Original DOCX mode"
                                                } else {
                                                    "Volume Down advances, Volume Up goes back"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isOriginalDocx) {
                                                    glassColors.primaryAccent
                                                } else {
                                                    glassColors.textSecondary
                                                }
                                            )
                                        }
                                        Switch(
                                            checked = settings.volumeButtonsFlip,
                                            enabled = !isOriginalDocx,
                                            onCheckedChange = onToggleVolumeButtonsFlip,
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                                checkedTrackColor = glassColors.primaryAccent
                                            )
                                        )
                                    }
                                }
                            }

                            // 3. Scaling & Font
                            item {
                                DisableableSettingsBlock(enabled = !reflowOnlyDim) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(nestedGroupBg)
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (reflowOnlyDim) {
                                            Text(
                                                text = "Applies in Reflowed Text mode",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = glassColors.primaryAccent
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Font Scaling (${settings.fontSizeSp.toInt()} sp)",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = glassColors.textPrimary
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                LiquidGlassCircleButton(
                                                    icon = Icons.Rounded.Remove,
                                                    contentDescription = "Decrease font size",
                                                    onClick = { onAdjustFontSize(-1f) },
                                                    size = 44.dp
                                                )
                                                LiquidGlassCircleButton(
                                                    icon = Icons.Rounded.Add,
                                                    contentDescription = "Increase font size",
                                                    onClick = { onAdjustFontSize(1f) },
                                                    size = 44.dp
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))
                                        Text(
                                            text = "Typeface",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = glassColors.textPrimary
                                        )
                                        LiquidGlassSegmentedControl(
                                            options = ReaderFontFamily.entries,
                                            selectedOption = settings.fontFamily,
                                            labelProvider = { family ->
                                                when (family) {
                                                    ReaderFontFamily.SERIF -> "Serif"
                                                    ReaderFontFamily.SANS_SERIF -> "Sans"
                                                    ReaderFontFamily.MONOSPACE -> "Mono"
                                                }
                                            },
                                            onOptionSelected = onSelectFontFamily
                                        )
                                    }
                                }
                            }

                            // 4. Text Direction & Page Margins
                            item {
                                DisableableSettingsBlock(enabled = !reflowOnlyDim) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(nestedGroupBg)
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (reflowOnlyDim) {
                                            Text(
                                                text = "Applies in Reflowed Text mode",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = glassColors.primaryAccent
                                            )
                                        }
                                        Text(
                                            text = "Text Direction",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = glassColors.textPrimary
                                        )
                                        LiquidGlassSegmentedControl(
                                            options = ReaderTextDirection.entries,
                                            selectedOption = settings.textDirection,
                                            labelProvider = { it.label },
                                            onOptionSelected = onSelectTextDirection
                                        )

                                        Text(
                                            text = "Page Margins",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = glassColors.textPrimary,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                        val marginOptions = listOf(12, 20, 32)
                                        val selectedMargin = marginOptions.minByOrNull {
                                            kotlin.math.abs(it - settings.pageMarginDp)
                                        } ?: 20
                                        LiquidGlassSegmentedControl(
                                            options = marginOptions,
                                            selectedOption = selectedMargin,
                                            labelProvider = { dp ->
                                                when (dp) {
                                                    12 -> "Compact"
                                                    32 -> "Wide"
                                                    else -> "Standard"
                                                }
                                            },
                                            onOptionSelected = onSelectPageMarginDp
                                        )
                                    }
                                }
                            }

                            // 5. Progress Indicator
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(nestedGroupBg)
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Progress Indicator",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = glassColors.textPrimary
                                    )
                                    LiquidGlassSegmentedControl(
                                        options = ProgressIndicatorMode.entries,
                                        selectedOption = settings.progressIndicatorMode,
                                        labelProvider = { it.label },
                                        onOptionSelected = onSelectProgressMode
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DisableableSettingsBlock(
    enabled: Boolean,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .then(
                if (!enabled) {
                    Modifier.semantics(mergeDescendants = true) { disabled() }
                } else {
                    Modifier
                }
            )
    ) {
        content()
        if (!enabled) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
            )
        }
    }
}
