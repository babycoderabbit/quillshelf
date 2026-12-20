package com.quillshelf.reader.ui.reader

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.quillshelf.reader.data.engine.pdf.PdfBitmapRenderer
import com.quillshelf.reader.data.engine.pdf.PdfPageLink
import com.quillshelf.reader.domain.model.PageFlipStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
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
    externalTargetPage: Int?,
    onExternalTargetConsumed: () -> Unit,
    onPageChanged: (Int) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safePageCount = pageCount.coerceAtLeast(1)
    val clampedInitial = initialPage.coerceIn(0, safePageCount - 1)
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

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

    when (pageFlipStyle) {
        PageFlipStyle.VERTICAL -> {
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = clampedInitial)
            val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

            LaunchedEffect(externalTargetPage) {
                if (externalTargetPage != null) {
                    listState.scrollToItem(externalTargetPage.coerceIn(0, safePageCount - 1))
                    onExternalTargetConsumed()
                }
            }

            LaunchedEffect(listState) {
                snapshotFlow { listState.firstVisibleItemIndex }
                    .distinctUntilChanged()
                    .collect { idx ->
                        onPageChanged(idx.coerceIn(0, safePageCount - 1))
                    }
            }

            DisposableEffect(volumeButtonsFlip, listState, safePageCount) {
                if (volumeButtonsFlip) {
                    VolumeKeyPageTurnDispatcher.onVolumePageTurn = { delta ->
                        val next = (listState.firstVisibleItemIndex + delta).coerceIn(0, safePageCount - 1)
                        if (next != listState.firstVisibleItemIndex) {
                            coroutineScope.launch { listState.animateScrollToItem(next) }
                            true
                        } else {
                            false
                        }
                    }
                } else {
                    VolumeKeyPageTurnDispatcher.onVolumePageTurn = null
                }
                onDispose {
                    VolumeKeyPageTurnDispatcher.onVolumePageTurn = null
                }
            }

            Box(
                modifier = modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .onSizeChanged { viewportSize = it }
                    .twoFingerPinchZoom(
                        getScale = { zoomScale },
                        onZoomChange = { newScale, pan ->
                            zoomScale = newScale
                            panOffset = clampPan(panOffset + pan, newScale)
                        },
                        onResetZoom = {
                            zoomScale = 1f
                            panOffset = Offset.Zero
                        },
                        onDoubleTapZoom = {
                            if (zoomScale > 1.05f) {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            } else {
                                zoomScale = 2.0f
                            }
                        },
                        onSingleTap = onTap
                    )
            ) {
                LazyColumn(
                    state = listState,
                    flingBehavior = snapFlingBehavior,
                    userScrollEnabled = zoomScale <= 1.04f,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 56.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panOffset.x
                            translationY = panOffset.y
                        }
                ) {
                    items(count = safePageCount, key = { it }) { pageIndex ->
                        PdfRenderedPageItem(
                            filePath = filePath,
                            pageIndex = pageIndex,
                            onLinkClick = { link ->
                                val target = link.targetPage
                                if (target != null && target in 0 until safePageCount) {
                                    coroutineScope.launch {
                                        listState.animateScrollToItem(target)
                                    }
                                    onPageChanged(target)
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

            LaunchedEffect(externalTargetPage) {
                if (externalTargetPage != null) {
                    pagerState.scrollToPage(externalTargetPage.coerceIn(0, safePageCount - 1))
                    onExternalTargetConsumed()
                }
            }

            LaunchedEffect(pagerState) {
                snapshotFlow { pagerState.currentPage }
                    .distinctUntilChanged()
                    .collect { idx ->
                        onPageChanged(idx.coerceIn(0, safePageCount - 1))
                    }
            }

            DisposableEffect(volumeButtonsFlip, pagerState, safePageCount) {
                if (volumeButtonsFlip) {
                    VolumeKeyPageTurnDispatcher.onVolumePageTurn = { delta ->
                        val next = (pagerState.currentPage + delta).coerceIn(0, safePageCount - 1)
                        if (next != pagerState.currentPage) {
                            coroutineScope.launch { pagerState.animateScrollToPage(next) }
                            true
                        } else {
                            false
                        }
                    }
                } else {
                    VolumeKeyPageTurnDispatcher.onVolumePageTurn = null
                }
                onDispose {
                    VolumeKeyPageTurnDispatcher.onVolumePageTurn = null
                }
            }

            Box(
                modifier = modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .onSizeChanged { viewportSize = it }
                    .twoFingerPinchZoom(
                        getScale = { zoomScale },
                        onZoomChange = { newScale, pan ->
                            zoomScale = newScale
                            panOffset = clampPan(panOffset + pan, newScale)
                        },
                        onResetZoom = {
                            zoomScale = 1f
                            panOffset = Offset.Zero
                        },
                        onDoubleTapZoom = {
                            if (zoomScale > 1.05f) {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            } else {
                                zoomScale = 2.0f
                            }
                        },
                        onSingleTap = onTap
                    )
            ) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = zoomScale <= 1.04f,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panOffset.x
                            translationY = panOffset.y
                        }
                ) { pageIndex ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp, vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PdfRenderedPageItem(
                            filePath = filePath,
                            pageIndex = pageIndex,
                            onLinkClick = { link ->
                                val target = link.targetPage
                                if (target != null && target in 0 until safePageCount) {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(target)
                                    }
                                    onPageChanged(target)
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

@Composable
private fun PdfRenderedPageItem(
    filePath: String,
    pageIndex: Int,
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
        val targetWidthPx = with(density) {
            (maxWidth.toPx() * 1.35f).toInt().coerceIn(600, 2000)
        }
        val bitmap by produceState<Bitmap?>(
            initialValue = null,
            key1 = filePath,
            key2 = pageIndex,
            key3 = targetWidthPx
        ) {
            value = PdfBitmapRenderer.renderPage(
                context = context,
                filePath = filePath,
                pageIndex = pageIndex,
                targetWidthPx = targetWidthPx
            )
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

        val currentBitmap = bitmap
        if (currentBitmap != null && !currentBitmap.isRecycled) {
            val aspect = currentBitmap.height.toFloat() / currentBitmap.width.coerceAtLeast(1).toFloat()
            val pageWidthPx = with(density) { maxWidth.toPx() }
            val pageHeightPx = pageWidthPx * aspect
            Box(modifier = Modifier.fillMaxWidth()) {
                Image(
                    bitmap = currentBitmap.asImageBitmap(),
                    contentDescription = "Page ${pageIndex + 1}",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth()
                )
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
                                interactionSource = remember { MutableInteractionSource() },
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
                    .background(Color(0xFFF3F4F8)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.padding(16.dp)
                )
                Text(
                    text = "${pageIndex + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray,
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
internal fun Modifier.twoFingerPinchZoom(
    getScale: () -> Float,
    onZoomChange: (newScale: Float, pan: Offset) -> Unit,
    onResetZoom: () -> Unit,
    onDoubleTapZoom: () -> Unit,
    onSingleTap: () -> Unit
): Modifier = this
    .pointerInput(Unit) {
        detectTapGestures(
            onTap = { onSingleTap() },
            onDoubleTap = { onDoubleTapZoom() }
        )
    }
    .pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            do {
                val event = awaitPointerEvent()
                val pressedCount = event.changes.count { it.pressed }
                val zoomed = getScale() > 1.04f
                if (pressedCount >= 2 || zoomed) {
                    val zoom = event.calculateZoom()
                    val pan = event.calculatePan()
                    val nextScale = (getScale() * zoom).coerceIn(1f, 3.5f)
                    if (nextScale <= 1.02f && zoom < 1f) {
                        onResetZoom()
                    } else if (zoom != 1f || (zoomed && pan != Offset.Zero)) {
                        onZoomChange(nextScale, pan)
                    }
                    if (pressedCount >= 2 || zoomed) {
                        event.changes.forEach { it.consume() }
                    }
                }
            } while (event.changes.any { it.pressed })
        }
    }
