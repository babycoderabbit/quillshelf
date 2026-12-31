package com.quillshelf.reader.ui.reader

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quillshelf.reader.data.engine.pdf.PdfBitmapRenderer
import com.quillshelf.reader.domain.model.Annotation
import com.quillshelf.reader.domain.model.ProgressIndicatorMode
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.domain.model.document.TextStyleType

@Composable
internal fun ReaderProgressIndicatorBar(
    mode: ProgressIndicatorMode,
    currentPage: Int,
    totalPages: Int,
    progressPercent: Int,
    pageColors: ReaderPageColors
) {
    when (mode) {
        ProgressIndicatorMode.DISABLED -> Unit
        ProgressIndicatorMode.LINE -> {
            val fraction = if (totalPages <= 1) {
                1f
            } else {
                (currentPage.toFloat() / (totalPages - 1).toFloat()).coerceIn(0f, 1f)
            }
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = pageColors.accent,
                trackColor = pageColors.secondaryText.copy(alpha = 0.14f)
            )
        }
        ProgressIndicatorMode.PAGE_NUMBER -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(pageColors.background)
                    .padding(top = 3.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${currentPage + 1} / $totalPages",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Serif,
                        fontSize = 11.sp,
                        lineHeight = 13.sp
                    ),
                    color = pageColors.secondaryText.copy(alpha = 0.72f)
                )
            }
        }
        ProgressIndicatorMode.PERCENTAGE -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(pageColors.background)
                    .padding(top = 3.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$progressPercent%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 13.sp
                    ),
                    color = pageColors.secondaryText.copy(alpha = 0.72f)
                )
            }
        }
    }
}

@Composable
internal fun ReaderBlockView(
    item: ReaderBlockItem,
    blockIndex: Int,
    filePath: String,
    baseFontSizeSp: Float,
    fontFamily: FontFamily,
    textColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    dropCapColor: Color,
    isBookProseMode: Boolean,
    isChapterOpening: Boolean,
    annotations: List<Annotation>,
    activeSelection: ActiveReflowSelection?,
    activeTtsSentenceRange: IntRange? = null,
    zoomScale: Float = 1f,
    flattenedBlocks: List<ReaderBlockItem>,
    visibleBlockRegistry: Map<Long, BlockLayoutEntry>,
    onBlockLayoutUpdated: (Long, BlockLayoutEntry) -> Unit,
    onBlockDisposed: (Long) -> Unit,
    onSelectionStateChanged: (ActiveReflowSelection, (() -> Unit)?) -> Unit,
    onDragLoupeChanged: (Boolean, ReflowDragLoupeState?) -> Unit,
    onClearSelection: () -> Unit
) {
    val block = item.block
    val blockHighlightRanges = remember(block, annotations) {
        val ranges = mutableListOf<BlockHighlightRange>()
        val blockStart = block.startOffset
        val blockEnd = blockStart + block.text.length
        for (annotation in annotations) {
            if (annotation.position.startsWith("bookmark:")) continue
            if (annotation.position.startsWith("pdf_page:")) {
                val pdfPage = annotation.position.removePrefix("pdf_page:").toIntOrNull()
                if (pdfPage != null && block.pdfPageIndex != null && block.pdfPageIndex != pdfPage) {
                    continue
                }
                val idx = block.text.indexOf(annotation.highlightedText)
                if (idx >= 0) {
                    val end = (idx + annotation.highlightedText.length).coerceAtMost(block.text.length)
                    if (idx < end) {
                        ranges.add(BlockHighlightRange(annotation, idx, end))
                    }
                }
                continue
            }
            val sepIdx = annotation.position.indexOf(':')
            val annStart = if (sepIdx > 0) annotation.position.substring(0, sepIdx).toLongOrNull() else null
            val annEnd = if (sepIdx > 0) annotation.position.substring(sepIdx + 1).toLongOrNull() else null
            if (annStart != null && annEnd != null && annEnd > annStart) {
                if (annEnd <= blockStart || annStart >= blockEnd) continue
                val localStart = (annStart - blockStart).toInt().coerceIn(0, block.text.length)
                val localEnd = (annEnd - blockStart).toInt().coerceIn(localStart, block.text.length)
                if (localStart < localEnd) {
                    ranges.add(BlockHighlightRange(annotation, localStart, localEnd))
                }
            }
        }
        ranges
    }

    val chunkKey = remember(item.id, block.startOffset) {
        ReaderPaginator.chunkRegistryKey(item)
    }
    val isInActiveSelectionRange = activeSelection != null &&
        blockIndex in activeSelection.startBlockIndex..activeSelection.endBlockIndex
    val activeLocalRange: Pair<Int, Int>? = if (isInActiveSelectionRange && activeSelection != null && block.text.isNotEmpty()) {
        val chunkGlobalStart = block.startOffset
        val chunkGlobalEnd = block.startOffset + block.text.length
        val selGlobalStart = activeSelection.startBlockItem.block.startOffset + activeSelection.startCharIndex
        val selGlobalEnd = activeSelection.endBlockItem.block.startOffset + activeSelection.endCharIndex
        if (selGlobalEnd > chunkGlobalStart && selGlobalStart < chunkGlobalEnd) {
            val s = (selGlobalStart - chunkGlobalStart).toInt().coerceIn(0, block.text.length)
            val e = (selGlobalEnd - chunkGlobalStart).toInt().coerceIn(s, block.text.length)
            if (s < e) s to e else null
        } else {
            null
        }
    } else {
        null
    }

    val styledText: AnnotatedString = remember(
        block,
        textColor,
        accentColor,
        dropCapColor,
        blockHighlightRanges,
        isBookProseMode,
        isChapterOpening,
        baseFontSizeSp,
        activeLocalRange,
        activeSelection?.existingAnnotation?.id,
        activeTtsSentenceRange
    ) {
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
            if (
                isBookProseMode &&
                isChapterOpening &&
                block.type == BlockType.PARAGRAPH &&
                block.text.isNotEmpty()
            ) {
                val firstNonWsIdx = block.text.indexOfFirst { !it.isWhitespace() }
                if (firstNonWsIdx >= 0) {
                    val codePoint = Character.codePointAt(block.text, firstNonWsIdx)
                    if (Character.isLetter(codePoint)) {
                        val endIdx = (firstNonWsIdx + Character.charCount(codePoint))
                            .coerceAtMost(block.text.length)
                        addStyle(
                            SpanStyle(
                                fontSize = (baseFontSizeSp * 1.55f).sp,
                                fontWeight = FontWeight.Bold,
                                color = dropCapColor
                            ),
                            firstNonWsIdx,
                            endIdx
                        )
                    }
                }
            }
            for (range in blockHighlightRanges) {
                val isTappedHighlight = isInActiveSelectionRange &&
                    activeSelection?.existingAnnotation?.id == range.annotation.id
                addStyle(
                    SpanStyle(
                        background = Color(range.annotation.color.argbHex)
                            .copy(alpha = if (isTappedHighlight) 0.56f else 0.35f)
                    ),
                    range.localStart,
                    range.localEnd
                )
            }
            if (activeLocalRange != null && activeSelection?.existingAnnotation == null) {
                addStyle(
                    SpanStyle(background = accentColor.copy(alpha = 0.28f)),
                    activeLocalRange.first,
                    activeLocalRange.second
                )
            }
            if (activeTtsSentenceRange != null && block.text.isNotEmpty()) {
                val ttsStart = activeTtsSentenceRange.first.coerceIn(0, block.text.length)
                val ttsEnd = (activeTtsSentenceRange.last + 1).coerceIn(ttsStart, block.text.length)
                if (ttsStart < ttsEnd) {
                    addStyle(
                        SpanStyle(
                            background = accentColor.copy(alpha = 0.16f),
                            textDecoration = TextDecoration.Underline
                        ),
                        ttsStart,
                        ttsEnd
                    )
                }
            }
        }
    }

    var textLayoutResult by remember(chunkKey) { mutableStateOf<TextLayoutResult?>(null) }
    var textCoordinates by remember(chunkKey) { mutableStateOf<LayoutCoordinates?>(null) }
    val latestActiveSelection by rememberUpdatedState(activeSelection)
    val latestHighlightRanges by rememberUpdatedState(blockHighlightRanges)
    val latestFlattenedBlocks by rememberUpdatedState(flattenedBlocks)
    val latestRegistry by rememberUpdatedState(visibleBlockRegistry)
    val latestBlockIndex by rememberUpdatedState(blockIndex)
    val latestZoomScale by rememberUpdatedState(zoomScale)
    val latestOnSelectionStateChanged by rememberUpdatedState(onSelectionStateChanged)
    val latestOnDragLoupeChanged by rememberUpdatedState(onDragLoupeChanged)
    val latestOnClearSelection by rememberUpdatedState(onClearSelection)
    val latestOnBlockLayoutUpdated by rememberUpdatedState(onBlockLayoutUpdated)
    val latestOnBlockDisposed by rememberUpdatedState(onBlockDisposed)

    DisposableEffect(chunkKey) {
        onDispose {
            latestOnBlockDisposed(chunkKey)
        }
    }

    LaunchedEffect(chunkKey, blockIndex, textLayoutResult, textCoordinates) {
        val layout = textLayoutResult
        val coords = textCoordinates
        if (layout != null && coords != null && coords.isAttached) {
            latestOnBlockLayoutUpdated(chunkKey, BlockLayoutEntry(item, blockIndex, layout, coords))
        }
    }

    val selectableTextModifier = Modifier
        .onGloballyPositioned { coords ->
            textCoordinates = coords
            val layout = textLayoutResult
            if (layout != null && coords.isAttached) {
                latestOnBlockLayoutUpdated(chunkKey, BlockLayoutEntry(item, latestBlockIndex, layout, coords))
            }
        }
        .pointerInput(chunkKey, block.text) {
            if (block.text.isEmpty()) return@pointerInput
            val touchSlop = viewConfiguration.touchSlop
            val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val downPos = down.position
                val pointerId = down.id
                var movedBeyondSlop = false
                var pointerUpEvent: androidx.compose.ui.input.pointer.PointerInputChange? = null

                val timedOut = withTimeoutOrNull(longPressTimeoutMs) {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) {
                            pointerUpEvent = change
                            break
                        }
                        if ((change.position - downPos).getDistance() > touchSlop) {
                            movedBeyondSlop = true
                            break
                        }
                    }
                    false
                } == null

                val layout = textLayoutResult
                val coords = textCoordinates

                if (pointerUpEvent != null && !movedBeyondSlop && layout != null && coords != null && coords.isAttached) {
                    val tapPos = pointerUpEvent!!.position
                    val currentSel = latestActiveSelection
                    val line = layout.getLineForVerticalPosition(tapPos.y)
                    val isOnTextGlyph = line in 0 until layout.lineCount &&
                        tapPos.x >= layout.getLineLeft(line) - 12f &&
                        tapPos.x <= layout.getLineRight(line) + 12f &&
                        tapPos.y >= layout.getLineTop(line) - 6f &&
                        tapPos.y <= layout.getLineBottom(line) + 6f
                    val tappedChar = if (isOnTextGlyph) {
                        layout.getOffsetForPosition(tapPos).coerceIn(0, (block.text.length - 1).coerceAtLeast(0))
                    } else {
                        -1
                    }

                    if (currentSel != null) {
                        val bIdx = latestBlockIndex
                        val chunkGlobalStart = block.startOffset
                        val selGlobalStart = currentSel.startBlockItem.block.startOffset + currentSel.startCharIndex
                        val selGlobalEnd = currentSel.endBlockItem.block.startOffset + currentSel.endCharIndex
                        val tappedGlobal = if (tappedChar >= 0) chunkGlobalStart + tappedChar else -1L
                        val tappedInsideActive = bIdx in currentSel.startBlockIndex..currentSel.endBlockIndex &&
                            tappedGlobal >= 0L &&
                            tappedGlobal in selGlobalStart until selGlobalEnd
                        if (!tappedInsideActive) {
                            latestOnClearSelection()
                        }
                        pointerUpEvent!!.consume()
                        return@awaitEachGesture
                    }

                    if (tappedChar >= 0) {
                        val hit = latestHighlightRanges.firstOrNull {
                            tappedChar in it.localStart until it.localEnd
                        }
                        if (hit != null) {
                            val bIdx = latestBlockIndex
                            val sel = buildReflowSelection(
                                flattenedBlocks = latestFlattenedBlocks,
                                aItem = item,
                                aBlockIndex = bIdx,
                                aChar = hit.localStart,
                                bItem = item,
                                bBlockIndex = bIdx,
                                bChar = hit.localEnd,
                                registry = latestRegistry,
                                existingAnnotation = hit.annotation
                            )
                            val selectAllAction: () -> Unit = {
                                val fullSel = buildReflowSelection(
                                    flattenedBlocks = latestFlattenedBlocks,
                                    aItem = item,
                                    aBlockIndex = bIdx,
                                    aChar = 0,
                                    bItem = item,
                                    bBlockIndex = bIdx,
                                    bChar = block.text.length,
                                    registry = latestRegistry
                                )
                                latestOnSelectionStateChanged(fullSel, null)
                            }
                            latestOnSelectionStateChanged(sel, selectAllAction)
                            pointerUpEvent!!.consume()
                        }
                    }
                    return@awaitEachGesture
                }

                if (timedOut && !movedBeyondSlop && layout != null && coords != null && coords.isAttached) {
                    val bIdx = latestBlockIndex
                    val anchorChar = layout.getOffsetForPosition(downPos)
                        .coerceIn(0, (block.text.length - 1).coerceAtLeast(0))
                    val (anchorStart, anchorEnd) = findWordBounds(block.text, anchorChar)
                    val selectAllAction: () -> Unit = {
                        val fullSel = buildReflowSelection(
                            flattenedBlocks = latestFlattenedBlocks,
                            aItem = item,
                            aBlockIndex = bIdx,
                            aChar = 0,
                            bItem = item,
                            bBlockIndex = bIdx,
                            bChar = block.text.length,
                            registry = latestRegistry
                        )
                        latestOnSelectionStateChanged(fullSel, null)
                    }
                    val initialSel = buildReflowSelection(
                        flattenedBlocks = latestFlattenedBlocks,
                        aItem = item,
                        aBlockIndex = bIdx,
                        aChar = anchorStart,
                        bItem = item,
                        bBlockIndex = bIdx,
                        bChar = anchorEnd,
                        registry = latestRegistry
                    )
                    latestOnSelectionStateChanged(initialSel, selectAllAction)
                    val initialRootPos = if (coords.isAttached) coords.localToRoot(downPos) else downPos
                    latestOnDragLoupeChanged(
                        true,
                        buildLoupeState(block.text, anchorChar, initialRootPos)
                    )
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            change.consume()
                            if (!change.pressed) break
                            val rootPos = if (coords.isAttached) coords.localToRoot(change.position) else change.position
                            val hit = hitTestBlockAtRoot(rootPos, latestRegistry, latestZoomScale)
                            if (hit != null) {
                                val (targetEntry, dragChar) = hit
                                val (dragStart, dragEnd) = findWordBounds(targetEntry.item.block.text, dragChar)
                                val movingForward = targetEntry.blockIndex > bIdx ||
                                    (targetEntry.blockIndex == bIdx && targetEntry.item.block.startOffset > block.startOffset) ||
                                    (targetEntry.blockIndex == bIdx && targetEntry.item.block.startOffset == block.startOffset && dragEnd >= anchorEnd)
                                val sel = if (movingForward) {
                                    buildReflowSelection(
                                        flattenedBlocks = latestFlattenedBlocks,
                                        aItem = item,
                                        aBlockIndex = bIdx,
                                        aChar = anchorStart,
                                        bItem = targetEntry.item,
                                        bBlockIndex = targetEntry.blockIndex,
                                        bChar = dragEnd,
                                        registry = latestRegistry
                                    )
                                } else {
                                    buildReflowSelection(
                                        flattenedBlocks = latestFlattenedBlocks,
                                        aItem = targetEntry.item,
                                        aBlockIndex = targetEntry.blockIndex,
                                        aChar = dragStart,
                                        bItem = item,
                                        bBlockIndex = bIdx,
                                        bChar = anchorEnd,
                                        registry = latestRegistry
                                    )
                                }
                                latestOnSelectionStateChanged(sel, selectAllAction)
                                latestOnDragLoupeChanged(
                                    true,
                                    buildLoupeState(targetEntry.item.block.text, dragChar, rootPos)
                                )
                            }
                        }
                    } finally {
                        latestOnDragLoupeChanged(false, null)
                    }
                }
            }
        }

    val wrapWithSelectionHandles: @Composable (Modifier, @Composable () -> Unit) -> Unit = { boxMod, content ->
        Box(modifier = boxMod) {
            content()
        }
    }

    when (block.type) {
        BlockType.HEADING_1 -> {
            Spacer(modifier = Modifier.size(if (isBookProseMode) 14.dp else 6.dp))
            wrapWithSelectionHandles(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (isBookProseMode) 10.dp else 0.dp)
            ) {
                Text(
                    text = styledText,
                    fontSize = (baseFontSizeSp * 1.45f).sp,
                    lineHeight = (baseFontSizeSp * 1.85f).sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    color = textColor,
                    textAlign = if (isBookProseMode) TextAlign.Center else TextAlign.Start,
                    onTextLayout = { textLayoutResult = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(selectableTextModifier)
                )
            }
        }
        BlockType.HEADING_2 -> {
            Spacer(modifier = Modifier.size(if (isBookProseMode) 10.dp else 4.dp))
            wrapWithSelectionHandles(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (isBookProseMode) 6.dp else 0.dp)
            ) {
                Text(
                    text = styledText,
                    fontSize = (baseFontSizeSp * 1.25f).sp,
                    lineHeight = (baseFontSizeSp * 1.65f).sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily,
                    color = textColor,
                    textAlign = if (isBookProseMode) TextAlign.Center else TextAlign.Start,
                    onTextLayout = { textLayoutResult = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(selectableTextModifier)
                )
            }
        }
        BlockType.HEADING_3 -> {
            wrapWithSelectionHandles(Modifier.fillMaxWidth()) {
                Text(
                    text = styledText,
                    fontSize = (baseFontSizeSp * 1.12f).sp,
                    lineHeight = (baseFontSizeSp * 1.50f).sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily,
                    color = textColor,
                    onTextLayout = { textLayoutResult = it },
                    modifier = selectableTextModifier
                )
            }
        }
        BlockType.BLOCKQUOTE -> {
            val quoteBarColor = if (textColor.luminance() < 0.5f) {
                accentColor
            } else {
                accentColor.copy(alpha = 0.85f)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(quoteBarColor, RoundedCornerShape(1.5.dp))
                )
                Spacer(modifier = Modifier.width(14.dp))
                wrapWithSelectionHandles(Modifier.weight(1f)) {
                    Text(
                        text = styledText,
                        fontSize = baseFontSizeSp.sp,
                        lineHeight = (baseFontSizeSp * 1.58f).sp,
                        fontStyle = FontStyle.Italic,
                        fontFamily = fontFamily,
                        color = secondaryColor,
                        onTextLayout = { textLayoutResult = it },
                        modifier = selectableTextModifier
                    )
                }
            }
        }
        BlockType.CODE_BLOCK -> {
            wrapWithSelectionHandles(Modifier.padding(start = 8.dp)) {
                Text(
                    text = styledText,
                    fontSize = (baseFontSizeSp * 0.88f).sp,
                    lineHeight = (baseFontSizeSp * 1.35f).sp,
                    fontFamily = FontFamily.Monospace,
                    color = accentColor,
                    onTextLayout = { textLayoutResult = it },
                    modifier = selectableTextModifier
                )
            }
        }
        BlockType.LIST_ITEM -> {
            wrapWithSelectionHandles(Modifier.padding(start = 10.dp)) {
                Text(
                    text = styledText,
                    fontSize = baseFontSizeSp.sp,
                    lineHeight = (baseFontSizeSp * 1.55f).sp,
                    fontFamily = fontFamily,
                    color = textColor,
                    onTextLayout = { textLayoutResult = it },
                    modifier = selectableTextModifier
                )
            }
        }
        BlockType.TABLE -> {
            ReaderTableBlockView(
                rows = block.tableRows,
                baseFontSizeSp = baseFontSizeSp,
                fontFamily = fontFamily,
                textColor = textColor
            )
        }
        BlockType.IMAGE -> {
            val pageIndex = block.imagePageIndex
            val cropRect = block.imageCropRect
            if (pageIndex != null && cropRect != null && filePath.isNotBlank()) {
                val context = LocalContext.current
                val imageBitmap by produceState<android.graphics.Bitmap?>(
                    initialValue = null,
                    key1 = filePath,
                    key2 = pageIndex,
                    key3 = cropRect
                ) {
                    value = PdfBitmapRenderer.renderCroppedImage(
                        context = context,
                        filePath = filePath,
                        pageIndex = pageIndex,
                        cropRect = cropRect,
                        targetWidthPx = 1080
                    )
                }
                val isDarkSurface = textColor.luminance() > 0.5f
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDarkSurface) Color(0xFFDCDFE5) else Color.White,
                    border = BorderStroke(
                        1.dp,
                        textColor.copy(alpha = if (isDarkSurface) 0.24f else 0.14f)
                    ),
                    shadowElevation = if (isDarkSurface) 0.dp else 1.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = imageBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Embedded document image",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 340.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = accentColor
                                )
                            }
                        }
                    }
                }
            }
        }
        BlockType.PARAGRAPH -> {
            val useBookStyle = isBookProseMode && block.text.length > 24
            wrapWithSelectionHandles(Modifier.fillMaxWidth()) {
                Text(
                    text = styledText,
                    style = TextStyle(
                        fontSize = baseFontSizeSp.sp,
                        lineHeight = (baseFontSizeSp * 1.60f).sp,
                        fontFamily = fontFamily,
                        color = textColor,
                        textAlign = if (useBookStyle) TextAlign.Justify else TextAlign.Start,
                        hyphens = if (useBookStyle) Hyphens.Auto else Hyphens.None,
                        lineBreak = if (useBookStyle) LineBreak.Paragraph else LineBreak.Simple,
                        textIndent = if (useBookStyle && !isChapterOpening) {
                            TextIndent(firstLine = (baseFontSizeSp * 1.35f).sp)
                        } else {
                            TextIndent.None
                        }
                    ),
                    onTextLayout = { textLayoutResult = it },
                    modifier = selectableTextModifier
                )
            }
        }
    }
}

@Composable
internal fun ReaderTableBlockView(
    rows: List<List<String>>,
    baseFontSizeSp: Float,
    fontFamily: FontFamily,
    textColor: Color
) {
    if (rows.isEmpty()) return
    val maxCols = rows.maxOf { it.size }.coerceAtLeast(1)
    val needsHorizontalScroll = maxCols >= 3
    val fontScale = (baseFontSizeSp / 16f).coerceAtLeast(0.75f)
    val colWidths = remember(rows, maxCols, fontScale) {
        (0 until maxCols).map { colIdx ->
            val maxLen = rows.maxOfOrNull { row ->
                row.getOrNull(colIdx)?.lines()?.maxOfOrNull { it.length } ?: 0
            } ?: 8
            ((maxLen * 7.5f + 24f) * fontScale).coerceIn(96f * fontScale, 220f * fontScale).dp
        }
    }
    val twoColWeights = remember(rows, maxCols) {
        if (maxCols == 2) {
            val w0 = (rows.maxOfOrNull { it.getOrNull(0)?.length ?: 0 } ?: 8).coerceIn(6, 40).toFloat()
            val w1 = (rows.maxOfOrNull { it.getOrNull(1)?.length ?: 0 } ?: 8).coerceIn(6, 40).toFloat()
            listOf(w0, w1)
        } else {
            emptyList()
        }
    }
    val borderColor = textColor.copy(alpha = 0.22f)
    val headerBg = textColor.copy(alpha = 0.06f)
    val cellFontSize = (baseFontSizeSp * 0.85f).coerceAtLeast(11f).sp
    val cellLineHeight = (baseFontSizeSp * 1.25f).coerceAtLeast(15f).sp

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor)
    ) {
        val tableContent: @Composable () -> Unit = {
            Column(modifier = Modifier.fillMaxWidth()) {
                rows.forEachIndexed { rowIdx, row ->
                    if (rowIdx > 0) {
                        HorizontalDivider(thickness = 1.dp, color = borderColor)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .background(if (rowIdx == 0) headerBg else Color.Transparent)
                    ) {
                        for (colIdx in 0 until maxCols) {
                            if (colIdx > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(1.dp)
                                        .background(borderColor)
                                )
                            }
                            val cellText = row.getOrElse(colIdx) { "" }
                            Box(
                                modifier = Modifier
                                    .then(
                                        when {
                                            needsHorizontalScroll -> Modifier.widthIn(min = colWidths[colIdx])
                                            maxCols == 2 && twoColWeights.size == 2 -> Modifier.weight(twoColWeights[colIdx])
                                            else -> Modifier.weight(1f)
                                        }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = cellText,
                                    style = TextStyle(
                                        fontSize = cellFontSize,
                                        lineHeight = cellLineHeight,
                                        fontWeight = if (rowIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                        fontFamily = fontFamily,
                                        color = textColor,
                                        lineBreak = if (rowIdx == 0) LineBreak.Heading else LineBreak.Simple
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        if (needsHorizontalScroll) {
            Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                tableContent()
            }
        } else {
            tableContent()
        }
    }
}

internal data class BlockHighlightRange(
    val annotation: Annotation,
    val localStart: Int,
    val localEnd: Int
)

internal fun isRealChapterOpeningParagraph(
    block: DocumentBlock,
    previousBlockType: BlockType?
): Boolean {
    if (block.type != BlockType.PARAGRAPH) return false
    if (previousBlockType != BlockType.HEADING_1 && previousBlockType != BlockType.HEADING_2) {
        return false
    }
    val trimmed = block.text.trim()
    if (trimmed.length < 140 || !trimmed.first().isLetter()) return false
    val lower = trimmed.lowercase()
    val nonProsePrefixes = listOf(
        "abstract",
        "summary",
        "copyright",
        "isbn",
        "published",
        "author",
        "by ",
        "contents",
        "table of contents"
    )
    if (nonProsePrefixes.any { lower.startsWith(it) }) return false
    val wordCount = trimmed.split(Regex("\\s+")).size
    return wordCount >= 22
}
