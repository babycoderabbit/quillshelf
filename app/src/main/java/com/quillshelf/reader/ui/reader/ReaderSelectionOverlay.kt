package com.quillshelf.reader.ui.reader

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.quillshelf.reader.domain.model.Annotation
import com.quillshelf.reader.domain.model.AnnotationColor
import kotlin.math.roundToInt

internal data class BlockLayoutEntry(
    val item: ReaderBlockItem,
    val blockIndex: Int,
    val layout: TextLayoutResult,
    val coords: LayoutCoordinates
)

internal data class ReflowDragLoupeState(
    val snippet: String,
    val highlightStart: Int,
    val highlightEnd: Int,
    val anchorInRoot: Offset
)

internal data class ActiveReflowSelection(
    val startBlockItem: ReaderBlockItem,
    val startCharIndex: Int,
    val endBlockItem: ReaderBlockItem,
    val endCharIndex: Int,
    val startBlockIndex: Int,
    val endBlockIndex: Int,
    val selectionBoundsInRoot: Rect,
    val selectedText: String,
    val existingAnnotation: Annotation? = null
) {
    /** Compatibility alias for single-block note / existing highlight flows. */
    val blockItem: ReaderBlockItem
        get() = startBlockItem

    val isMultiBlock: Boolean
        get() = startBlockIndex != endBlockIndex
}

internal fun buildReflowSelection(
    flattenedBlocks: List<ReaderBlockItem>,
    aItem: ReaderBlockItem,
    aBlockIndex: Int,
    aChar: Int,
    bItem: ReaderBlockItem,
    bBlockIndex: Int,
    bChar: Int,
    registry: Map<Long, BlockLayoutEntry>,
    existingAnnotation: Annotation? = null
): ActiveReflowSelection {
    val swap = aBlockIndex > bBlockIndex ||
        (aBlockIndex == bBlockIndex && aItem.block.startOffset > bItem.block.startOffset) ||
        (aBlockIndex == bBlockIndex && aItem.block.startOffset == bItem.block.startOffset && aChar > bChar)
    val sItem = if (swap) bItem else aItem
    val sIdx = if (swap) bBlockIndex else aBlockIndex
    val sCharRaw = if (swap) bChar else aChar
    val eItem = if (swap) aItem else bItem
    val eIdx = if (swap) aBlockIndex else bBlockIndex
    val eCharRaw = if (swap) aChar else bChar

    val sameChunk = sIdx == eIdx && sItem.block.startOffset == eItem.block.startOffset
    val sChar = sCharRaw.coerceIn(0, sItem.block.text.length)
    val eChar = if (sameChunk) {
        eCharRaw.coerceIn(sChar, eItem.block.text.length)
    } else {
        eCharRaw.coerceIn(0, eItem.block.text.length)
    }

    val textParts = mutableListOf<String>()
    for (idx in sIdx..eIdx) {
        val parentBlock = flattenedBlocks.getOrNull(idx)?.block ?: continue
        val blkText = parentBlock.text
        val part = when {
            sameChunk -> sItem.block.text.substring(sChar, eChar)
            sIdx == eIdx -> {
                val gStart = (sItem.block.startOffset - parentBlock.startOffset + sChar)
                    .toInt().coerceIn(0, blkText.length)
                val gEnd = (eItem.block.startOffset - parentBlock.startOffset + eChar)
                    .toInt().coerceIn(gStart, blkText.length)
                blkText.substring(gStart, gEnd)
            }
            idx == sIdx -> {
                val gStart = (sItem.block.startOffset - parentBlock.startOffset + sChar)
                    .toInt().coerceIn(0, blkText.length)
                blkText.substring(gStart)
            }
            idx == eIdx -> {
                val gEnd = (eItem.block.startOffset - parentBlock.startOffset + eChar)
                    .toInt().coerceIn(0, blkText.length)
                blkText.substring(0, gEnd)
            }
            else -> blkText
        }
        val trimmed = part.trim()
        if (trimmed.isNotEmpty()) textParts.add(trimmed)
    }
    val combinedText = textParts.joinToString("\n\n")

    val startEntry = registry[ReaderPaginator.chunkRegistryKey(sItem)]?.takeIf { it.coords.isAttached }
    val endEntry = registry[ReaderPaginator.chunkRegistryKey(eItem)]?.takeIf { it.coords.isAttached }
    val bounds = when {
        startEntry != null && endEntry != null && sameChunk ->
            computeSelectionBoundsInRoot(startEntry.layout, startEntry.coords, sChar, eChar)
        startEntry != null && endEntry != null -> {
            val sb = computeSelectionBoundsInRoot(
                startEntry.layout,
                startEntry.coords,
                sChar,
                sItem.block.text.length
            )
            val eb = computeSelectionBoundsInRoot(
                endEntry.layout,
                endEntry.coords,
                0,
                eChar.coerceAtLeast(1)
            )
            Rect(
                left = minOf(sb.left, eb.left),
                top = minOf(sb.top, eb.top),
                right = maxOf(sb.right, eb.right),
                bottom = maxOf(sb.bottom, eb.bottom)
            )
        }
        startEntry != null ->
            computeSelectionBoundsInRoot(startEntry.layout, startEntry.coords, sChar, sItem.block.text.length)
        endEntry != null ->
            computeSelectionBoundsInRoot(endEntry.layout, endEntry.coords, 0, eChar.coerceAtLeast(1))
        else -> Rect.Zero
    }

    return ActiveReflowSelection(
        startBlockItem = sItem,
        startCharIndex = sChar,
        endBlockItem = eItem,
        endCharIndex = eChar,
        startBlockIndex = sIdx,
        endBlockIndex = eIdx,
        selectionBoundsInRoot = bounds,
        selectedText = combinedText,
        existingAnnotation = existingAnnotation
    )
}

internal fun hitTestBlockAtRoot(
    rootPos: Offset,
    registry: Map<Long, BlockLayoutEntry>,
    zoomScale: Float = 1f
): Pair<BlockLayoutEntry, Int>? {
    val attached = registry.values
        .filter { it.coords.isAttached && it.item.block.text.isNotEmpty() }
    if (attached.isEmpty()) return null
    val safeScale = if (zoomScale > 0.01f) zoomScale else 1f

    val exactMatch = attached.firstOrNull { entry ->
        val top = entry.coords.positionInRoot().y
        val bottom = top + entry.coords.size.height * safeScale
        rootPos.y in top..bottom
    }

    val chosen = exactMatch ?: attached.minByOrNull { entry ->
        val top = entry.coords.positionInRoot().y
        val bottom = top + entry.coords.size.height * safeScale
        when {
            rootPos.y < top -> top - rootPos.y
            rootPos.y > bottom -> rootPos.y - bottom
            else -> 0f
        }
    } ?: return null

    val origin = chosen.coords.positionInRoot()
    val localX = ((rootPos.x - origin.x) / safeScale).coerceIn(0f, chosen.layout.size.width.toFloat())
    val localY = ((rootPos.y - origin.y) / safeScale).coerceIn(0f, chosen.layout.size.height.toFloat())
    val maxIdx = (chosen.item.block.text.length - 1).coerceAtLeast(0)
    val charIdx = chosen.layout.getOffsetForPosition(Offset(localX, localY)).coerceIn(0, maxIdx)
    return chosen to charIdx
}

internal fun buildLoupeState(
    text: String,
    charIndex: Int,
    anchorInRoot: Offset
): ReflowDragLoupeState {
    if (text.isEmpty()) {
        return ReflowDragLoupeState("", 0, 0, anchorInRoot)
    }
    val (wStart, wEnd) = findWordBounds(text, charIndex)
    val contextRadius = 14
    val winStart = (wStart - contextRadius).coerceAtLeast(0)
    val winEnd = (wEnd + contextRadius).coerceAtMost(text.length)
    val rawSlice = text.substring(winStart, winEnd).replace('\n', ' ')
    val prefix = if (winStart > 0) "…" else ""
    val suffix = if (winEnd < text.length) "…" else ""
    val snippet = prefix + rawSlice + suffix
    val hlStart = (prefix.length + (wStart - winStart)).coerceIn(0, snippet.length)
    val hlEnd = (prefix.length + (wEnd - winStart)).coerceIn(hlStart, snippet.length)
    return ReflowDragLoupeState(
        snippet = snippet,
        highlightStart = hlStart,
        highlightEnd = hlEnd,
        anchorInRoot = anchorInRoot
    )
}

@Composable
internal fun ReflowDragLoupeBubble(
    loupe: ReflowDragLoupeState,
    reflowBoxOriginInRoot: Offset,
    viewportWidthPx: Float,
    surfaceColor: Color,
    accentColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var bubbleSize by remember { mutableStateOf(IntSize.Zero) }
    val horizontalPadPx = with(density) { 12.dp.toPx() }
    val aboveFingerPx = with(density) { 68.dp.toPx() }
    val minTopPx = with(density) { 8.dp.toPx() }

    val localX = loupe.anchorInRoot.x - reflowBoxOriginInRoot.x
    val localY = loupe.anchorInRoot.y - reflowBoxOriginInRoot.y
    val maxLeft = (viewportWidthPx - bubbleSize.width - horizontalPadPx).coerceAtLeast(horizontalPadPx)
    val posX = (localX - bubbleSize.width / 2f).coerceIn(horizontalPadPx, maxLeft)
    val posY = (localY - bubbleSize.height - aboveFingerPx).coerceAtLeast(minTopPx)

    val loupeText = remember(loupe.snippet, loupe.highlightStart, loupe.highlightEnd, accentColor) {
        buildAnnotatedString {
            append(loupe.snippet)
            if (loupe.highlightStart < loupe.highlightEnd) {
                addStyle(
                    SpanStyle(
                        background = accentColor.copy(alpha = 0.28f),
                        fontWeight = FontWeight.SemiBold
                    ),
                    loupe.highlightStart,
                    loupe.highlightEnd
                )
            }
        }
    }

    Surface(
        modifier = modifier
            .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
            .onSizeChanged { bubbleSize = it }
            .widthIn(max = 280.dp),
        shape = RoundedCornerShape(18.dp),
        color = surfaceColor,
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.55f)),
        shadowElevation = 12.dp
    ) {
        Text(
            text = loupeText,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 20.sp,
                lineHeight = 26.sp
            ),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}

@Composable
internal fun ReflowTeardropHandleOverlay(
    selection: ActiveReflowSelection,
    visibleBlockRegistry: Map<Long, BlockLayoutEntry>,
    flattenedBlocks: List<ReaderBlockItem>,
    reflowBoxOriginInRoot: Offset,
    viewportWidthPx: Float,
    zoomScale: Float = 1f,
    accentColor: Color,
    onSelectionUpdated: (ActiveReflowSelection) -> Unit,
    onSelectAllUpdated: ((() -> Unit)?) -> Unit,
    onDragLoupeChanged: (Boolean, ReflowDragLoupeState?) -> Unit
) {
    val density = LocalDensity.current
    val handleTouchPx = with(density) { 44.dp.toPx() }
    val handleVisualPx = with(density) { 18.dp.toPx() }
    val handleVisualOffsetPx = with(density) { 2.dp.toPx() }
    val minStartHandleBoxX = -(handleTouchPx - handleVisualPx)
    val maxEndHandleBoxX = (viewportWidthPx - handleVisualPx).coerceAtLeast(0f)

    val latestSelection by rememberUpdatedState(selection)
    val latestRegistry by rememberUpdatedState(visibleBlockRegistry)
    val latestFlattened by rememberUpdatedState(flattenedBlocks)
    val latestZoomScale by rememberUpdatedState(zoomScale)
    val latestOnSelectionUpdated by rememberUpdatedState(onSelectionUpdated)
    val latestOnSelectAllUpdated by rememberUpdatedState(onSelectAllUpdated)
    val latestOnDragLoupeChanged by rememberUpdatedState(onDragLoupeChanged)

    val startEntry = visibleBlockRegistry[ReaderPaginator.chunkRegistryKey(selection.startBlockItem)]
        ?.takeIf { it.coords.isAttached }
    val endEntry = visibleBlockRegistry[ReaderPaginator.chunkRegistryKey(selection.endBlockItem)]
        ?.takeIf { it.coords.isAttached }

    if (startEntry != null && startEntry.item.block.text.isNotEmpty()) {
        val sText = startEntry.item.block.text
        val safeStart = selection.startCharIndex.coerceIn(0, (sText.length - 1).coerceAtLeast(0))
        val startBox = startEntry.layout.getBoundingBox(safeStart)
        val startRootPt = startEntry.coords.localToRoot(Offset(startBox.left, startBox.bottom))
        val handleX = (startRootPt.x - reflowBoxOriginInRoot.x - handleTouchPx + handleVisualOffsetPx)
            .coerceAtLeast(minStartHandleBoxX)
        val handleY = startRootPt.y - reflowBoxOriginInRoot.y - handleVisualOffsetPx
        var startHandleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

        Box(
            contentAlignment = Alignment.TopEnd,
            modifier = Modifier
                .zIndex(5f)
                .absoluteOffset { IntOffset(handleX.roundToInt(), handleY.roundToInt()) }
                .size(44.dp)
                .onGloballyPositioned { startHandleCoords = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        down.consume()
                        val initialSel = latestSelection
                        val fixedItem = initialSel.endBlockItem
                        val fixedBlockIndex = initialSel.endBlockIndex
                        val fixedChar = initialSel.endCharIndex
                        val downRoot = startHandleCoords?.takeIf { it.isAttached }?.localToRoot(down.position)
                            ?: down.position
                        val anchorEntry = latestRegistry[ReaderPaginator.chunkRegistryKey(initialSel.startBlockItem)]
                            ?.takeIf { it.coords.isAttached }
                        val anchorStartBox = anchorEntry?.let {
                            val idx = initialSel.startCharIndex.coerceIn(0, (it.item.block.text.length - 1).coerceAtLeast(0))
                            it.layout.getBoundingBox(idx)
                        }
                        val anchorRootPt = if (anchorEntry != null && anchorStartBox != null) {
                            anchorEntry.coords.localToRoot(
                                Offset(anchorStartBox.left, anchorStartBox.top + anchorStartBox.height * 0.5f)
                            )
                        } else {
                            downRoot
                        }
                        val anchorRootX = anchorRootPt.x
                        val anchorRootY = anchorRootPt.y

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                if (!change.pressed) break
                                val curRoot = startHandleCoords?.takeIf { it.isAttached }?.localToRoot(change.position)
                                    ?: change.position
                                val targetRoot = Offset(
                                    x = anchorRootX + (curRoot.x - downRoot.x),
                                    y = anchorRootY + (curRoot.y - downRoot.y)
                                )
                                val hit = hitTestBlockAtRoot(targetRoot, latestRegistry, latestZoomScale) ?: continue
                                val (entry, rawIdx) = hit
                                val (wordStart, wordEnd) = findWordBounds(entry.item.block.text, rawIdx)
                                val movingAfterFixed = entry.blockIndex > fixedBlockIndex ||
                                    (entry.blockIndex == fixedBlockIndex && entry.item.block.startOffset > fixedItem.block.startOffset) ||
                                    (entry.blockIndex == fixedBlockIndex && entry.item.block.startOffset == fixedItem.block.startOffset && wordStart >= fixedChar)
                                val newSel = if (movingAfterFixed) {
                                    buildReflowSelection(
                                        flattenedBlocks = latestFlattened,
                                        aItem = fixedItem,
                                        aBlockIndex = fixedBlockIndex,
                                        aChar = fixedChar,
                                        bItem = entry.item,
                                        bBlockIndex = entry.blockIndex,
                                        bChar = wordEnd,
                                        registry = latestRegistry
                                    )
                                } else {
                                    buildReflowSelection(
                                        flattenedBlocks = latestFlattened,
                                        aItem = entry.item,
                                        aBlockIndex = entry.blockIndex,
                                        aChar = wordStart,
                                        bItem = fixedItem,
                                        bBlockIndex = fixedBlockIndex,
                                        bChar = fixedChar,
                                        registry = latestRegistry
                                    )
                                }
                                latestOnSelectionUpdated(newSel)
                                val selectAllAction: () -> Unit = {
                                    val fullSel = buildReflowSelection(
                                        flattenedBlocks = latestFlattened,
                                        aItem = entry.item,
                                        aBlockIndex = entry.blockIndex,
                                        aChar = 0,
                                        bItem = entry.item,
                                        bBlockIndex = entry.blockIndex,
                                        bChar = entry.item.block.text.length,
                                        registry = latestRegistry
                                    )
                                    latestOnSelectionUpdated(fullSel)
                                }
                                latestOnSelectAllUpdated(selectAllAction)
                                latestOnDragLoupeChanged(
                                    true,
                                    buildLoupeState(entry.item.block.text, rawIdx, curRoot)
                                )
                            }
                        } finally {
                            latestOnDragLoupeChanged(false, null)
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 2.dp, bottomStart = 12.dp, bottomEnd = 12.dp))
                    .background(accentColor)
                    .border(1.5.dp, Color.White, RoundedCornerShape(topStart = 12.dp, topEnd = 2.dp, bottomStart = 12.dp, bottomEnd = 12.dp))
            )
        }
    }

    if (endEntry != null && endEntry.item.block.text.isNotEmpty()) {
        val eText = endEntry.item.block.text
        val safeEnd = (selection.endCharIndex - 1).coerceIn(0, (eText.length - 1).coerceAtLeast(0))
        val endBox = endEntry.layout.getBoundingBox(safeEnd)
        val endRootPt = endEntry.coords.localToRoot(Offset(endBox.right, endBox.bottom))
        val handleX = (endRootPt.x - reflowBoxOriginInRoot.x - handleVisualOffsetPx)
            .coerceIn(0f, maxEndHandleBoxX)
        val handleY = endRootPt.y - reflowBoxOriginInRoot.y - handleVisualOffsetPx
        var endHandleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

        Box(
            contentAlignment = Alignment.TopStart,
            modifier = Modifier
                .zIndex(5f)
                .absoluteOffset { IntOffset(handleX.roundToInt(), handleY.roundToInt()) }
                .size(44.dp)
                .onGloballyPositioned { endHandleCoords = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        down.consume()
                        val initialSel = latestSelection
                        val fixedItem = initialSel.startBlockItem
                        val fixedBlockIndex = initialSel.startBlockIndex
                        val fixedChar = initialSel.startCharIndex
                        val downRoot = endHandleCoords?.takeIf { it.isAttached }?.localToRoot(down.position)
                            ?: down.position
                        val anchorEntry = latestRegistry[ReaderPaginator.chunkRegistryKey(initialSel.endBlockItem)]
                            ?.takeIf { it.coords.isAttached }
                        val anchorEndBox = anchorEntry?.let {
                            val idx = (initialSel.endCharIndex - 1).coerceIn(0, (it.item.block.text.length - 1).coerceAtLeast(0))
                            it.layout.getBoundingBox(idx)
                        }
                        val anchorRootPt = if (anchorEntry != null && anchorEndBox != null) {
                            anchorEntry.coords.localToRoot(
                                Offset(anchorEndBox.right, anchorEndBox.top + anchorEndBox.height * 0.5f)
                            )
                        } else {
                            downRoot
                        }
                        val anchorRootX = anchorRootPt.x
                        val anchorRootY = anchorRootPt.y

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                if (!change.pressed) break
                                val curRoot = endHandleCoords?.takeIf { it.isAttached }?.localToRoot(change.position)
                                    ?: change.position
                                val targetRoot = Offset(
                                    x = anchorRootX + (curRoot.x - downRoot.x),
                                    y = anchorRootY + (curRoot.y - downRoot.y)
                                )
                                val hit = hitTestBlockAtRoot(targetRoot, latestRegistry, latestZoomScale) ?: continue
                                val (entry, rawIdx) = hit
                                val (wordStart, wordEnd) = findWordBounds(entry.item.block.text, rawIdx)
                                val movingBeforeFixed = entry.blockIndex < fixedBlockIndex ||
                                    (entry.blockIndex == fixedBlockIndex && entry.item.block.startOffset < fixedItem.block.startOffset) ||
                                    (entry.blockIndex == fixedBlockIndex && entry.item.block.startOffset == fixedItem.block.startOffset && wordEnd <= fixedChar)
                                val newSel = if (movingBeforeFixed) {
                                    buildReflowSelection(
                                        flattenedBlocks = latestFlattened,
                                        aItem = entry.item,
                                        aBlockIndex = entry.blockIndex,
                                        aChar = wordStart,
                                        bItem = fixedItem,
                                        bBlockIndex = fixedBlockIndex,
                                        bChar = fixedChar,
                                        registry = latestRegistry
                                    )
                                } else {
                                    buildReflowSelection(
                                        flattenedBlocks = latestFlattened,
                                        aItem = fixedItem,
                                        aBlockIndex = fixedBlockIndex,
                                        aChar = fixedChar,
                                        bItem = entry.item,
                                        bBlockIndex = entry.blockIndex,
                                        bChar = wordEnd,
                                        registry = latestRegistry
                                    )
                                }
                                latestOnSelectionUpdated(newSel)
                                val selectAllAction: () -> Unit = {
                                    val fullSel = buildReflowSelection(
                                        flattenedBlocks = latestFlattened,
                                        aItem = entry.item,
                                        aBlockIndex = entry.blockIndex,
                                        aChar = 0,
                                        bItem = entry.item,
                                        bBlockIndex = entry.blockIndex,
                                        bChar = entry.item.block.text.length,
                                        registry = latestRegistry
                                    )
                                    latestOnSelectionUpdated(fullSel)
                                }
                                latestOnSelectAllUpdated(selectAllAction)
                                latestOnDragLoupeChanged(
                                    true,
                                    buildLoupeState(entry.item.block.text, rawIdx, curRoot)
                                )
                            }
                        } finally {
                            latestOnDragLoupeChanged(false, null)
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 12.dp))
                    .background(accentColor)
                    .border(1.5.dp, Color.White, RoundedCornerShape(topStart = 2.dp, topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 12.dp))
            )
        }
    }
}

internal fun findWordBounds(text: String, charIndex: Int): Pair<Int, Int> {
    if (text.isEmpty()) return 0 to 0
    val clamped = charIndex.coerceIn(0, text.lastIndex)
    val isWordChar: (Char) -> Boolean = { ch -> ch.isLetterOrDigit() || ch == '\'' || ch == '-' }
    if (!isWordChar(text[clamped])) {
        var left = clamped
        while (left > 0 && !isWordChar(text[left])) left--
        var right = clamped
        while (right < text.lastIndex && !isWordChar(text[right])) right++
        val target = when {
            isWordChar(text[right]) -> right
            isWordChar(text[left]) -> left
            else -> return clamped to (clamped + 1).coerceAtMost(text.length)
        }
        return findWordBounds(text, target)
    }
    var start = clamped
    while (start > 0 && isWordChar(text[start - 1])) start--
    var end = clamped + 1
    while (end < text.length && isWordChar(text[end])) end++
    return start to end
}

internal fun computeSelectionBoundsInRoot(
    layout: TextLayoutResult,
    coords: LayoutCoordinates,
    startIndex: Int,
    endIndex: Int
): Rect {
    val textLen = layout.layoutInput.text.length
    if (textLen == 0) {
        val tl = coords.localToRoot(Offset.Zero)
        val br = coords.localToRoot(Offset(coords.size.width.toFloat(), coords.size.height.toFloat()))
        return Rect(left = tl.x, top = tl.y, right = br.x, bottom = br.y)
    }
    val safeStart = startIndex.coerceIn(0, textLen - 1)
    val safeEnd = (endIndex - 1).coerceIn(safeStart, textLen - 1)
    val startBox = layout.getBoundingBox(safeStart)
    val endBox = layout.getBoundingBox(safeEnd)
    val top = minOf(startBox.top, endBox.top)
    val bottom = maxOf(startBox.bottom, endBox.bottom)
    val left = minOf(startBox.left, endBox.left)
    val right = maxOf(startBox.right, endBox.right)
    val tl = coords.localToRoot(Offset(left, top))
    val br = coords.localToRoot(Offset(right, bottom))
    return Rect(left = tl.x, top = tl.y, right = br.x, bottom = br.y)
}

@Composable
internal fun ReflowSelectionFloatingBar(
    existingAnnotation: Annotation?,
    surfaceColor: Color,
    borderColor: Color,
    contentColor: Color,
    secondaryContentColor: Color,
    onSelectColor: (AnnotationColor) -> Unit,
    onCopy: () -> Unit,
    onNote: () -> Unit,
    onDelete: (() -> Unit)?,
    onTranslate: () -> Unit,
    onDictionary: () -> Unit,
    onSelectAll: (() -> Unit)? = null,
    onReadFromHere: (() -> Unit)? = null,
    onAllHighlights: () -> Unit,
    onWebSearch: () -> Unit,
    onShare: () -> Unit,
    onProcessTextApp: ((ExternalLookupHelper.ProcessTextApp) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var moreExpanded by remember { mutableStateOf(false) }
    val processTextApps = remember(moreExpanded) {
        if (moreExpanded && onProcessTextApp != null) ExternalLookupHelper.queryProcessTextApps(context) else emptyList()
    }
    val errorColor = MaterialTheme.colorScheme.error

    Surface(
        modifier = modifier
            .widthIn(max = 380.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        shape = RoundedCornerShape(16.dp),
        color = surfaceColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 10.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Inline highlight color dots + optional Delete for saved highlights
            Row(
                modifier = Modifier.padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnnotationColor.entries.forEach { colorOption ->
                    val isCurrent = existingAnnotation?.color == colorOption
                    val colorLabel = "${colorOption.name.lowercase().replaceFirstChar { it.uppercase() }} highlight"
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .semantics {
                                contentDescription = colorLabel
                                role = Role.RadioButton
                                selected = isCurrent
                            }
                            .clickable { onSelectColor(colorOption) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isCurrent) 24.dp else 20.dp)
                                .clip(CircleShape)
                                .background(Color(colorOption.argbHex))
                                .border(
                                    width = if (isCurrent) 2.5.dp else 1.2.dp,
                                    color = if (isCurrent) contentColor else contentColor.copy(alpha = 0.45f),
                                    shape = CircleShape
                                )
                        )
                    }
                }
                if (onDelete != null) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(22.dp)
                            .background(borderColor)
                    )
                    ReflowBarActionItem(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Delete",
                        tint = errorColor,
                        secondaryTint = errorColor,
                        onClick = onDelete
                    )
                }
            }

            HorizontalDivider(color = borderColor)

            // Compact action strip: Copy, Note, Translate, Dictionary, Select All, More
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ReflowBarActionItem(
                    icon = Icons.Rounded.ContentCopy,
                    label = "Copy",
                    tint = contentColor,
                    secondaryTint = secondaryContentColor,
                    onClick = onCopy
                )
                ReflowBarDivider(borderColor)
                ReflowBarActionItem(
                    icon = Icons.Rounded.EditNote,
                    label = "Note",
                    tint = contentColor,
                    secondaryTint = secondaryContentColor,
                    onClick = onNote
                )
                ReflowBarDivider(borderColor)
                ReflowBarActionItem(
                    icon = Icons.Rounded.Translate,
                    label = "Translate",
                    tint = contentColor,
                    secondaryTint = secondaryContentColor,
                    onClick = onTranslate
                )
                ReflowBarDivider(borderColor)
                ReflowBarActionItem(
                    icon = Icons.Rounded.MenuBook,
                    label = "Dictionary",
                    tint = contentColor,
                    secondaryTint = secondaryContentColor,
                    onClick = onDictionary
                )
                if (onSelectAll != null) {
                    ReflowBarDivider(borderColor)
                    ReflowBarActionItem(
                        icon = Icons.Rounded.SelectAll,
                        label = "Select All",
                        tint = contentColor,
                        secondaryTint = secondaryContentColor,
                        onClick = onSelectAll
                    )
                }
                if (onReadFromHere != null) {
                    ReflowBarDivider(borderColor)
                    ReflowBarActionItem(
                        icon = Icons.Rounded.VolumeUp,
                        label = "Read from here",
                        tint = contentColor,
                        secondaryTint = secondaryContentColor,
                        onClick = onReadFromHere
                    )
                }
                ReflowBarDivider(borderColor)
                Box {
                    ReflowBarActionItem(
                        icon = Icons.Rounded.MoreVert,
                        label = "More",
                        tint = contentColor,
                        secondaryTint = secondaryContentColor,
                        onClick = { moreExpanded = true }
                    )
                    DropdownMenu(
                        expanded = moreExpanded,
                        onDismissRequest = { moreExpanded = false },
                        shape = RoundedCornerShape(14.dp),
                        containerColor = surfaceColor
                    ) {
                        DropdownMenuItem(
                            text = { Text("All Highlights", color = contentColor) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Bookmark, null, tint = contentColor)
                            },
                            onClick = {
                                moreExpanded = false
                                onAllHighlights()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Web Search", color = contentColor) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, null, tint = contentColor)
                            },
                            onClick = {
                                moreExpanded = false
                                onWebSearch()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share", color = contentColor) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Share, null, tint = contentColor)
                            },
                            onClick = {
                                moreExpanded = false
                                onShare()
                            }
                        )
                        if (processTextApps.isNotEmpty() && onProcessTextApp != null) {
                            HorizontalDivider(color = borderColor)
                            processTextApps.forEach { app ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = app.label,
                                            color = contentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            tint = contentColor
                                        )
                                    },
                                    onClick = {
                                        moreExpanded = false
                                        onProcessTextApp(app)
                                    }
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
internal fun ReflowBarActionItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    secondaryTint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            ),
            color = secondaryTint,
            maxLines = 1
        )
    }
}

@Composable
private fun ReflowBarDivider(color: Color) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(24.dp)
            .background(color)
    )
}
