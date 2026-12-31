package com.quillshelf.reader.ui.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.abs

private val TTS_SPEED_OPTIONS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
private val SLEEP_TIMER_OPTIONS = listOf(0, 15, 30, 45, 60)

internal fun formatTtsSpeedLabel(speed: Float): String {
    val rounded = when {
        abs(speed - 0.75f) < 0.01f -> "0.75x"
        abs(speed - 1.0f) < 0.01f -> "1.0x"
        abs(speed - 1.25f) < 0.01f -> "1.25x"
        abs(speed - 1.5f) < 0.01f -> "1.5x"
        abs(speed - 1.75f) < 0.01f -> "1.75x"
        abs(speed - 2.0f) < 0.01f -> "2.0x"
        else -> {
            val formatted = String.format(java.util.Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.')
            "${formatted}x"
        }
    }
    return rounded
}

private fun formatSleepTimerRemaining(seconds: Int): String {
    if (seconds <= 0) return "Off"
    val mins = (seconds + 59) / 60
    return "${mins}m"
}

/**
 * Floating opaque theme-matched TTS mini player pill for the Reader screen.
 * Matches Stitch mockup `02_reader_tts_mini_player.png` with both expanded
 * and collapsed states, speed selector, and sleep timer / voice settings menu.
 */
@Composable
fun ReaderTtsMiniPlayer(
    isPlaying: Boolean,
    isCollapsed: Boolean,
    pageColors: ReaderPageColors,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleCollapse: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    isSynthesizing: Boolean = false,
    speed: Float = 1.0f,
    voiceLabel: String = "",
    sleepTimerRemainingSec: Int = 0,
    stopAtChapterEnd: Boolean = false,
    onSleepTimerClick: (() -> Unit)? = null,
    onSelectSleepTimerMinutes: ((Int) -> Unit)? = null,
    onToggleStopAtChapterEnd: ((Boolean) -> Unit)? = null,
    onOpenVoiceManager: (() -> Unit)? = null
) {
    val isDarkPage = pageColors.background.luminance() < 0.5f
    val pillBg = if (isDarkPage) {
        lerp(pageColors.background, Color(0xFF26231E), 0.85f)
    } else {
        lerp(pageColors.background, Color.White, 0.78f)
    }
    val pillBorder = pageColors.secondaryText.copy(alpha = if (isDarkPage) 0.28f else 0.20f)
    val playCircleBg = pageColors.accent
    val playCircleFg = if (pageColors.accent.luminance() > 0.5f) Color(0xFF1E1B16) else Color.White
    val speedChipBg = if (isDarkPage) Color.White.copy(alpha = 0.08f) else pageColors.background
    val speedChipBorder = pageColors.secondaryText.copy(alpha = 0.24f)

    var speedMenuExpanded by remember { mutableStateOf(false) }
    var settingsMenuExpanded by remember { mutableStateOf(false) }

    AnimatedContent(
        targetState = isCollapsed,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "tts_mini_player_collapse",
        modifier = modifier
    ) { collapsed ->
        if (collapsed) {
            Surface(
                shape = CircleShape,
                color = pillBg,
                border = BorderStroke(1.dp, pillBorder),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(playCircleBg)
                            .clickable(onClick = onTogglePlayPause),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSynthesizing && isPlaying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = playCircleFg
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = playCircleFg,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleCollapse,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Expand audio player",
                            tint = pageColors.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        } else {
            Surface(
                modifier = Modifier.widthIn(max = 420.dp),
                shape = CircleShape,
                color = pillBg,
                border = BorderStroke(1.dp, pillBorder),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onToggleCollapse,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Collapse audio player",
                            tint = pageColors.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onPrevious,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous sentence",
                            tint = pageColors.text,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(playCircleBg)
                            .clickable(onClick = onTogglePlayPause),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSynthesizing && isPlaying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = playCircleFg
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = playCircleFg,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onNext,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next sentence",
                            tint = pageColors.text,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box {
                        Surface(
                            onClick = { speedMenuExpanded = true },
                            shape = CircleShape,
                            color = speedChipBg,
                            border = BorderStroke(1.dp, speedChipBorder),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = formatTtsSpeedLabel(speed),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    ),
                                    color = pageColors.text,
                                    maxLines = 1
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = speedMenuExpanded,
                            onDismissRequest = { speedMenuExpanded = false },
                            shape = RoundedCornerShape(14.dp),
                            containerColor = pillBg
                        ) {
                            TTS_SPEED_OPTIONS.forEach { option ->
                                val isSelected = abs(speed - option) < 0.01f
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = formatTtsSpeedLabel(option),
                                            color = if (isSelected) pageColors.accent else pageColors.text,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = pageColors.accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        speedMenuExpanded = false
                                        onSpeedChange(option)
                                    }
                                )
                            }
                        }
                    }

                    Box {
                        IconButton(
                            onClick = {
                                if (onSleepTimerClick != null && onSelectSleepTimerMinutes == null && onOpenVoiceManager == null) {
                                    onSleepTimerClick()
                                } else {
                                    settingsMenuExpanded = true
                                }
                            },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = if (stopAtChapterEnd) {
                                        "Audio settings (stop at chapter end)"
                                    } else if (sleepTimerRemainingSec > 0) {
                                        "Audio settings (sleep timer ${formatSleepTimerRemaining(sleepTimerRemainingSec)})"
                                    } else {
                                        "Audio settings and sleep timer"
                                    },
                                    tint = if (sleepTimerRemainingSec > 0 || stopAtChapterEnd) pageColors.accent else pageColors.text,
                                    modifier = Modifier.size(20.dp)
                                )
                                if (sleepTimerRemainingSec > 0 || stopAtChapterEnd) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(pageColors.accent)
                                    )
                                }
                            }
                        }

                        DropdownMenu(
                            expanded = settingsMenuExpanded,
                            onDismissRequest = { settingsMenuExpanded = false },
                            shape = RoundedCornerShape(14.dp),
                            containerColor = pillBg
                        ) {
                            if (voiceLabel.isNotBlank()) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Voice: $voiceLabel",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = pageColors.secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    enabled = false,
                                    onClick = {}
                                )
                            }
                            if (onSelectSleepTimerMinutes != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Sleep timer (${formatSleepTimerRemaining(sleepTimerRemainingSec)})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = pageColors.text
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Timer,
                                            contentDescription = null,
                                            tint = pageColors.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    enabled = false,
                                    onClick = {}
                                )
                                SLEEP_TIMER_OPTIONS.forEach { mins ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (mins == 0) "Off" else "$mins minutes",
                                                color = if (mins == 0 && !stopAtChapterEnd && sleepTimerRemainingSec == 0) pageColors.accent else pageColors.text
                                            )
                                        },
                                        onClick = {
                                            settingsMenuExpanded = false
                                            onToggleStopAtChapterEnd?.invoke(false)
                                            onSelectSleepTimerMinutes(mins)
                                        }
                                    )
                                }
                                if (onToggleStopAtChapterEnd != null) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "End of chapter",
                                                color = if (stopAtChapterEnd) pageColors.accent else pageColors.text,
                                                fontWeight = if (stopAtChapterEnd) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        },
                                        trailingIcon = if (stopAtChapterEnd) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = pageColors.accent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            settingsMenuExpanded = false
                                            onToggleStopAtChapterEnd(!stopAtChapterEnd)
                                        }
                                    )
                                }
                            }
                            if (onOpenVoiceManager != null) {
                                if (onSelectSleepTimerMinutes != null || voiceLabel.isNotBlank()) {
                                    HorizontalDivider(color = pillBorder)
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Open Voice Manager",
                                            color = pageColors.text,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.RecordVoiceOver,
                                            contentDescription = null,
                                            tint = pageColors.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        settingsMenuExpanded = false
                                        onOpenVoiceManager()
                                    }
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close audio player",
                            tint = pageColors.text,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Modal shown before the user's first Listen action when the selected offline
 * Piper voice pack has not yet been downloaded (~64 MB).
 */
@Composable
fun VoiceDownloadPromptDialog(
    onDownloadNow: () -> Unit,
    onCancel: () -> Unit,
    onOpenVoiceManager: () -> Unit,
    onUseDeviceVoice: (() -> Unit)? = null,
    isDownloading: Boolean = false,
    downloadProgress: Float = 0f,
    statusMessage: String? = null,
    errorMessage: String? = null,
    surfaceColor: Color = Color(0xFFF7F5EF),
    textColor: Color = Color(0xFF1E1B16),
    secondaryTextColor: Color = Color(0xFF6B645A),
    accentColor: Color = Color(0xFF6B4F2A)
) {
    val isDarkSurface = surfaceColor.luminance() < 0.5f
    val borderColor = secondaryTextColor.copy(alpha = 0.22f)
    val buttonContentColor = if (accentColor.luminance() > 0.5f) Color(0xFF111317) else Color.White

    Dialog(onDismissRequest = onCancel) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp),
            shape = RoundedCornerShape(24.dp),
            color = surfaceColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = if (isDarkSurface) 0.22f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Download Offline Voice",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                        Text(
                            text = "Amy (US) · Piper Neural · ~64 MB · Fast & Clean",
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryTextColor
                        )
                    }
                }

                Text(
                    text = "Download Amy (US) once (~64 MB) for fast, clear, static-free offline reading. You can choose other US & UK female or male voices in Voice Manager, or use your phone's built-in voice right away.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryTextColor,
                    lineHeight = 20.sp
                )

                if (isDownloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val clamped = downloadProgress.coerceIn(0f, 1f)
                        if (clamped > 0f && clamped < 1f) {
                            LinearProgressIndicator(
                                progress = { clamped },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = accentColor,
                                trackColor = secondaryTextColor.copy(alpha = 0.2f)
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = accentColor,
                                trackColor = secondaryTextColor.copy(alpha = 0.2f)
                            )
                        }
                        Text(
                            text = statusMessage ?: if (clamped > 0f) {
                                "Downloading… ${(clamped * 100).toInt()}%"
                            } else {
                                "Preparing download…"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryTextColor
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDownloadNow,
                        enabled = !isDownloading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = buttonContentColor
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = if (isDownloading) "Downloading…" else "Download Amy (US) · ~64 MB",
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (onUseDeviceVoice != null && !isDownloading) {
                        OutlinedButton(
                            onClick = onUseDeviceVoice,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, borderColor),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Use Device Voice Now (0 MB)",
                                style = MaterialTheme.typography.labelMedium,
                                color = textColor
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenVoiceManager,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, borderColor),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Open Voice Manager",
                                style = MaterialTheme.typography.labelMedium,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = onCancel,
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryTextColor
                            )
                        }
                    }
                }
            }
        }
    }
}
