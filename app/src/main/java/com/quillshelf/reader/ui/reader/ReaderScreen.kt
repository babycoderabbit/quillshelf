package com.quillshelf.reader.ui.reader

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.domain.model.Annotation
import com.quillshelf.reader.domain.model.AnnotationColor
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.domain.model.document.TextStyleType
import com.quillshelf.reader.ui.components.LiquidGlassCircleButton
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.components.LiquidGlassSegmentedControl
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
    val lifecycleOwner = LocalLifecycleOwner.current

    var brightnessLevel by remember { mutableFloatStateOf(0.5f) }
    var hasRestoredPosition by remember(uiState.document?.bookId) { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.flushReadingSession()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.flushReadingSession()
        }
    }

    LaunchedEffect(uiState.document, uiState.initialScrollBlockIndex) {
        if (uiState.document != null) {
            if (uiState.initialScrollBlockIndex > 0) {
                listState.scrollToItem(uiState.initialScrollBlockIndex)
            }
            hasRestoredPosition = true
        }
    }

    LaunchedEffect(listState, hasRestoredPosition) {
        if (!hasRestoredPosition) return@LaunchedEffect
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
                        LiquidGlassPanel(
                            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
                            shape = RoundedCornerShape(26.dp),
                            contentPadding = PaddingValues(20.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Unable to Open Book",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = glassColors.textPrimary
                                )
                                Text(
                                    text = uiState.error ?: "Error loading document",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = onBack) {
                                        Text("Back to Library")
                                    }
                                    Button(
                                        onClick = viewModel::retryLoad,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = glassColors.primaryAccent
                                        )
                                    ) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }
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
                                accentColor = glassColors.primaryAccent,
                                annotations = uiState.annotations,
                                onTap = viewModel::toggleChrome,
                                onLongPress = { viewModel.onRequestHighlight(item) }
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
                shape = CircleShape,
                tintAlpha = 0.72f,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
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
                        shape = RoundedCornerShape(26.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Font Size (${uiState.settings.fontSizeSp.toInt()} sp)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = glassColors.textPrimary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    LiquidGlassCircleButton(
                                        icon = Icons.Rounded.Remove,
                                        contentDescription = "Decrease font size",
                                        onClick = { viewModel.adjustFontSize(-1f) },
                                        size = 36.dp
                                    )
                                    LiquidGlassCircleButton(
                                        icon = Icons.Rounded.Add,
                                        contentDescription = "Increase font size",
                                        onClick = { viewModel.adjustFontSize(1f) },
                                        size = 36.dp
                                    )
                                }
                            }
                            LiquidGlassSegmentedControl(
                                options = ReaderFontFamily.entries,
                                selectedOption = uiState.settings.fontFamily,
                                labelProvider = { family ->
                                    when (family) {
                                        ReaderFontFamily.SERIF -> "Serif"
                                        ReaderFontFamily.SANS_SERIF -> "Sans"
                                        ReaderFontFamily.MONOSPACE -> "Mono"
                                    }
                                },
                                onOptionSelected = viewModel::setFontFamily
                            )
                        }
                    }
                }

                LiquidGlassPanel(
                    modifier = Modifier
                        .widthIn(max = if (isTablet) 520.dp else 400.dp)
                        .fillMaxWidth(),
                    shape = CircleShape,
                    tintAlpha = 0.74f,
                    shadowElevation = 12.dp,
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

        uiState.selectedBlockForHighlight?.let { targetItem ->
            HighlightAnnotationDialog(
                blockText = targetItem.block.text,
                onDismiss = viewModel::onDismissHighlightDialog,
                onSave = { selectedText, note, color ->
                    viewModel.saveHighlight(
                        item = targetItem,
                        highlightedText = selectedText,
                        note = note,
                        color = color
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReaderBlockView(
    block: DocumentBlock,
    baseFontSizeSp: Float,
    fontFamily: FontFamily,
    textColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    annotations: List<Annotation>,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val styledText: AnnotatedString = remember(block, textColor, accentColor, annotations) {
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
            // Apply saved highlight annotations overlapping this block
            for (annotation in annotations) {
                if (annotation.position.startsWith("bookmark:")) continue
                val idx = block.text.indexOf(annotation.highlightedText)
                if (idx >= 0) {
                    val end = (idx + annotation.highlightedText.length).coerceAtMost(block.text.length)
                    addStyle(
                        SpanStyle(background = Color(annotation.color.argbHex).copy(alpha = 0.35f)),
                        idx,
                        end
                    )
                }
            }
        }
    }

    val interactionModifier = Modifier.combinedClickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onTap,
        onLongClick = onLongPress
    )

    when (block.type) {
        BlockType.HEADING_1 -> {
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = styledText,
                fontSize = (baseFontSizeSp * 1.45f).sp,
                lineHeight = (baseFontSizeSp * 1.85f).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                color = textColor,
                modifier = interactionModifier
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
                color = textColor,
                modifier = interactionModifier
            )
        }
        BlockType.HEADING_3 -> {
            Text(
                text = styledText,
                fontSize = (baseFontSizeSp * 1.12f).sp,
                lineHeight = (baseFontSizeSp * 1.50f).sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily,
                color = textColor,
                modifier = interactionModifier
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
                modifier = interactionModifier.padding(start = 14.dp)
            )
        }
        BlockType.CODE_BLOCK -> {
            Text(
                text = styledText,
                fontSize = (baseFontSizeSp * 0.88f).sp,
                lineHeight = (baseFontSizeSp * 1.35f).sp,
                fontFamily = FontFamily.Monospace,
                color = accentColor,
                modifier = interactionModifier.padding(start = 8.dp)
            )
        }
        BlockType.LIST_ITEM -> {
            Text(
                text = styledText,
                fontSize = baseFontSizeSp.sp,
                lineHeight = (baseFontSizeSp * 1.55f).sp,
                fontFamily = fontFamily,
                color = textColor,
                modifier = interactionModifier.padding(start = 10.dp)
            )
        }
        BlockType.PARAGRAPH -> {
            Text(
                text = styledText,
                fontSize = baseFontSizeSp.sp,
                lineHeight = (baseFontSizeSp * 1.60f).sp,
                fontFamily = fontFamily,
                color = textColor,
                modifier = interactionModifier
            )
        }
    }
}

@Composable
private fun HighlightAnnotationDialog(
    blockText: String,
    onDismiss: () -> Unit,
    onSave: (highlightedText: String, note: String?, color: AnnotationColor) -> Unit
) {
    val glassColors = LocalGlassColors.current
    var selectedText by remember(blockText) { mutableStateOf(blockText.take(240)) }
    var noteText by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(AnnotationColor.YELLOW) }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassPanel(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            tintAlpha = 0.75f,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Highlight & Note",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary
                )

                OutlinedTextField(
                    value = selectedText,
                    onValueChange = { selectedText = it },
                    label = { Text("Highlighted text") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnnotationColor.entries.forEach { color ->
                        val isSelected = color == selectedColor
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(color.argbHex))
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.5.dp, glassColors.textPrimary, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { selectedColor = color }
                        )
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Note (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.size(10.dp))
                    Button(
                        onClick = { onSave(selectedText, noteText, selectedColor) },
                        colors = ButtonDefaults.buttonColors(containerColor = glassColors.primaryAccent)
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}
