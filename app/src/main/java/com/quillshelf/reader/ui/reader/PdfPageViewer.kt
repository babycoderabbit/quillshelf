package com.quillshelf.reader.ui.reader

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.quillshelf.reader.data.engine.pdf.PdfBitmapRenderer
import com.quillshelf.reader.data.engine.pdf.PdfPageLink
import com.quillshelf.reader.data.engine.pdf.PdfPageWord
import com.quillshelf.reader.domain.model.Annotation
import com.quillshelf.reader.domain.model.AnnotationColor
import com.quillshelf.reader.domain.model.PageFlipStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Native bitmap PDF viewer used for scanned/image-only PDFs and when Original Pages mode
 * is selected. Supports smooth continuous vertical scrolling, horizontal paging, pinch-to-zoom,
 * double-tap zoom, and volume-button page turns.
 */
@Composable
fun PdfPageViewer(
    filePath: String,
    pageCount: Int,
    pageFlipStyle: PageFlipStyle,
    initialPage: Int,
    volumeButtonsFlip: Boolean,
    tapToTurnPages: Boolean = true,
    externalTargetPage: Int?,
    onExternalTargetConsumed: () -> Unit,
    onJumpBackTrack: (fromPage: Int, toPage: Int) -> Unit = { _, _ -> },
    onPageChanged: (Int) -> Unit,
    onTap: () -> Unit,
    annotations: List<Annotation> = emptyList(),
    onHighlightText: (String) -> Unit = {},
    onHighlightTextWithColor: ((String, AnnotationColor) -> Unit)? = null,
    onCopyText: (String) -> Unit = {},
    onAddToDictionary: (String) -> Unit = {},
    onWebSearch: (String) -> Unit = {},
    onTranslateText: (String) -> Unit = {},
    onNote: ((String) -> Unit)? = null,
    activeTtsSpokenText: String? = null,
    activeTtsPageIndex: Int? = null,
    onReadFromHere: ((String, Int) -> Unit)? = null,
    bottomClearanceDp: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val safePageCount = pageCount.coerceAtLeast(1)
    val clampedInitial = initialPage.coerceIn(0, safePageCount - 1)
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val density = LocalDensity.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    DisposableEffect(filePath) {
        onDispose {
            PdfBitmapRenderer.release(filePath)
        }
    }
    val edgeTapPx = with(density) { 48.dp.toPx() }
    val topSafeTapPx = with(density) { 96.dp.toPx() }
    val bottomSafeTapPx = with(density) { 120.dp.toPx() }

    val zoomPrefs = remember(context) {
        context.getSharedPreferences("quillshelf_pdf_zoom", Context.MODE_PRIVATE)
    }
    val zoomKey = remember(filePath) { "zoom_${filePath.hashCode()}" }
    var zoomScale by remember(filePath) {
        mutableFloatStateOf(zoomPrefs.getFloat(zoomKey, 1f).coerceIn(1f, 3.5f))
    }
    val persistZoom: (Float) -> Unit = { scale ->
        zoomPrefs.edit().putFloat(zoomKey, scale.coerceIn(1f, 3.5f)).apply()
    }
    var panOffset by remember(filePath) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var edgeOverscrollX by remember(filePath) { mutableFloatStateOf(0f) }

    var selectedPageIndex by remember { mutableStateOf<Int?>(null) }
    var selectedWordRange by remember { mutableStateOf<IntRange?>(null) }
    var selectedWordsText by remember { mutableStateOf("") }
    var isDraggingHandle by remember { mutableStateOf(false) }
    var selectionTopInRoot by remember { mutableStateOf<Float?>(null) }
    var selectionBottomInRoot by remember { mutableStateOf<Float?>(null) }
    var rootOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var selectionBarHeightPx by remember { mutableIntStateOf(0) }
    var loupePreview by remember { mutableStateOf<PdfLoupePreview?>(null) }
    var loupeBubbleSize by remember { mutableStateOf(IntSize.Zero) }
    var lastLongPressMs by remember { mutableLongStateOf(0L) }

    val clearSelection: () -> Unit = {
        selectedPageIndex = null
        selectedWordRange = null
        selectedWordsText = ""
        selectionTopInRoot = null
        selectionBottomInRoot = null
        isDraggingHandle = false
        loupePreview = null
    }

    val clampPan: (Offset, Float) -> Offset = { offset, scale ->
        if (scale <= 1.02f || viewportSize.width == 0 || viewportSize.height == 0) {
            Offset.Zero
        } else {
            val maxX = (viewportSize.width * (scale - 1f)) / 2f
            val maxY = (viewportSize.height * (scale - 1f)) / 2f
            Offset(
                x = offset.x.coerceIn(-maxX, maxX),
                y = offset.y.coerceIn(-maxY, maxY)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootOriginInRoot = coords.positionInRoot()
            }
    ) {
    when (pageFlipStyle) {
        PageFlipStyle.VERTICAL -> {
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = clampedInitial)
            var suppressPageCallback by remember { mutableStateOf(false) }
            var lastReportedPage by remember(filePath) { mutableIntStateOf(clampedInitial) }
            val currentOnPageChanged by rememberUpdatedState(onPageChanged)
            val currentOnExternalTargetConsumed by rememberUpdatedState(onExternalTargetConsumed)
            val currentSafePageCount by rememberUpdatedState(safePageCount)

            LaunchedEffect(externalTargetPage) {
                val rawTarget = externalTargetPage ?: return@LaunchedEffect
                val target = rawTarget.coerceIn(0, currentSafePageCount - 1)
                if (selectedPageIndex != null && selectedPageIndex != target) {
                    clearSelection()
                }
                panOffset = Offset.Zero
                edgeOverscrollX = 0f
                suppressPageCallback = true
                try {
                    if (listState.firstVisibleItemIndex != target) {
                        listState.scrollToItem(target)
                    }
                } finally {
                    suppressPageCallback = false
                    currentOnExternalTargetConsumed()
                }
                if (lastReportedPage != target) {
                    lastReportedPage = target
                    currentOnPageChanged(target)
                }
            }

            LaunchedEffect(listState) {
                snapshotFlow { listState.firstVisibleItemIndex }
                    .distinctUntilChanged()
                    .collect { idx ->
                        val clamped = idx.coerceIn(0, currentSafePageCount - 1)
                        if (selectedPageIndex != null && selectedPageIndex != clamped) {
                            clearSelection()
                        }
                        if (!suppressPageCallback && clamped != lastReportedPage) {
                            lastReportedPage = clamped
                            currentOnPageChanged(clamped)
                        }
                    }
            }

            DisposableEffect(volumeButtonsFlip, listState, safePageCount) {
                val handler: (Int) -> Boolean = { delta ->
                    val next = (listState.firstVisibleItemIndex + delta).coerceIn(0, safePageCount - 1)
                    if (next != listState.firstVisibleItemIndex) {
                        panOffset = Offset.Zero
                        edgeOverscrollX = 0f
                        coroutineScope.launch { listState.animateScrollToItem(next) }
                        true
                    } else {
                        false
                    }
                }
                if (volumeButtonsFlip) {
                    VolumeKeyPageTurnDispatcher.onVolumePageTurn = handler
                } else if (VolumeKeyPageTurnDispatcher.onVolumePageTurn === handler) {
                    VolumeKeyPageTurnDispatcher.onVolumePageTurn = null
                }
                onDispose {
                    if (VolumeKeyPageTurnDispatcher.onVolumePageTurn === handler) {
                        VolumeKeyPageTurnDispatcher.onVolumePageTurn = null
                    }
                }
            }

            val extraVerticalPaddingDp = if (zoomScale > 1.02f && viewportSize.height > 0) {
                with(density) {
                    ((viewportSize.height * (zoomScale - 1f)) / (2f * zoomScale)).toDp()
                }
            } else {
                0.dp
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .onSizeChanged { viewportSize = it }
                    .twoFingerPinchZoom(
                        getScale = { zoomScale },
                        allowVerticalPassThrough = true,
                        onZoomChange = { newScale, pan ->
                            val zoomChanged = abs(newScale - zoomScale) > 0.001f
                            zoomScale = newScale
                            if (zoomChanged) {
                                persistZoom(newScale)
                            }
                            panOffset = clampPan(
                                Offset(panOffset.x + pan.x, 0f),
                                newScale
                            )
                        },
                        onResetZoom = {
                            zoomScale = 1f
                            persistZoom(1f)
                            panOffset = Offset.Zero
                        },
                        onDoubleTapZoom = {
                            if (zoomScale > 1.05f) {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            } else {
                                zoomScale = 2.0f
                            }
                            persistZoom(zoomScale)
                        },
                        onSingleTap = {
                            if (System.currentTimeMillis() - lastLongPressMs < 450L) {
                                return@twoFingerPinchZoom
                            }
                            if (selectedWordRange != null) {
                                clearSelection()
                            } else {
                                onTap()
                            }
                        }
                    )
            ) {
                LazyColumn(
                    state = listState,
                    userScrollEnabled = !isDraggingHandle,
                    contentPadding = PaddingValues(
                        horizontal = 0.dp,
                        vertical = 48.dp + extraVerticalPaddingDp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panOffset.x
                            translationY = 0f
                        }
                ) {
                    items(count = safePageCount, key = { it }) { pageIndex ->
                        PdfRenderedPageItem(
                            filePath = filePath,
                            pageIndex = pageIndex,
                            zoomScale = zoomScale,
                            annotations = annotations,
                            activeTtsSpokenText = if (pageIndex == activeTtsPageIndex) activeTtsSpokenText else null,
                            selectedWordRange = if (selectedPageIndex == pageIndex) selectedWordRange else null,
                            onSelectWords = { range, text ->
                                lastLongPressMs = System.currentTimeMillis()
                                selectedPageIndex = pageIndex
                                selectedWordRange = range
                                selectedWordsText = text
                            },
                            onDraggingHandleChanged = { dragging ->
                                isDraggingHandle = dragging
                                if (!dragging) loupePreview = null
                            },
                            onLoupePreviewChanged = { loupePreview = it },
                            onSelectionTopInRoot = { topY -> selectionTopInRoot = topY },
                            onSelectionBottomInRoot = { bottomY -> selectionBottomInRoot = bottomY },
                            onLinkClick = { link ->
                                val target = link.targetPage
                                if (target != null && target in 0 until safePageCount) {
                                    onJumpBackTrack(listState.firstVisibleItemIndex, target)
                                    panOffset = Offset.Zero
                                    edgeOverscrollX = 0f
                                    coroutineScope.launch {
                                        suppressPageCallback = true
                                        try {
                                            listState.animateScrollToItem(target)
                                        } finally {
                                            suppressPageCallback = false
                                        }
                                        if (lastReportedPage != target) {
                                            lastReportedPage = target
                                            currentOnPageChanged(target)
                                        }
                                    }
                                } else if (!link.externalUri.isNullOrBlank()) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(link.externalUri))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        PageFlipStyle.HORIZONTAL -> {
            val pagerState = rememberPagerState(
                initialPage = clampedInitial,
                pageCount = { safePageCount }
            )
            var suppressPageCallback by remember { mutableStateOf(false) }
            var lastReportedPage by remember(filePath) { mutableIntStateOf(clampedInitial) }
            val currentOnPageChanged by rememberUpdatedState(onPageChanged)
            val currentOnExternalTargetConsumed by rememberUpdatedState(onExternalTargetConsumed)
            val currentSafePageCount by rememberUpdatedState(safePageCount)

            LaunchedEffect(externalTargetPage) {
                val rawTarget = externalTargetPage ?: return@LaunchedEffect
                val target = rawTarget.coerceIn(0, currentSafePageCount - 1)
                if (selectedPageIndex != null && selectedPageIndex != target) {
                    clearSelection()
                }
                panOffset = Offset.Zero
                edgeOverscrollX = 0f
                suppressPageCallback = true
                try {
                    if (pagerState.currentPage != target) {
                        pagerState.scrollToPage(target)
                    }
                } finally {
                    suppressPageCallback = false
                    currentOnExternalTargetConsumed()
                }
                if (lastReportedPage != target) {
                    lastReportedPage = target
                    currentOnPageChanged(target)
                }
            }

            LaunchedEffect(pagerState) {
                snapshotFlow { pagerState.currentPage }
                    .distinctUntilChanged()
                    .collect { idx ->
                        val clamped = idx.coerceIn(0, currentSafePageCount - 1)
                        if (selectedPageIndex != null && selectedPageIndex != clamped) {
                            clearSelection()
                        }
                        if (!suppressPageCallback && clamped != lastReportedPage) {
                            lastReportedPage = clamped
                            currentOnPageChanged(clamped)
                        }
                    }
            }

            DisposableEffect(volumeButtonsFlip, pagerState, safePageCount) {
                val handler: (Int) -> Boolean = { delta ->
                    val next = (pagerState.currentPage + delta).coerceIn(0, safePageCount - 1)
                    if (next != pagerState.currentPage) {
                        panOffset = Offset.Zero
                        edgeOverscrollX = 0f
                        coroutineScope.launch { pagerState.animateScrollToPage(next) }
                        true
                    } else {
                        false
                    }
                }
                if (volumeButtonsFlip) {
                    VolumeKeyPageTurnDispatcher.onVolumePageTurn = handler
                } else if (VolumeKeyPageTurnDispatcher.onVolumePageTurn === handler) {
                    VolumeKeyPageTurnDispatcher.onVolumePageTurn = null
                }
                onDispose {
                    if (VolumeKeyPageTurnDispatcher.onVolumePageTurn === handler) {
                        VolumeKeyPageTurnDispatcher.onVolumePageTurn = null
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .onSizeChanged { viewportSize = it }
                    .twoFingerPinchZoom(
                        getScale = { zoomScale },
                        onZoomChange = { newScale, pan ->
                            val wasZoomed = zoomScale > 1.04f
                            val zoomChanged = abs(newScale - zoomScale) > 0.001f
                            zoomScale = newScale
                            if (zoomChanged) {
                                persistZoom(newScale)
                            }
                            if (newScale <= 1.02f || viewportSize.width == 0) {
                                panOffset = Offset.Zero
                                edgeOverscrollX = 0f
                            } else {
                                val maxX = (viewportSize.width * (newScale - 1f)) / 2f
                                val rawX = panOffset.x + pan.x
                                val clamped = clampPan(panOffset + pan, newScale)
                                panOffset = clamped

                                // Allow horizontal page turn when zoomed & swiping past left/right edge
                                if (wasZoomed && abs(pan.x) > abs(pan.y) * 1.2f) {
                                    if (rawX > maxX + 1f && pagerState.currentPage > 0) {
                                        edgeOverscrollX += (rawX - maxX)
                                        if (edgeOverscrollX > 72f) {
                                            edgeOverscrollX = 0f
                                            panOffset = Offset.Zero
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                                            }
                                        }
                                    } else if (rawX < -maxX - 1f && pagerState.currentPage < safePageCount - 1) {
                                        edgeOverscrollX += (rawX + maxX)
                                        if (edgeOverscrollX < -72f) {
                                            edgeOverscrollX = 0f
                                            panOffset = Offset.Zero
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(safePageCount - 1))
                                            }
                                        }
                                    } else {
                                        edgeOverscrollX = 0f
                                    }
                                } else {
                                    edgeOverscrollX = 0f
                                }
                            }
                        },
                        onResetZoom = {
                            zoomScale = 1f
                            persistZoom(1f)
                            panOffset = Offset.Zero
                            edgeOverscrollX = 0f
                        },
                        onDoubleTapZoom = {
                            if (zoomScale > 1.05f) {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            } else {
                                zoomScale = 2.0f
                            }
                            persistZoom(zoomScale)
                            edgeOverscrollX = 0f
                        },
                        onSingleTap = { tapOffset ->
                            if (System.currentTimeMillis() - lastLongPressMs < 450L) {
                                return@twoFingerPinchZoom
                            }
                            if (selectedWordRange != null) {
                                clearSelection()
                            } else {
                                val w = viewportSize.width.toFloat()
                                val h = viewportSize.height.toFloat()
                                val inSafeVerticalBand = tapOffset.y in topSafeTapPx..(h - bottomSafeTapPx)
                                if (tapToTurnPages && zoomScale <= 1.04f && w > edgeTapPx * 2.5f && inSafeVerticalBand) {
                                    when {
                                        tapOffset.x <= edgeTapPx -> {
                                            val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                            if (prev != pagerState.currentPage) {
                                                coroutineScope.launch { pagerState.animateScrollToPage(prev) }
                                            }
                                        }
                                        tapOffset.x >= w - edgeTapPx -> {
                                            val next = (pagerState.currentPage + 1).coerceAtMost(safePageCount - 1)
                                            if (next != pagerState.currentPage) {
                                                coroutineScope.launch { pagerState.animateScrollToPage(next) }
                                            }
                                        }
                                        else -> onTap()
                                    }
                                } else {
                                    onTap()
                                }
                            }
                        }
                    )
            ) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !isDraggingHandle && zoomScale <= 1.04f,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panOffset.x
                            translationY = panOffset.y
                        }
                ) { pageIndex ->
                    val pageMinHeightDp = with(density) {
                        (viewportSize.height.toFloat() / density.density)
                            .coerceAtLeast(0f)
                            .dp
                    }
                    val vPadding = if (isLandscape) 8.dp else 24.dp
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = pageMinHeightDp)
                                .padding(horizontal = 0.dp, vertical = vPadding),
                            contentAlignment = if (isLandscape) Alignment.TopCenter else Alignment.Center
                        ) {
                            PdfRenderedPageItem(
                                filePath = filePath,
                                pageIndex = pageIndex,
                                zoomScale = zoomScale,
                                annotations = annotations,
                                activeTtsSpokenText = if (pageIndex == activeTtsPageIndex) activeTtsSpokenText else null,
                                selectedWordRange = if (selectedPageIndex == pageIndex) selectedWordRange else null,
                                onSelectWords = { range, text ->
                                    lastLongPressMs = System.currentTimeMillis()
                                    selectedPageIndex = pageIndex
                                    selectedWordRange = range
                                    selectedWordsText = text
                                },
                                onDraggingHandleChanged = { dragging ->
                                    isDraggingHandle = dragging
                                    if (!dragging) loupePreview = null
                                },
                                onLoupePreviewChanged = { loupePreview = it },
                                onSelectionTopInRoot = { topY -> selectionTopInRoot = topY },
                                onSelectionBottomInRoot = { bottomY -> selectionBottomInRoot = bottomY },
                                onLinkClick = { link ->
                                    val target = link.targetPage
                                    if (target != null && target in 0 until safePageCount) {
                                        onJumpBackTrack(pagerState.currentPage, target)
                                        panOffset = Offset.Zero
                                        edgeOverscrollX = 0f
                                        coroutineScope.launch {
                                            suppressPageCallback = true
                                            try {
                                                pagerState.animateScrollToPage(target)
                                            } finally {
                                                suppressPageCallback = false
                                            }
                                            if (lastReportedPage != target) {
                                                lastReportedPage = target
                                                currentOnPageChanged(target)
                                            }
                                        }
                                    } else if (!link.externalUri.isNullOrBlank()) {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(link.externalUri))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    val activeLoupe = loupePreview
    if (isDraggingHandle && activeLoupe != null && activeLoupe.targetWord.isNotBlank()) {
        val bubbleW = if (loupeBubbleSize.width > 0) loupeBubbleSize.width.toFloat() else with(density) { 180.dp.toPx() }
        val bubbleH = if (loupeBubbleSize.height > 0) loupeBubbleSize.height.toFloat() else with(density) { 46.dp.toPx() }
        val sideMarginPx = with(density) { 12.dp.toPx() }
        val loupeLiftPx = with(density) { 58.dp.toPx() }
        val minLoupeTopPx = with(density) { 16.dp.toPx() }
        val localAnchorX = activeLoupe.anchorInRoot.x - rootOriginInRoot.x
        val localAnchorY = activeLoupe.anchorInRoot.y - rootOriginInRoot.y
        val maxX = (viewportSize.width.toFloat() - bubbleW - sideMarginPx).coerceAtLeast(sideMarginPx)
        val loupeX = (localAnchorX - bubbleW * 0.5f).coerceIn(sideMarginPx, maxX)
        val loupeY = (localAnchorY - bubbleH - loupeLiftPx).coerceAtLeast(minLoupeTopPx)
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(loupeX.roundToInt(), loupeY.roundToInt()) }
                .widthIn(max = 280.dp)
                .onSizeChanged { loupeBubbleSize = it }
                .zIndex(5f),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFFFFFFF),
            border = BorderStroke(1.dp, Color(0x26000000)),
            shadowElevation = 10.dp
        ) {
            Text(
                text = buildAnnotatedString {
                    if (activeLoupe.beforeContext.isNotEmpty()) {
                        withStyle(SpanStyle(color = Color(0xFF4B5563))) {
                            append(activeLoupe.beforeContext)
                            append(" ")
                        }
                    }
                    withStyle(
                        SpanStyle(
                            color = Color(0xFF1D4ED8),
                            fontWeight = FontWeight.Bold,
                            background = Color(0x263B82F6)
                        )
                    ) {
                        append(activeLoupe.targetWord)
                    }
                    if (activeLoupe.afterContext.isNotEmpty()) {
                        withStyle(SpanStyle(color = Color(0xFF4B5563))) {
                            append(" ")
                            append(activeLoupe.afterContext)
                        }
                    }
                },
                fontSize = 18.sp,
                lineHeight = 22.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
            )
        }
    }

    if (!isDraggingHandle && selectedWordsText.isNotBlank()) {
        val barHeightPx = if (selectionBarHeightPx > 0) {
            selectionBarHeightPx.toFloat()
        } else {
            with(density) { 104.dp.toPx() }
        }
        val aboveGapPx = with(density) { 24.dp.toPx() }
        val belowGapPx = with(density) { 34.dp.toPx() }
        val minTopPx = with(density) { 56.dp.toPx() }
        val rootTopInRoot = rootOriginInRoot.y
        val localTop = (selectionTopInRoot ?: (rootTopInRoot + 180f)) - rootTopInRoot
        val localBottom = (selectionBottomInRoot ?: (localTop + 30f)) - rootTopInRoot
        val bottomClearancePx = with(density) { bottomClearanceDp.toPx() }
        val maxBottom = (viewportSize.height.toFloat() - barHeightPx - bottomClearancePx).coerceAtLeast(minTopPx)
        val anchorY = if (localTop - barHeightPx - aboveGapPx >= minTopPx) {
            localTop - barHeightPx - aboveGapPx
        } else {
            (localBottom + belowGapPx).coerceIn(minTopPx, maxBottom)
        }
        TextSelectionActionBar(
            selectedText = selectedWordsText,
            onHighlight = {
                val text = selectedWordsText
                clearSelection()
                onHighlightText(text)
            },
            onHighlightWithColor = if (onHighlightTextWithColor != null) {
                { color ->
                    val text = selectedWordsText
                    clearSelection()
                    onHighlightTextWithColor(text, color)
                }
            } else {
                null
            },
            onNote = if (onNote != null) {
                {
                    val text = selectedWordsText
                    clearSelection()
                    onNote(text)
                }
            } else {
                null
            },
            onCopy = {
                val text = selectedWordsText
                clearSelection()
                onCopyText(text)
            },
            onDictionary = {
                val text = selectedWordsText
                clearSelection()
                onAddToDictionary(text)
            },
            onWebSearch = {
                val text = selectedWordsText
                clearSelection()
                onWebSearch(text)
            },
            onTranslate = {
                val text = selectedWordsText
                clearSelection()
                onTranslateText(text)
            },
            onReadFromHere = if (onReadFromHere != null && selectedPageIndex != null) {
                {
                    val text = selectedWordsText
                    val pageIdx = selectedPageIndex!!
                    clearSelection()
                    onReadFromHere(text, pageIdx)
                }
            } else {
                null
            },
            onDismiss = clearSelection,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, anchorY.roundToInt()) }
                .onSizeChanged { size ->
                    if (size.height > 0 && size.height != selectionBarHeightPx) {
                        selectionBarHeightPx = size.height
                    }
                }
                .padding(horizontal = 12.dp)
                .zIndex(4f)
        )
    }
    }
}

private data class PdfLoupePreview(
    val beforeContext: String,
    val targetWord: String,
    val afterContext: String,
    val anchorInRoot: Offset
)

private fun buildPdfLoupePreview(
    words: List<PdfPageWord>,
    wordIndex: Int,
    anchorInRoot: Offset
): PdfLoupePreview {
    val safeIdx = wordIndex.coerceIn(0, words.lastIndex)
    val beforeStart = (safeIdx - 2).coerceAtLeast(0)
    val afterEnd = (safeIdx + 2).coerceAtMost(words.lastIndex)
    val before = if (beforeStart < safeIdx) {
        words.subList(beforeStart, safeIdx).joinToString(" ") { it.text }
    } else {
        ""
    }
    val after = if (safeIdx < afterEnd) {
        words.subList(safeIdx + 1, afterEnd + 1).joinToString(" ") { it.text }
    } else {
        ""
    }
    return PdfLoupePreview(
        beforeContext = before,
        targetWord = words[safeIdx].text,
        afterContext = after,
        anchorInRoot = anchorInRoot
    )
}

private val NON_ALNUM_REGEX = Regex("[^a-z0-9]")
private val WHITESPACE_REGEX = Regex("\\s+")

internal fun resolvePdfZoomRenderWidthTier(baseWidthPx: Int, zoomScale: Float): Int {
    val cappedBase = baseWidthPx.coerceIn(320, 2048)
    val highTier = 2048.coerceAtLeast(cappedBase)
    return if (zoomScale > 1.5f) highTier else cappedBase
}

private fun findWordAt(words: List<PdfPageWord>, xFrac: Float, yFrac: Float): Int? {
    val exact = words.indexOfFirst { w ->
        xFrac in (w.leftFrac - 0.012f)..(w.rightFrac + 0.012f) &&
            yFrac in (w.topFrac - 0.012f)..(w.bottomFrac + 0.012f)
    }
    if (exact >= 0) return exact
    return findNearestWord(words, xFrac, yFrac).takeIf { words.isNotEmpty() }
}

private fun findNearestWord(words: List<PdfPageWord>, xFrac: Float, yFrac: Float): Int {
    if (words.isEmpty()) return 0
    var bestIdx = 0
    var bestDist = Float.MAX_VALUE
    for (i in words.indices) {
        val w = words[i]
        val cx = (w.leftFrac + w.rightFrac) * 0.5f
        val cy = (w.topFrac + w.bottomFrac) * 0.5f
        val dx = cx - xFrac
        val dy = (cy - yFrac) * 1.4f
        val dist = dx * dx + dy * dy
        if (dist < bestDist) {
            bestDist = dist
            bestIdx = i
        }
    }
    return bestIdx
}

private fun findTtsWordMatchRange(
    pageWords: List<PdfPageWord>,
    spokenText: String
): IntRange? {
    if (pageWords.isEmpty() || spokenText.isBlank()) return null
    val queryTokens = spokenText
        .split(WHITESPACE_REGEX)
        .map { it.lowercase().replace(NON_ALNUM_REGEX, "") }
        .filter { it.isNotEmpty() }
    if (queryTokens.isEmpty()) return null
    val normalizedPageWords = pageWords.map {
        it.text.lowercase().replace(NON_ALNUM_REGEX, "")
    }
    if (queryTokens.size <= normalizedPageWords.size) {
        for (start in 0..(normalizedPageWords.size - queryTokens.size)) {
            var matched = true
            for (offset in queryTokens.indices) {
                if (normalizedPageWords[start + offset] != queryTokens[offset]) {
                    matched = false
                    break
                }
            }
            if (matched) {
                return start until (start + queryTokens.size)
            }
        }
    }
    // Fallback: match the longest leading prefix of at least 2 tokens
    val maxPrefix = minOf(queryTokens.size, normalizedPageWords.size)
    for (len in maxPrefix downTo 2) {
        for (start in 0..(normalizedPageWords.size - len)) {
            var matched = true
            for (offset in 0 until len) {
                if (normalizedPageWords[start + offset] != queryTokens[offset]) {
                    matched = false
                    break
                }
            }
            if (matched) {
                return start until (start + len)
            }
        }
    }
    return null
}

@Composable
private fun PdfRenderedPageItem(
    filePath: String,
    pageIndex: Int,
    zoomScale: Float = 1f,
    annotations: List<Annotation>,
    activeTtsSpokenText: String? = null,
    selectedWordRange: IntRange?,
    onSelectWords: (IntRange, String) -> Unit,
    onDraggingHandleChanged: (Boolean) -> Unit,
    onLoupePreviewChanged: (PdfLoupePreview?) -> Unit,
    onSelectionTopInRoot: (Float) -> Unit,
    onSelectionBottomInRoot: (Float) -> Unit,
    onLinkClick: (PdfPageLink) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        val baseWidthPx = with(density) {
            (maxWidth.toPx() * 1.35f).toInt().coerceIn(600, 2000)
        }
        val desiredWidthPx = resolvePdfZoomRenderWidthTier(baseWidthPx, zoomScale)
        var targetWidthPx by remember(filePath, pageIndex, baseWidthPx) {
            mutableIntStateOf(baseWidthPx)
        }
        LaunchedEffect(desiredWidthPx, zoomScale) {
            if (desiredWidthPx == targetWidthPx) {
                return@LaunchedEffect
            }
            if (desiredWidthPx > targetWidthPx) {
                delay(180L)
                targetWidthPx = desiredWidthPx
            } else if (zoomScale <= 1.2f) {
                delay(180L)
                targetWidthPx = desiredWidthPx
            }
        }
        val bitmap by produceState<Bitmap?>(
            initialValue = null,
            key1 = filePath,
            key2 = pageIndex,
            key3 = targetWidthPx
        ) {
            val rendered = PdfBitmapRenderer.renderPage(
                context = context,
                filePath = filePath,
                pageIndex = pageIndex,
                targetWidthPx = targetWidthPx
            )
            if (rendered != null) {
                value = rendered
            }
        }
        val pageLinks by produceState<List<PdfPageLink>>(
            initialValue = emptyList(),
            key1 = filePath,
            key2 = pageIndex
        ) {
            value = PdfBitmapRenderer.getPageLinks(
                context = context,
                filePath = filePath,
                pageIndex = pageIndex
            )
        }
        val pageWords by produceState<List<PdfPageWord>>(
            initialValue = emptyList(),
            key1 = filePath,
            key2 = pageIndex
        ) {
            value = PdfBitmapRenderer.getPageWords(
                context = context,
                filePath = filePath,
                pageIndex = pageIndex
            )
        }

        val currentBitmap = bitmap
        if (currentBitmap != null && !currentBitmap.isRecycled) {
            val aspect = currentBitmap.height.toFloat() / currentBitmap.width.coerceAtLeast(1).toFloat()
            val pageWidthPx = with(density) { maxWidth.toPx() }
            val pageHeightPx = pageWidthPx * aspect
            var pageLayoutCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { pageLayoutCoords = it }
                    .pointerInput(pageIndex, pageWords, pageWidthPx, pageHeightPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (pageWords.isEmpty() || pageWidthPx <= 0f || pageHeightPx <= 0f) return@awaitEachGesture
                            val startPos = down.position
                            var cancelled = false
                            val deadline = System.currentTimeMillis() + viewConfiguration.longPressTimeoutMillis
                            while (System.currentTimeMillis() < deadline) {
                                val event = withTimeoutOrNull(40L) { awaitPointerEvent() }
                                if (event != null) {
                                    if (event.changes.count { it.pressed } != 1) {
                                        cancelled = true
                                        break
                                    }
                                    val ch = event.changes.first()
                                    if (!ch.pressed || (ch.position - startPos).getDistance() > viewConfiguration.touchSlop) {
                                        cancelled = true
                                        break
                                    }
                                }
                            }
                            if (!cancelled) {
                                val xFrac = (startPos.x / pageWidthPx).coerceIn(0f, 1f)
                                val yFrac = (startPos.y / pageHeightPx).coerceIn(0f, 1f)
                                val hitIdx = findWordAt(pageWords, xFrac, yFrac)
                                if (hitIdx != null) {
                                    onSelectWords(hitIdx..hitIdx, pageWords[hitIdx].text)
                                }
                                // Consume remaining pointer-up events so parent onSingleTap
                                // does not immediately dismiss the newly created selection.
                                do {
                                    val ev = awaitPointerEvent()
                                    ev.changes.forEach { it.consume() }
                                } while (ev.changes.any { it.pressed })
                            }
                        }
                    }
            ) {
                Image(
                    bitmap = currentBitmap.asImageBitmap(),
                    contentDescription = "Page ${pageIndex + 1}",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth()
                )
                // Draw saved highlight annotations directly over matching PDF words for this page
                if (annotations.isNotEmpty() && pageWords.isNotEmpty()) {
                    val highlightMatches = remember(pageIndex, pageWords, annotations) {
                        val pagePrefix = "pdf_page:$pageIndex"
                        val normalizedPageWords = pageWords.map {
                            it.text.lowercase().replace(NON_ALNUM_REGEX, "")
                        }
                        val matches = mutableListOf<Pair<IntRange, Color>>()
                        for (annotation in annotations) {
                            val pos = annotation.position
                            if (pos.startsWith("bookmark:")) continue
                            val isThisPdfPage = pos == pagePrefix || pos.startsWith("$pagePrefix:")
                            if (pos.startsWith("pdf_page:") && !isThisPdfPage) continue
                            val isOffsetRange = !pos.startsWith("pdf_page:") &&
                                pos.substringBefore(':').toLongOrNull() != null &&
                                pos.substringAfter(':', "").toLongOrNull() != null
                            if (!isThisPdfPage && !isOffsetRange) {
                                continue
                            }
                            val queryTokens = annotation.highlightedText
                                .split(WHITESPACE_REGEX)
                                .map { it.lowercase().replace(NON_ALNUM_REGEX, "") }
                                .filter { it.isNotEmpty() }
                            if (queryTokens.isEmpty() || queryTokens.size > normalizedPageWords.size) continue
                            val matchColor = Color(annotation.color.argbHex).copy(alpha = 0.36f)
                            for (start in 0..(normalizedPageWords.size - queryTokens.size)) {
                                var matched = true
                                for (offset in queryTokens.indices) {
                                    if (normalizedPageWords[start + offset] != queryTokens[offset]) {
                                        matched = false
                                        break
                                    }
                                }
                                if (matched) {
                                    matches.add((start until (start + queryTokens.size)) to matchColor)
                                    break
                                }
                            }
                        }
                        matches
                    }
                    highlightMatches.forEach { (range, matchColor) ->
                        for (idx in range) {
                            val w = pageWords[idx]
                            val leftPx = (w.leftFrac * pageWidthPx).roundToInt()
                            val topPx = (w.topFrac * pageHeightPx).roundToInt()
                            val wDp = with(density) { ((w.rightFrac - w.leftFrac) * pageWidthPx).coerceAtLeast(6f).toDp() }
                            val hDp = with(density) { ((w.bottomFrac - w.topFrac) * pageHeightPx).coerceAtLeast(10f).toDp() }
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(leftPx, topPx) }
                                    .size(width = wDp, height = hDp)
                                    .background(matchColor, RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }
                // Highlight actively spoken TTS sentence directly on Original PDF page
                if (!activeTtsSpokenText.isNullOrBlank() && pageWords.isNotEmpty()) {
                    val ttsRange = remember(pageIndex, pageWords, activeTtsSpokenText) {
                        findTtsWordMatchRange(pageWords, activeTtsSpokenText)
                    }
                    if (ttsRange != null) {
                        val ttsFill = Color(0x281E3A5F)
                        val ttsRule = Color(0xAA1E3A5F)
                        for (idx in ttsRange) {
                            val w = pageWords[idx]
                            val leftPx = (w.leftFrac * pageWidthPx).roundToInt()
                            val topPx = (w.topFrac * pageHeightPx).roundToInt()
                            val wDp = with(density) { ((w.rightFrac - w.leftFrac) * pageWidthPx).coerceAtLeast(6f).toDp() }
                            val hDp = with(density) { ((w.bottomFrac - w.topFrac) * pageHeightPx).coerceAtLeast(10f).toDp() }
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(leftPx, topPx) }
                                    .size(width = wDp, height = hDp)
                                    .background(ttsFill, RoundedCornerShape(2.dp))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .heightIn(min = 1.5.dp)
                                        .background(ttsRule)
                                )
                            }
                        }
                    }
                }
                if (selectedWordRange != null && pageWords.isNotEmpty()) {
                    val safeStart = selectedWordRange.first.coerceIn(0, pageWords.lastIndex)
                    val safeEnd = selectedWordRange.last.coerceIn(safeStart, pageWords.lastIndex)
                    val currentRangeState by rememberUpdatedState(selectedWordRange)
                    val currentOnSelectWords by rememberUpdatedState(onSelectWords)
                    val currentOnDraggingChanged by rememberUpdatedState(onDraggingHandleChanged)
                    val currentOnLoupeChanged by rememberUpdatedState(onLoupePreviewChanged)

                    for (idx in safeStart..safeEnd) {
                        val w = pageWords[idx]
                        val leftPx = (w.leftFrac * pageWidthPx).roundToInt()
                        val topPx = (w.topFrac * pageHeightPx).roundToInt()
                        val wDp = with(density) { ((w.rightFrac - w.leftFrac) * pageWidthPx).coerceAtLeast(6f).toDp() }
                        val hDp = with(density) { ((w.bottomFrac - w.topFrac) * pageHeightPx).coerceAtLeast(10f).toDp() }
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(leftPx, topPx) }
                                .size(width = wDp, height = hDp)
                                .then(
                                    if (idx == safeStart || idx == safeEnd) {
                                        Modifier.onGloballyPositioned { coords ->
                                            val pos = coords.positionInRoot()
                                            if (idx == safeStart) {
                                                onSelectionTopInRoot(pos.y)
                                            }
                                            if (idx == safeEnd) {
                                                onSelectionBottomInRoot(pos.y + coords.size.height)
                                            }
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                                .background(Color(0x553B82F6), RoundedCornerShape(2.dp))
                        )
                    }
                    val startWord = pageWords[safeStart]
                    val endWord = pageWords[safeEnd]
                    val touchTargetPx = with(density) { 44.dp.toPx() }
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    ((startWord.leftFrac * pageWidthPx) - touchTargetPx * 0.5f).roundToInt(),
                                    ((startWord.topFrac * pageHeightPx) - touchTargetPx * 0.72f).roundToInt()
                                )
                            }
                            .size(44.dp)
                            .pointerInput(pageIndex, pageWords, pageWidthPx, pageHeightPx) {
                                var dragPos = Offset.Zero
                                detectDragGestures(
                                    onDragStart = {
                                        currentOnDraggingChanged(true)
                                        val r = currentRangeState
                                        val startIdx = r.first.coerceIn(0, pageWords.lastIndex)
                                        val sw = pageWords[startIdx]
                                        dragPos = Offset(
                                            sw.leftFrac * pageWidthPx,
                                            (sw.topFrac + sw.bottomFrac) * 0.5f * pageHeightPx
                                        )
                                        val anchor = pageLayoutCoords?.takeIf { it.isAttached }?.localToRoot(dragPos)
                                        if (anchor != null) {
                                            currentOnLoupeChanged(buildPdfLoupePreview(pageWords, startIdx, anchor))
                                        }
                                    },
                                    onDragEnd = {
                                        currentOnLoupeChanged(null)
                                        currentOnDraggingChanged(false)
                                    },
                                    onDragCancel = {
                                        currentOnLoupeChanged(null)
                                        currentOnDraggingChanged(false)
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragPos += dragAmount
                                        val curEnd = currentRangeState.last.coerceIn(0, pageWords.lastIndex)
                                        val nearest = findNearestWord(
                                            pageWords,
                                            (dragPos.x / pageWidthPx).coerceIn(0f, 1f),
                                            (dragPos.y / pageHeightPx).coerceIn(0f, 1f)
                                        )
                                        val newStart = nearest.coerceAtMost(curEnd)
                                        val newRange = newStart..curEnd
                                        val text = pageWords.subList(newRange.first, newRange.last + 1).joinToString(" ") { it.text }
                                        currentOnSelectWords(newRange, text)
                                        val anchor = pageLayoutCoords?.takeIf { it.isAttached }?.localToRoot(dragPos)
                                        if (anchor != null) {
                                            currentOnLoupeChanged(buildPdfLoupePreview(pageWords, newStart, anchor))
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .background(Color(0xFF2563EB), androidx.compose.foundation.shape.CircleShape)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    ((endWord.rightFrac * pageWidthPx) - touchTargetPx * 0.5f).roundToInt(),
                                    ((endWord.bottomFrac * pageHeightPx) - touchTargetPx * 0.28f).roundToInt()
                                )
                            }
                            .size(44.dp)
                            .pointerInput(pageIndex, pageWords, pageWidthPx, pageHeightPx) {
                                var dragPos = Offset.Zero
                                detectDragGestures(
                                    onDragStart = {
                                        currentOnDraggingChanged(true)
                                        val r = currentRangeState
                                        val endIdx = r.last.coerceIn(0, pageWords.lastIndex)
                                        val ew = pageWords[endIdx]
                                        dragPos = Offset(
                                            ew.rightFrac * pageWidthPx,
                                            (ew.topFrac + ew.bottomFrac) * 0.5f * pageHeightPx
                                        )
                                        val anchor = pageLayoutCoords?.takeIf { it.isAttached }?.localToRoot(dragPos)
                                        if (anchor != null) {
                                            currentOnLoupeChanged(buildPdfLoupePreview(pageWords, endIdx, anchor))
                                        }
                                    },
                                    onDragEnd = {
                                        currentOnLoupeChanged(null)
                                        currentOnDraggingChanged(false)
                                    },
                                    onDragCancel = {
                                        currentOnLoupeChanged(null)
                                        currentOnDraggingChanged(false)
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragPos += dragAmount
                                        val curStart = currentRangeState.first.coerceIn(0, pageWords.lastIndex)
                                        val nearest = findNearestWord(
                                            pageWords,
                                            (dragPos.x / pageWidthPx).coerceIn(0f, 1f),
                                            (dragPos.y / pageHeightPx).coerceIn(0f, 1f)
                                        )
                                        val newEnd = nearest.coerceAtLeast(curStart)
                                        val newRange = curStart..newEnd
                                        val text = pageWords.subList(newRange.first, newRange.last + 1).joinToString(" ") { it.text }
                                        currentOnSelectWords(newRange, text)
                                        val anchor = pageLayoutCoords?.takeIf { it.isAttached }?.localToRoot(dragPos)
                                        if (anchor != null) {
                                            currentOnLoupeChanged(buildPdfLoupePreview(pageWords, newEnd, anchor))
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .background(Color(0xFF2563EB), androidx.compose.foundation.shape.CircleShape)
                        )
                    }
                }
                val linkInteractionSource = remember { MutableInteractionSource() }
                pageLinks.forEach { link ->
                    val leftPx = (link.leftFrac * pageWidthPx).roundToInt()
                    val topPx = (link.topFrac * pageHeightPx).roundToInt()
                    val linkWidthDp = with(density) {
                        ((link.rightFrac - link.leftFrac) * pageWidthPx).coerceAtLeast(24f).toDp()
                    }
                    val linkHeightDp = with(density) {
                        ((link.bottomFrac - link.topFrac) * pageHeightPx).coerceAtLeast(24f).toDp()
                    }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(leftPx, topPx) }
                            .size(width = linkWidthDp, height = linkHeightDp)
                            .clickable(
                                interactionSource = linkInteractionSource,
                                indication = null,
                                onClick = { onLinkClick(link) }
                            )
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.707f)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.padding(16.dp)
                )
                Text(
                    text = "${pageIndex + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                )
            }
        }
    }
}

/**
 * Shared two-finger pinch-to-zoom + double-tap + single-tap modifier that leaves
 * single-finger vertical/horizontal scrolling untouched when at 1x zoom.
 */
@Composable
internal fun Modifier.twoFingerPinchZoom(
    getScale: () -> Float,
    allowVerticalPassThrough: Boolean = false,
    onZoomChange: (newScale: Float, pan: Offset) -> Unit,
    onResetZoom: () -> Unit,
    onDoubleTapZoom: () -> Unit,
    onSingleTap: (Offset) -> Unit
): Modifier {
    val currentGetScale by rememberUpdatedState(getScale)
    val currentAllowVertical by rememberUpdatedState(allowVerticalPassThrough)
    val currentOnZoomChange by rememberUpdatedState(onZoomChange)
    val currentOnResetZoom by rememberUpdatedState(onResetZoom)
    val currentOnDoubleTapZoom by rememberUpdatedState(onDoubleTapZoom)
    val currentOnSingleTap by rememberUpdatedState(onSingleTap)

    return this
        .pointerInput(Unit) {
            detectTapGestures(
                onTap = { offset -> currentOnSingleTap(offset) },
                onDoubleTap = { currentOnDoubleTapZoom() }
            )
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                val slop = viewConfiguration.touchSlop
                var panAxisLock = 0 // 0 = undecided, 1 = horizontal pan, 2 = vertical pass-through
                var accumDx = 0f
                var accumDy = 0f
                do {
                    val event = awaitPointerEvent()
                    val pressedCount = event.changes.count { it.pressed }
                    val scaleNow = currentGetScale()
                    val zoomed = scaleNow > 1.04f
                    if (pressedCount >= 2 || zoomed) {
                        val zoom = event.calculateZoom()
                        val pan = event.calculatePan()
                        val nextScale = (scaleNow * zoom).coerceIn(1f, 3.5f)
                        val isDragging = pan.getDistance() > 3f
                        val shouldConsumePan = if (currentAllowVertical && pressedCount == 1) {
                            accumDx += abs(pan.x)
                            accumDy += abs(pan.y)
                            if (panAxisLock == 0 && (accumDx > slop || accumDy > slop)) {
                                panAxisLock = if (accumDx > accumDy * 1.15f) 1 else 2
                            }
                            panAxisLock == 1
                        } else {
                            panAxisLock = 0
                            true
                        }
                        if (nextScale <= 1.02f && zoom < 1f) {
                            currentOnResetZoom()
                        } else if (zoom != 1f || (zoomed && isDragging && shouldConsumePan)) {
                            currentOnZoomChange(nextScale, pan)
                        }
                        if (pressedCount >= 2 || (zoomed && isDragging && shouldConsumePan)) {
                            event.changes.forEach { it.consume() }
                        }
                    }
                } while (event.changes.any { it.pressed })
            }
        }
}
