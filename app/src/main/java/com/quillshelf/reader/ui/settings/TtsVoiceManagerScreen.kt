package com.quillshelf.reader.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quillshelf.reader.ui.components.LiquidGlassBackdrop
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass
import java.util.Locale

enum class VoiceDownloadState {
    NOT_DOWNLOADED,
    DOWNLOADING,
    DOWNLOADED,
    ERROR
}

data class TtsVoicePackItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val sizeLabel: String,
    val downloadState: VoiceDownloadState = VoiceDownloadState.NOT_DOWNLOADED,
    val progress: Float = 0f,
    val errorMessage: String? = null
)

data class TtsVoiceOption(
    val id: String,
    val label: String,
    val localeLabel: String,
    val genderLabel: String = ""
)

data class TtsVoiceManagerUiState(
    val selectedVoiceId: String = DEFAULT_TTS_VOICE_ID,
    val speechSpeed: Float = 1.0f,
    val isPreviewing: Boolean = false,
    val previewingVoiceId: String? = null,
    val kokoroPack: TtsVoicePackItem = defaultKokoroPack(),
    val kokoroVoices: List<TtsVoiceOption> = defaultKokoroVoices(),
    val piperVoices: List<TtsVoicePackItem> = defaultPiperVoices(),
    val systemVoices: List<TtsVoiceOption> = defaultSystemVoices(),
    val storageUsedLabel: String? = null,
    val playbackError: String? = null
)

const val DEFAULT_TTS_VOICE_ID = "kokoro_af_bella"
const val KOKORO_PACK_ID = "kokoro_82m"
const val PIPER_US_LESSAC_ID = "piper_en_us_lessac"
const val PIPER_UK_ALBA_ID = "piper_en_gb_alba"

fun defaultKokoroPack(): TtsVoicePackItem = TtsVoicePackItem(
    id = KOKORO_PACK_ID,
    title = "Kokoro-82M Studio Pack",
    subtitle = "11 expressive US & UK audiobook voices",
    sizeLabel = "~103 MB download · ~180 MB installed",
    downloadState = VoiceDownloadState.NOT_DOWNLOADED,
    progress = 0f
)

fun defaultKokoroVoices(): List<TtsVoiceOption> = listOf(
    TtsVoiceOption("kokoro_af", "Default", "US", "Female"),
    TtsVoiceOption("kokoro_af_bella", "Bella", "US", "Female"),
    TtsVoiceOption("kokoro_af_nicole", "Nicole", "US", "Female"),
    TtsVoiceOption("kokoro_af_sarah", "Sarah", "US", "Female"),
    TtsVoiceOption("kokoro_af_sky", "Sky", "US", "Female"),
    TtsVoiceOption("kokoro_am_adam", "Adam", "US", "Male"),
    TtsVoiceOption("kokoro_am_michael", "Michael", "US", "Male"),
    TtsVoiceOption("kokoro_bf_emma", "Emma", "UK", "Female"),
    TtsVoiceOption("kokoro_bf_isabella", "Isabella", "UK", "Female"),
    TtsVoiceOption("kokoro_bm_george", "George", "UK", "Male"),
    TtsVoiceOption("kokoro_bm_lewis", "Lewis", "UK", "Male")
)

fun defaultPiperVoices(): List<TtsVoicePackItem> = listOf(
    TtsVoicePackItem(
        id = PIPER_US_LESSAC_ID,
        title = "English (US) · Lessac",
        subtitle = "Fast, crisp offline neural voice",
        sizeLabel = "~20 MB",
        downloadState = VoiceDownloadState.NOT_DOWNLOADED,
        progress = 0f
    ),
    TtsVoicePackItem(
        id = PIPER_UK_ALBA_ID,
        title = "English (UK) · Alba",
        subtitle = "Natural British offline neural voice",
        sizeLabel = "~20 MB",
        downloadState = VoiceDownloadState.NOT_DOWNLOADED,
        progress = 0f
    )
)

fun defaultSystemVoices(): List<TtsVoiceOption> = listOf(
    TtsVoiceOption("system_default", "Device Default", "System", "Built-in")
)

@Composable
fun TtsVoiceManagerScreen(
    uiState: TtsVoiceManagerUiState = TtsVoiceManagerUiState(),
    onBack: () -> Unit = {},
    onSelectVoice: (String) -> Unit = {},
    onPreviewVoice: (String) -> Unit = {},
    onStopPreview: () -> Unit = {},
    onDownloadPack: (String) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onDeletePack: (String) -> Unit = {},
    onDismissPlaybackError: () -> Unit = {}
) {
    val glassColors = LocalGlassColors.current
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val strings = LocalAppStrings.current

    var systemExpanded by rememberSaveable { mutableStateOf(false) }

    val activeVoiceLabel = resolveActiveVoiceLabel(uiState)
    val activeVoiceEngineLabel = resolveActiveVoiceEngineLabel(uiState)
    val isActivePreviewing = uiState.isPreviewing &&
        (uiState.previewingVoiceId == null || uiState.previewingVoiceId == uiState.selectedVoiceId)

    LiquidGlassBackdrop {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = if (isExpanded) 860.dp else 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp,
                    end = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp,
                    top = statusBarTop + 14.dp,
                    bottom = navBarBottom + 40.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.back,
                                tint = glassColors.textPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Text-to-Speech & Voices",
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                color = glassColors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                text = "Offline voices · Works without internet",
                                style = MaterialTheme.typography.labelMedium,
                                color = glassColors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Playback / Preview Error Banner
                if (!uiState.playbackError.isNullOrBlank()) {
                    item {
                        LiquidGlassPanel(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = uiState.playbackError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissPlaybackError,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss error",
                                        tint = glassColors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Active Voice Card
                item {
                    ActiveVoiceCard(
                        voiceLabel = activeVoiceLabel,
                        engineLabel = activeVoiceEngineLabel,
                        speed = uiState.speechSpeed,
                        isPreviewing = isActivePreviewing,
                        storageUsedLabel = uiState.storageUsedLabel,
                        onPreviewClick = {
                            if (isActivePreviewing) {
                                onStopPreview()
                            } else {
                                onPreviewVoice(uiState.selectedVoiceId)
                            }
                        }
                    )
                }

                // Studio Audiobook Voices (Kokoro-82M)
                item {
                    KokoroStudioVoicesCard(
                        pack = uiState.kokoroPack,
                        voices = uiState.kokoroVoices,
                        selectedVoiceId = uiState.selectedVoiceId,
                        onSelectVoice = onSelectVoice,
                        onDownload = { onDownloadPack(uiState.kokoroPack.id) },
                        onCancel = { onCancelDownload(uiState.kokoroPack.id) },
                        onDelete = { onDeletePack(uiState.kokoroPack.id) }
                    )
                }

                // Fast Offline Neural Voices (Piper)
                item {
                    PiperNeuralVoicesCard(
                        voices = uiState.piperVoices,
                        selectedVoiceId = uiState.selectedVoiceId,
                        onSelectVoice = onSelectVoice,
                        onDownload = onDownloadPack,
                        onCancel = onCancelDownload,
                        onDelete = onDeletePack
                    )
                }

                // Device System Voices (Expandable fallback)
                item {
                    DeviceSystemVoicesCard(
                        voices = uiState.systemVoices,
                        selectedVoiceId = uiState.selectedVoiceId,
                        expanded = systemExpanded,
                        onToggleExpanded = { systemExpanded = !systemExpanded },
                        onSelectVoice = onSelectVoice
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveVoiceCard(
    voiceLabel: String,
    engineLabel: String,
    speed: Float,
    isPreviewing: Boolean,
    storageUsedLabel: String?,
    onPreviewClick: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    val formattedSpeed = "${"%.1f".format(Locale.US, speed)}x"

    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(glassColors.primaryAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = glassColors.primaryAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Active Voice",
                            style = MaterialTheme.typography.labelSmall,
                            color = glassColors.textSecondary
                        )
                        Text(
                            text = voiceLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = glassColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = engineLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = glassColors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(glassColors.primaryAccent.copy(alpha = 0.14f))
                        .border(
                            1.dp,
                            glassColors.primaryAccent.copy(alpha = 0.35f),
                            RoundedCornerShape(999.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = formattedSpeed,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.primaryAccent
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = storageUsedLabel?.let { "Offline storage: $it" }
                        ?: "100% on-device synthesis",
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.textSecondary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Button(
                    onClick = onPreviewClick,
                    colors = ButtonDefaults.buttonColors(containerColor = glassColors.primaryAccent),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Icon(
                        imageVector = if (isPreviewing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPreviewing) "Stop" else "Preview",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KokoroStudioVoicesCard(
    pack: TtsVoicePackItem,
    voices: List<TtsVoiceOption>,
    selectedVoiceId: String,
    onSelectVoice: (String) -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    val isPackDownloaded = pack.downloadState == VoiceDownloadState.DOWNLOADED

    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Studio Audiobook Voices",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.textPrimary,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Kokoro-82M · ${pack.sizeLabel} · ${voices.size} US/UK voices",
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary
                    )
                }
                VoicePackStatusPill(state = pack.downloadState)
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                voices.forEach { voice ->
                    val isSelected = selectedVoiceId == voice.id
                    VoiceChip(
                        label = voice.label,
                        localeTag = voice.localeLabel,
                        isSelected = isSelected,
                        enabled = true,
                        onClick = { onSelectVoice(voice.id) }
                    )
                }
            }

            if (pack.downloadState == VoiceDownloadState.ERROR && !pack.errorMessage.isNullOrBlank()) {
                Text(
                    text = pack.errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))

            PackActionBar(
                downloadState = pack.downloadState,
                progress = pack.progress,
                sizeLabel = pack.sizeLabel,
                downloadLabel = "Download Kokoro-82M (${pack.sizeLabel})",
                onDownload = onDownload,
                onCancel = onCancel,
                onDelete = onDelete
            )
            if (!isPackDownloaded && pack.downloadState == VoiceDownloadState.NOT_DOWNLOADED) {
                Text(
                    text = "Select any chip to set your preferred narrator. Download the pack once for offline studio audio.",
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun PiperNeuralVoicesCard(
    voices: List<TtsVoicePackItem>,
    selectedVoiceId: String,
    onSelectVoice: (String) -> Unit,
    onDownload: (String) -> Unit,
    onCancel: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    val glassColors = LocalGlassColors.current

    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text(
                    text = "Fast Offline Neural Voices",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Piper · Lightweight & responsive (~20 MB each)",
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.textSecondary
                )
            }

            voices.forEachIndexed { index, voice ->
                if (index > 0) {
                    HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))
                }
                val isSelected = selectedVoiceId == voice.id
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectVoice(voice.id) }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = voice.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isSelected) glassColors.primaryAccent else glassColors.textPrimary
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = glassColors.primaryAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${voice.subtitle} · ${voice.sizeLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = glassColors.textSecondary
                            )
                        }
                        VoicePackStatusPill(state = voice.downloadState)
                    }

                    if (voice.downloadState == VoiceDownloadState.ERROR && !voice.errorMessage.isNullOrBlank()) {
                        Text(
                            text = voice.errorMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    PackActionBar(
                        downloadState = voice.downloadState,
                        progress = voice.progress,
                        sizeLabel = voice.sizeLabel,
                        downloadLabel = "Download (${voice.sizeLabel})",
                        onDownload = { onDownload(voice.id) },
                        onCancel = { onCancel(voice.id) },
                        onDelete = { onDelete(voice.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceSystemVoicesCard(
    voices: List<TtsVoiceOption>,
    selectedVoiceId: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectVoice: (String) -> Unit
) {
    val glassColors = LocalGlassColors.current

    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onToggleExpanded)
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Device System Voices",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.textPrimary,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "0 MB · Built-in fallback voices",
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse device voices" else "Expand device voices",
                    tint = glassColors.primaryAccent
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))
                    voices.forEach { voice ->
                        val isSelected = selectedVoiceId == voice.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) glassColors.primaryAccent.copy(alpha = 0.12f)
                                    else Color.Transparent
                                )
                                .clickable { onSelectVoice(voice.id) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = voice.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) glassColors.primaryAccent else glassColors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOf(voice.localeLabel, voice.genderLabel)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glassColors.textSecondary
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = glassColors.primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceChip(
    label: String,
    localeTag: String,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    val bgColor = when {
        isSelected -> glassColors.primaryAccent.copy(alpha = 0.18f)
        glassColors.isDark -> Color.White.copy(alpha = 0.06f)
        else -> Color.Black.copy(alpha = 0.04f)
    }
    val borderColor = if (isSelected) {
        glassColors.primaryAccent.copy(alpha = 0.7f)
    } else {
        glassColors.textSecondary.copy(alpha = 0.2f)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(999.dp))
            .semantics {
                role = Role.RadioButton
                selected = isSelected
            }
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = glassColors.primaryAccent,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isSelected) glassColors.primaryAccent else glassColors.textPrimary,
                maxLines = 1
            )
            if (localeTag.isNotBlank()) {
                Text(
                    text = localeTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun VoicePackStatusPill(state: VoiceDownloadState) {
    val glassColors = LocalGlassColors.current
    val (label, tint) = when (state) {
        VoiceDownloadState.DOWNLOADED -> "Installed" to glassColors.secondaryTint
        VoiceDownloadState.DOWNLOADING -> "Downloading" to glassColors.primaryAccent
        VoiceDownloadState.ERROR -> "Retry" to MaterialTheme.colorScheme.error
        VoiceDownloadState.NOT_DOWNLOADED -> "Not installed" to glassColors.textSecondary
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint
        )
    }
}

@Composable
private fun PackActionBar(
    downloadState: VoiceDownloadState,
    progress: Float,
    sizeLabel: String,
    downloadLabel: String,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    val clampedProgress = progress.coerceIn(0f, 1f)

    when (downloadState) {
        VoiceDownloadState.NOT_DOWNLOADED,
        VoiceDownloadState.ERROR -> {
            OutlinedButton(
                onClick = onDownload,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = glassColors.primaryAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (downloadState == VoiceDownloadState.ERROR) {
                        "Retry download ($sizeLabel)"
                    } else {
                        downloadLabel
                    },
                    color = glassColors.primaryAccent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        VoiceDownloadState.DOWNLOADING -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Downloading… ${(clampedProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = glassColors.primaryAccent
                    )
                    TextButton(
                        onClick = onCancel,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Cancel",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { clampedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = glassColors.primaryAccent,
                    trackColor = glassColors.primaryAccent.copy(alpha = 0.16f)
                )
            }
        }

        VoiceDownloadState.DOWNLOADED -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ready for offline playback",
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.secondaryTint,
                    fontWeight = FontWeight.Medium
                )
                TextButton(
                    onClick = onDelete,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Delete",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

private fun resolveActiveVoiceLabel(uiState: TtsVoiceManagerUiState): String {
    uiState.kokoroVoices.firstOrNull { it.id == uiState.selectedVoiceId }?.let {
        return "${it.label} (${it.localeLabel})"
    }
    uiState.piperVoices.firstOrNull { it.id == uiState.selectedVoiceId }?.let {
        return it.title
    }
    uiState.systemVoices.firstOrNull { it.id == uiState.selectedVoiceId }?.let {
        return it.label
    }
    return "Bella (US)"
}

private fun resolveActiveVoiceEngineLabel(uiState: TtsVoiceManagerUiState): String {
    if (uiState.kokoroVoices.any { it.id == uiState.selectedVoiceId }) {
        val status = if (uiState.kokoroPack.downloadState == VoiceDownloadState.DOWNLOADED) {
            "Ready offline"
        } else {
            "Download required"
        }
        return "Kokoro-82M Studio · $status"
    }
    uiState.piperVoices.firstOrNull { it.id == uiState.selectedVoiceId }?.let { pack ->
        val status = if (pack.downloadState == VoiceDownloadState.DOWNLOADED) {
            "Ready offline"
        } else {
            "Download required"
        }
        return "Piper Neural · $status"
    }
    return "Device System TTS · Built-in"
}
