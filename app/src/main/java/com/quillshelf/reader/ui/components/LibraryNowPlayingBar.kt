package com.quillshelf.reader.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.round

/**
 * Slim frosted-glass now-playing pill displayed directly above [FloatingGlassTabBar]
 * while TTS audio playback is active or paused in the background.
 */
@Composable
fun LibraryNowPlayingBar(
    title: String,
    voiceLabel: String,
    speed: Float,
    isPlaying: Boolean,
    coverPath: String?,
    onClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val isTablet = widthSizeClass != WindowWidthSizeClass.Compact

    val coverBitmap by produceState<Bitmap?>(initialValue = null, key1 = coverPath) {
        value = if (coverPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                decodeThumbnail(coverPath, maxDimensionPx = 144)
            }
        }
    }

    val safeVoiceLabel = voiceLabel.ifBlank { "Default" }
    val subtitle = "Listening · $safeVoiceLabel · ${formatPlaybackSpeed(speed)}x"
    val playPauseIconTint = if (glassColors.isDark) Color(0xFF0E1A2B) else Color.White

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (isTablet) 32.dp else 18.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassPanel(
            modifier = Modifier
                .then(
                    if (isTablet) Modifier.widthIn(max = 480.dp).fillMaxWidth()
                    else Modifier.fillMaxWidth()
                )
                .clip(CircleShape)
                .semantics {
                    role = Role.Button
                    contentDescription = "Open $title"
                }
                .clickable(onClick = onClick),
            shape = CircleShape,
            tintAlpha = if (glassColors.isDark) 0.84f else 0.88f,
            blurRadius = 24.dp,
            shadowElevation = 10.dp,
            useFrostedGlass = true,
            contentPadding = PaddingValues(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            glassColors.primaryAccent.copy(
                                alpha = if (glassColors.isDark) 0.24f else 0.14f
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = coverBitmap
                    if (bmp != null && !bmp.isRecycled) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MenuBook,
                            contentDescription = null,
                            tint = glassColors.primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(glassColors.primaryAccent)
                        .clickable(
                            role = Role.Button,
                            onClick = onTogglePlayPause
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause narration" else "Play narration",
                        tint = playPauseIconTint,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClick = onClose
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close mini player",
                        tint = glassColors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private fun formatPlaybackSpeed(speed: Float): String {
    val rounded = round(speed * 100f) / 100f
    return if ((rounded * 10f) % 1f == 0f) {
        String.format(Locale.US, "%.1f", rounded)
    } else {
        String.format(Locale.US, "%.2f", rounded)
    }
}

private fun decodeThumbnail(path: String, maxDimensionPx: Int): Bitmap? {
    return runCatching {
        val file = File(path)
        if (!file.exists() || !file.canRead()) return@runCatching null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val outWidth = bounds.outWidth
        val outHeight = bounds.outHeight
        if (outWidth <= 0 || outHeight <= 0) return@runCatching null

        var sampleSize = 1
        while ((outWidth / sampleSize) > maxDimensionPx * 2 || (outHeight / sampleSize) > maxDimensionPx * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
    }.getOrNull()
}
