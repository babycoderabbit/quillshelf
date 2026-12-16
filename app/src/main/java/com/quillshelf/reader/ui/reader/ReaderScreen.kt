package com.quillshelf.reader.ui.reader

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.domain.model.document.TextStyleType
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.components.readingBackdropBlur
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ReaderViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glassColors = LocalGlassColors.current
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val isTablet = widthSizeClass != WindowWidthSizeClass.Compact
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    var brightnessLevel by remember { mutableFloatStateOf(0.5f) }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.flushReadingSession()
        }
    }

    LaunchedEffect(uiState.document, uiState.initialScrollBlockIndex) {
        if (uiState.document != null && uiState.initialScrollBlockIndex > 0) {
            listState.scrollToItem(uiState.initialScrollBlockIndex)
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { index ->
                viewModel.onVisibleBlockChanged(index)
            }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(glassColors.background)
    ) {
        // Main reading surface (blurred on API 31+ when TOC overlay is open)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .readingBackdropBlur(enabled = uiState.isTocVisible)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = viewModel::toggleChrome
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                uiState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = glassColors.primaryAccent)
                    }
                }
                uiState.error != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = uiState.error ?: "Error loading document",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                else -> {
                    val composeFontFamily = when (uiState.settings.fontFamily) {
                        ReaderFontFamily.SERIF -> FontFamily.Serif
                        ReaderFontFamily.SANS_SERIF -> FontFamily.SansSerif
                        ReaderFontFamily.MONOSPACE -> FontFamily.Monospace
                    }
                    val horizontalPad = if (isTablet) 40.dp else 20.dp

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp),
                        contentPadding = PaddingValues(
                            start = horizontalPad,
                            end = horizontalPad,
                            top = 84.dp,
                            bottom = 120.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(
                            items = uiState.flattenedBlocks,
                            key = { it.id }
                        ) { item ->
                            ReaderBlockView(
                                block = item.block,
                                baseFontSizeSp = uiState.settings.fontSizeSp,
                                fontFamily = composeFontFamily,
                                textColor = glassColors.textPrimary,
                                secondaryColor = glassColors.textSecondary,
                                accentColor = glassColors.primaryAccent
                            )
                        }
                    }
                }
            }
        }

        // Thin glass header on tap
        AnimatedVisibility(
            visible = uiState.isChromeVisible && !uiState.isTocVisible,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = if (isTablet) 32.dp else 14.dp, vertical = 8.dp)
        ) {
            LiquidGlassPanel(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                tintAlpha = 0.72f,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = glassColors.textPrimary
                        )
                    }
                    Text(
                        text = uiState.currentChapterTitle.ifBlank { uiState.document?.title.orEmpty() },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = glassColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    Text(
                        text = "${uiState.progressPercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.primaryAccent,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                }
            }
        }

        // Floating glass bottom toolbar + popovers
        AnimatedVisibility(
            visible = uiState.isChromeVisible && !uiState.isTocVisible,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = if (isTablet) 32.dp else 16.dp, vertical = 14.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (uiState.activePopover == ReaderPopover.BRIGHTNESS) {
                    LiquidGlassPanel(
                        modifier = Modifier
                            .widthIn(max = if (isTablet) 440.dp else 340.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Column {
                            Text(
                                text = "Screen Brightness",
                                style = MaterialTheme.typography.labelMedium,
                                color = glassColors.textPrimary
                            )
                            Slider(
                                value = brightnessLevel,
                                onValueChange = { value ->
                                    brightnessLevel = value
                                    val activity = context as? Activity
                                    activity?.window?.let { window ->
                                        val lp = window.attributes
                                        lp.screenBrightness = value.coerceIn(0.05f, 1.0f)
                                        window.attributes = lp
                                    }
                                }
                            )
                        }
                    }
                } else if (uiState.activePopover == ReaderPopover.FONT) {
                    LiquidGlassPanel(
                        modifier = Modifier
                            .widthIn(max = if (isTablet) 460.dp else 360.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Font Size (${uiState.settings.fontSizeSp.toInt()}sp)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glassColors.textPrimary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = false,
                                        onClick = { viewModel.adjustFontSize(-1f) },
                                        label = { Text("A-") }
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = { viewModel.adjustFontSize(1f) },
                                        label = { Text("A+") }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ReaderFontFamily.entries.forEach { family ->
                                    FilterChip(
                                        selected = uiState.settings.fontFamily == family,
                                        onClick = { viewModel.setFontFamily(family) },
                                        label = {
                                            Text(
                                                when (family) {
                                                    ReaderFontFamily.SERIF -> "Serif"
                                                    ReaderFontFamily.SANS_SERIF -> "Sans"
                                                    ReaderFontFamily.MONOSPACE -> "Mono"
                                                }
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                LiquidGlassPanel(
                    modifier = Modifier
                        .widthIn(max = if (isTablet) 520.dp else 400.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(30.dp),
                    tintAlpha = 0.74f,
                    contentPadding = PaddingValues(
                        horizontal = if (isTablet) 24.dp else 10.dp,
                        vertical = 6.dp
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = viewModel::openToc) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.List,
                                contentDescription = "Table of Contents",
                                tint = glassColors.textPrimary
                            )
                        }
                        IconButton(onClick = { viewModel.togglePopover(ReaderPopover.BRIGHTNESS) }) {
                            Icon(
                                imageVector = Icons.Rounded.Brightness6,
                                contentDescription = "Brightness",
                                tint = if (uiState.activePopover == ReaderPopover.BRIGHTNESS) {
                                    glassColors.primaryAccent
                                } else {
                                    glassColors.textPrimary
                                }
                            )
                        }
                        IconButton(onClick = { viewModel.togglePopover(ReaderPopover.FONT) }) {
                            Icon(
                                imageVector = Icons.Rounded.FormatSize,
                                contentDescription = "Font Size",
                                tint = if (uiState.activePopover == ReaderPopover.FONT) {
                                    glassColors.primaryAccent
                                } else {
                                    glassColors.textPrimary
                                }
                            )
                        }
                        IconButton(onClick = viewModel::toggleBookmark) {
                            Icon(
                                imageVector = if (uiState.isBookmarked) {
                                    Icons.Rounded.Bookmark
                                } else {
                                    Icons.Rounded.BookmarkBorder
                                },
                                contentDescription = "Bookmark",
                                tint = if (uiState.isBookmarked) {
                                    glassColors.secondaryTint
                                } else {
                                    glassColors.textPrimary
                                }
                            )
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = glassColors.textPrimary
                            )
                        }
                    }
                }
            }
        }

        // Slide-up Chapter / TOC overlay (70% height)
        TocOverlay(
            visible = uiState.isTocVisible,
            chapters = uiState.chapterProgressList,
            onSelectChapter = { chapter ->
                val targetIndex = viewModel.jumpToChapter(chapter)
                if (targetIndex != null) {
                    coroutineScope.launch {
                        listState.scrollToItem(targetIndex)
                    }
                }
            },
            onDismiss = viewModel::dismissToc
        )
    }
}

@Composable
private fun ReaderBlockView(
    block: DocumentBlock,
    baseFontSizeSp: Float,
    fontFamily: FontFamily,
    textColor: Color,
    secondaryColor: Color,
    accentColor: Color
) {
    val styledText: AnnotatedString = remember(block, textColor, accentColor) {
        buildAnnotatedString {
            append(block.text)
            for (span in block.spans) {
                val s = span.start.coerceIn(0, block.text.length)
                val e = span.end.coerceIn(0, block.text.length)
                if (s >= e) continue
                val spanStyle = when (span.style) {
                    TextStyleType.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
                    TextStyleType.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
                    TextStyleType.BOLD_ITALIC -> SpanStyle(
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic
                    )
                    TextStyleType.CODE -> SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        color = accentColor
                    )
                    TextStyleType.HEADING_1,
                    TextStyleType.HEADING_2,
                    TextStyleType.HEADING_3 -> SpanStyle(fontWeight = FontWeight.Bold)
                    TextStyleType.LIST_ITEM,
                    TextStyleType.BLOCKQUOTE -> SpanStyle()
                }
                addStyle(spanStyle, s, e)
            }
        }
    }

    when (block.type) {
        BlockType.HEADING_1 -> {
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = styledText,
                fontSize = (baseFontSizeSp * 1.45f).sp,
                lineHeight = (baseFontSizeSp * 1.85f).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                color = textColor
            )
        }
        BlockType.HEADING_2 -> {
            Spacer(modifier = Modifier.size(4.dp))
            Text(
                text = styledText,
                fontSize = (baseFontSizeSp * 1.25f).sp,
                lineHeight = (baseFontSizeSp * 1.65f).sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily,
                color = textColor
            )
        }
        BlockType.HEADING_3 -> {
            Text(
                text = styledText,
                fontSize = (baseFontSizeSp * 1.12f).sp,
                lineHeight = (baseFontSizeSp * 1.50f).sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily,
                color = textColor
            )
        }
        BlockType.BLOCKQUOTE -> {
            Text(
                text = styledText,
                fontSize = baseFontSizeSp.sp,
                lineHeight = (baseFontSizeSp * 1.55f).sp,
                fontStyle = FontStyle.Italic,
                fontFamily = fontFamily,
                color = secondaryColor,
                modifier = Modifier.padding(start = 14.dp)
            )
        }
        BlockType.CODE_BLOCK -> {
            Text(
                text = styledText,
                fontSize = (baseFontSizeSp * 0.88f).sp,
                lineHeight = (baseFontSizeSp * 1.35f).sp,
                fontFamily = FontFamily.Monospace,
                color = accentColor,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        BlockType.LIST_ITEM -> {
            Text(
                text = styledText,
                fontSize = baseFontSizeSp.sp,
                lineHeight = (baseFontSizeSp * 1.55f).sp,
                fontFamily = fontFamily,
                color = textColor,
                modifier = Modifier.padding(start = 10.dp)
            )
        }
        BlockType.PARAGRAPH -> {
            Text(
                text = styledText,
                fontSize = baseFontSizeSp.sp,
                lineHeight = (baseFontSizeSp * 1.60f).sp,
                fontFamily = fontFamily,
                color = textColor
            )
        }
    }
}
