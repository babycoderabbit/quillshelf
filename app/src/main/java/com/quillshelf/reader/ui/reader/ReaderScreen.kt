package com.quillshelf.reader.ui.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.data.engine.pdf.PdfBitmapRenderer
import com.quillshelf.reader.domain.model.Annotation
import com.quillshelf.reader.domain.model.AnnotationColor
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.PageFlipStyle
import com.quillshelf.reader.domain.model.ProgressIndicatorMode
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.ReaderOrientation
import com.quillshelf.reader.domain.model.ReaderTextDirection
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.domain.model.document.TextStyleType
import com.quillshelf.reader.ui.components.BookActionsOverlays
import com.quillshelf.reader.ui.components.BookActionsViewModel
import com.quillshelf.reader.ui.components.BookFileSharer
import com.quillshelf.reader.ui.components.LiquidGlassCircleButton
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.components.OpenWithAppDialog
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ReaderViewModel = hiltViewModel(),
    actionsViewModel: BookActionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glassColors = LocalGlassColors.current
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val isTablet = widthSizeClass != WindowWidthSizeClass.Compact
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current

    val bookSettings = uiState.bookSettings
    val pageColors = remember(bookSettings.colorMode, glassColors) {
        resolveReaderPageColors(bookSettings.colorMode, glassColors)
    }

    var measuredViewportWidthDp by remember { mutableFloatStateOf(0f) }
    var measuredViewportHeightDp by remember { mutableFloatStateOf(0f) }

    val pages = remember(
        uiState.flattenedBlocks,
        bookSettings.fontSizeSp,
        bookSettings.pageMarginDp,
        isLandscape,
        measuredViewportWidthDp,
        measuredViewportHeightDp
    ) {
        ReaderPaginator.paginate(
            blocks = uiState.flattenedBlocks,
            fontSizeSp = bookSettings.fontSizeSp,
            pageMarginDp = bookSettings.pageMarginDp,
            isLandscape = isLandscape,
            viewportWidthDp = measuredViewportWidthDp,
            viewportHeightDp = measuredViewportHeightDp
        )
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { pages.size.coerceAtLeast(1) }
    )
    val verticalListState = rememberLazyListState()
    var pdfExternalTargetPage by remember { mutableStateOf<Int?>(null) }
    var docxExternalTargetFraction by remember { mutableStateOf<Float?>(null) }

    val isPdf = uiState.book?.format == BookFormat.PDF
    val isDocx = uiState.book?.format == BookFormat.DOCX
    val pdfPageCount = uiState.document?.pdfPageCount ?: 0
    val isScannedPdf = isPdf && pdfPageCount > 0 && (uiState.document?.totalCharacterCount ?: 0L) < 100L
    val useOriginalPdfPages = isPdf && pdfPageCount > 0 && (isScannedPdf || !uiState.settings.reflowEnabled)
    val useOriginalDocx = isDocx && !uiState.settings.docxReflowEnabled
    var previousUseOriginalPdfPages by remember(uiState.document?.bookId) { mutableStateOf(useOriginalPdfPages) }
    var isTransitioningMode by remember { mutableStateOf(false) }

    val activity = remember(context) { context.findActivity() }
    val originalWindowBrightness = remember(activity) {
        activity?.window?.attributes?.screenBrightness
            ?: android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }
    var brightnessLevel by remember(activity) {
        val windowBrightness = activity?.window?.attributes?.screenBrightness
        val initial = if (windowBrightness != null && windowBrightness in 0.05f..1.0f) {
            windowBrightness
        } else {
            val sys = runCatching {
                Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            }.getOrDefault(128)
            (sys / 255f).coerceIn(0.05f, 1.0f)
        }
        mutableFloatStateOf(initial)
    }
    var hasRestoredPosition by remember(uiState.document?.bookId) { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }
    var isAnnotationsVisible by remember { mutableStateOf(false) }
    var isOpenWithDialogVisible by remember { mutableStateOf(false) }
    var reflowZoomScale by remember { mutableFloatStateOf(1f) }
    var reflowPanOffset by remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { window ->
                val lp = window.attributes
                lp.screenBrightness = originalWindowBrightness
                window.attributes = lp
            }
        }
    }

    val isDarkPage = pageColors.background.luminance() < 0.5f
    val opaqueChromeBg = if (isDarkPage) Color(0xFF1A1C20) else Color(0xFFF3F4F8)
    val opaqueChromeBorder = pageColors.secondaryText.copy(alpha = 0.24f)

    val currentView = LocalView.current
    val useLightSystemBars = !isDarkPage || useOriginalDocx
    DisposableEffect(useLightSystemBars, glassColors.isDark) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, currentView)
            controller.isAppearanceLightStatusBars = useLightSystemBars
            controller.isAppearanceLightNavigationBars = useLightSystemBars
        }
        onDispose {
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, currentView)
                controller.isAppearanceLightStatusBars = !glassColors.isDark
                controller.isAppearanceLightNavigationBars = !glassColors.isDark
            }
        }
    }

    FullScreenImmersiveEffect(enabled = uiState.settings.fullScreenReading)
    ReaderOrientationEffect(orientation = uiState.settings.readerOrientation)

    LaunchedEffect(uiState.jumpReturnPage) {
        if (uiState.jumpReturnPage != null) {
            kotlinx.coroutines.delay(30_000L)
            viewModel.dismissJumpReturn()
        }
    }
    var lastTouchTick by remember { mutableIntStateOf(0) }
    ReaderScreenOnTimerEffect(
        extraMinutes = uiState.settings.screenOnExtraMinutes,
        interactionKey = lastTouchTick + if (useOriginalDocx) {
            uiState.progressPercent
        } else if (useOriginalPdfPages) {
            uiState.currentPdfPageIndex
        } else if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
            verticalListState.firstVisibleItemIndex
        } else {
            pagerState.currentPage
        }
    )

    DisposableEffect(Unit) {
        viewModel.setReaderActive(true)
        onDispose {
            viewModel.setReaderActive(false)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.resumeReadingSession()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> viewModel.pauseReadingSession()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.pauseReadingSession()
        }
    }

    LaunchedEffect(uiState.document, pages, bookSettings.pageFlipStyle, useOriginalPdfPages, useOriginalDocx) {
        reflowZoomScale = 1f
        reflowPanOffset = Offset.Zero
        val transitioningFromOriginalPdf = previousUseOriginalPdfPages && !useOriginalPdfPages
        previousUseOriginalPdfPages = useOriginalPdfPages
        if (useOriginalDocx) {
            hasRestoredPosition = true
            isTransitioningMode = false
            return@LaunchedEffect
        }
        if (useOriginalPdfPages) {
            isTransitioningMode = true
            pdfExternalTargetPage = uiState.currentPdfPageIndex.coerceIn(0, (pdfPageCount - 1).coerceAtLeast(0))
            hasRestoredPosition = true
            return@LaunchedEffect
        }
        val doc = uiState.document
        isTransitioningMode = true
        try {
            if (doc != null && !hasRestoredPosition) {
                val targetBlock = if (doc.format == BookFormat.PDF && uiState.currentPdfPageIndex > 0) {
                    uiState.flattenedBlocks.indexOfFirst { (it.block.pdfPageIndex ?: -1) >= uiState.currentPdfPageIndex }
                        .takeIf { it >= 0 }
                        ?: uiState.initialScrollBlockIndex
                } else {
                    uiState.initialScrollBlockIndex
                }.coerceIn(0, (uiState.flattenedBlocks.size - 1).coerceAtLeast(0))

                if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                    if (uiState.flattenedBlocks.isNotEmpty()) {
                        verticalListState.scrollToItem(targetBlock)
                    }
                } else {
                    val targetPage = if (doc.format == BookFormat.PDF && uiState.currentPdfPageIndex > 0 && uiState.flattenedBlocks.isNotEmpty()) {
                        ReaderPaginator.pageIndexForBlockIndex(pages, targetBlock)
                    } else {
                        ReaderPaginator.pageIndexForOffset(pages, uiState.currentOffset)
                    }
                    if (targetPage in 0 until pages.size) {
                        pagerState.scrollToPage(targetPage)
                    }
                }
                hasRestoredPosition = true
            } else if (hasRestoredPosition && pages.isNotEmpty()) {
                val exactPdfBlock = if (transitioningFromOriginalPdf && doc?.format == BookFormat.PDF && uiState.currentPdfPageIndex >= 0) {
                    uiState.flattenedBlocks.indexOfFirst { (it.block.pdfPageIndex ?: -1) >= uiState.currentPdfPageIndex }
                        .takeIf { it >= 0 }
                } else {
                    null
                }
                if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                    val targetBlock = (exactPdfBlock ?: uiState.flattenedBlocks.indexOfLast {
                        it.block.startOffset <= uiState.currentOffset
                    }.takeIf { it >= 0 } ?: uiState.initialScrollBlockIndex)
                        .coerceIn(0, (uiState.flattenedBlocks.size - 1).coerceAtLeast(0))
                    if (uiState.flattenedBlocks.isNotEmpty() && verticalListState.firstVisibleItemIndex != targetBlock) {
                        verticalListState.scrollToItem(targetBlock)
                    }
                } else {
                    val clampedPage = (if (exactPdfBlock != null) {
                        ReaderPaginator.pageIndexForBlockIndex(pages, exactPdfBlock)
                    } else {
                        ReaderPaginator.pageIndexForOffset(pages, uiState.currentOffset)
                    }).coerceIn(0, pages.lastIndex)
                    if (pagerState.currentPage != clampedPage) {
                        pagerState.scrollToPage(clampedPage)
                    }
                }
            }
        } finally {
            isTransitioningMode = false
        }
    }

    LaunchedEffect(pagerState, pages, hasRestoredPosition, bookSettings.pageFlipStyle, useOriginalPdfPages, useOriginalDocx) {
        if (!hasRestoredPosition || useOriginalPdfPages || useOriginalDocx || bookSettings.pageFlipStyle != PageFlipStyle.HORIZONTAL) {
            return@LaunchedEffect
        }
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { pageIdx ->
                if (isTransitioningMode) return@collect
                val page = pages.getOrNull(pageIdx) ?: return@collect
                viewModel.onPageChanged(
                    pageIndex = pageIdx,
                    totalPages = pages.size,
                    pageStartOffset = page.startOffset,
                    isLastPage = pageIdx == pages.lastIndex,
                    pageEndOffset = page.endOffset
                )
            }
    }

    LaunchedEffect(verticalListState, uiState.flattenedBlocks, hasRestoredPosition, bookSettings.pageFlipStyle, useOriginalPdfPages, useOriginalDocx) {
        if (!hasRestoredPosition || useOriginalPdfPages || useOriginalDocx || bookSettings.pageFlipStyle != PageFlipStyle.VERTICAL) {
            return@LaunchedEffect
        }
        snapshotFlow {
            val isAtBottom = uiState.flattenedBlocks.isNotEmpty() && !verticalListState.canScrollForward
            verticalListState.firstVisibleItemIndex to isAtBottom
        }
            .distinctUntilChanged()
            .collect { (blockIdx, isAtBottom) ->
                if (isTransitioningMode) return@collect
                viewModel.onVisibleBlockChanged(blockIdx, isAtBottom = isAtBottom)
            }
    }

    DisposableEffect(
        bookSettings.volumeButtonsFlip,
        bookSettings.pageFlipStyle,
        useOriginalPdfPages,
        useOriginalDocx,
        pagerState,
        verticalListState,
        pages.size,
        uiState.flattenedBlocks.size
    ) {
        if (!useOriginalPdfPages && !useOriginalDocx) {
            if (bookSettings.volumeButtonsFlip) {
                VolumeKeyPageTurnDispatcher.onVolumePageTurn = { delta ->
                    if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                        val maxIdx = (uiState.flattenedBlocks.size - 1).coerceAtLeast(0)
                        val next = (verticalListState.firstVisibleItemIndex + delta * 3).coerceIn(0, maxIdx)
                        if (next != verticalListState.firstVisibleItemIndex) {
                            coroutineScope.launch { verticalListState.animateScrollToItem(next) }
                            true
                        } else {
                            false
                        }
                    } else {
                        val next = (pagerState.currentPage + delta).coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                        if (next != pagerState.currentPage) {
                            coroutineScope.launch { pagerState.animateScrollToPage(next) }
                            true
                        } else {
                            false
                        }
                    }
                }
            } else {
                VolumeKeyPageTurnDispatcher.onVolumePageTurn = null
            }
        }
        onDispose {
            if (!useOriginalPdfPages) {
                VolumeKeyPageTurnDispatcher.onVolumePageTurn = null
            }
        }
    }

    val collectionsSheetIds by actionsViewModel.collectionsSheetBookIds.collectAsStateWithLifecycle()
    val isOverlayOpen = uiState.isTocVisible ||
        uiState.isBookSettingsVisible ||
        uiState.isAboutDialogVisible ||
        isAnnotationsVisible ||
        isOpenWithDialogVisible ||
        collectionsSheetIds != null ||
        uiState.selectedBlockForHighlight != null

    LaunchedEffect(uiState.isChromeVisible, isLandscape, isOverlayOpen, uiState.activePopover) {
        if (isLandscape && uiState.isChromeVisible && !isOverlayOpen && uiState.activePopover == ReaderPopover.NONE) {
            kotlinx.coroutines.delay(3000L)
            if (uiState.isChromeVisible) {
                viewModel.toggleChrome()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageColors.background)
    ) {
        // Main reading surface (plain opaque reading view — no blur/glass on reading screen;
        // blurs only when a modal overlay/sheet is open above it on API 31+)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.any { it.pressed && !it.previousPressed }) {
                                lastTouchTick++
                            }
                        }
                    }
                }
                .then(
                    if (isOverlayOpen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.blur(18.dp)
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (!useOriginalDocx) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = viewModel::toggleChrome
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                uiState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = pageColors.accent)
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
                                        Text(LocalAppStrings.current.backToLibrary)
                                    }
                                    Button(
                                        onClick = viewModel::retryLoad,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = glassColors.primaryAccent
                                        )
                                    ) {
                                        Text(LocalAppStrings.current.retry)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    val composeFontFamily = when (bookSettings.fontFamily) {
                        ReaderFontFamily.SERIF -> FontFamily.Serif
                        ReaderFontFamily.SANS_SERIF -> FontFamily.SansSerif
                        ReaderFontFamily.MONOSPACE -> FontFamily.Monospace
                    }
                    val systemDirection = LocalLayoutDirection.current
                    val resolvedDirection = when (bookSettings.textDirection) {
                        ReaderTextDirection.SYSTEM -> systemDirection
                        ReaderTextDirection.LTR -> LayoutDirection.Ltr
                        ReaderTextDirection.RTL -> LayoutDirection.Rtl
                    }

                    val isBookProseMode = uiState.book?.format == BookFormat.EPUB ||
                        uiState.book?.format == BookFormat.MOBI ||
                        uiState.book?.format == BookFormat.PDF
                    val runningTitle = uiState.currentChapterTitle.ifBlank {
                        uiState.book?.displayTitle ?: uiState.document?.title.orEmpty()
                    }
                    val currentFilePath = uiState.book?.filePath.orEmpty()

                    CompositionLocalProvider(LocalLayoutDirection provides resolvedDirection) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .displayCutoutPadding()
                                .clipToBounds()
                        ) {
                            val pageContent: @Composable (Int) -> Unit = { pageIndex ->
                                val page = pages.getOrNull(pageIndex)
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(
                                            horizontal = bookSettings.pageMarginDp.dp,
                                            vertical = if (isLandscape) 44.dp else 56.dp
                                        ),
                                    verticalArrangement = Arrangement.spacedBy(
                                        if (isBookProseMode) 6.dp else 14.dp
                                    )
                                ) {
                                    if (isBookProseMode && runningTitle.isNotBlank() && !uiState.isChromeVisible) {
                                        Text(
                                            text = runningTitle.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = composeFontFamily,
                                                letterSpacing = 1.4.sp,
                                                fontSize = 10.sp
                                            ),
                                            color = pageColors.secondaryText.copy(alpha = 0.72f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 12.dp)
                                        )
                                    }
                                    val pageBlocks = page?.blocks.orEmpty()
                                    pageBlocks.forEachIndexed { idx, item ->
                                        val prevType = pageBlocks.getOrNull(idx - 1)?.block?.type
                                        val isChapterOpening = idx == 0 && prevType == null &&
                                            item.block.type == BlockType.PARAGRAPH &&
                                            pageIndex == 0 ||
                                            (prevType == BlockType.HEADING_1 || prevType == BlockType.HEADING_2)
                                        ReaderBlockView(
                                            block = item.block,
                                            filePath = currentFilePath,
                                            baseFontSizeSp = bookSettings.fontSizeSp,
                                            fontFamily = composeFontFamily,
                                            textColor = pageColors.text,
                                            secondaryColor = pageColors.secondaryText,
                                            accentColor = pageColors.accent,
                                            isBookProseMode = isBookProseMode,
                                            isChapterOpening = isChapterOpening,
                                            annotations = uiState.annotations
                                        )
                                    }
                                }
                            }

                            val edgeTapPx = with(density) { 48.dp.toPx() }
                            val topSafeTapPx = with(density) { 96.dp.toPx() }
                            val bottomSafeTapPx = with(density) { 120.dp.toPx() }
                            val viewportWidthPx = remember { mutableFloatStateOf(0f) }
                            val viewportHeightPx = remember { mutableFloatStateOf(0f) }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clipToBounds()
                                    .onSizeChanged {
                                        viewportWidthPx.floatValue = it.width.toFloat()
                                        viewportHeightPx.floatValue = it.height.toFloat()
                                        val wDp = it.width.toFloat() / density.density
                                        val hDp = it.height.toFloat() / density.density
                                        if (kotlin.math.abs(wDp - measuredViewportWidthDp) > 8f ||
                                            kotlin.math.abs(hDp - measuredViewportHeightDp) > 8f
                                        ) {
                                            measuredViewportWidthDp = wDp
                                            measuredViewportHeightDp = hDp
                                        }
                                    }
                                    .then(
                                        if (!useOriginalPdfPages && !useOriginalDocx) {
                                            Modifier.twoFingerPinchZoom(
                                                getScale = { reflowZoomScale },
                                                allowVerticalPassThrough = bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL,
                                                onZoomChange = { newScale, pan ->
                                                    reflowZoomScale = newScale
                                                    val maxX = if (viewportWidthPx.floatValue > 0f) {
                                                        (viewportWidthPx.floatValue * (newScale - 1f)) / 2f
                                                    } else {
                                                        0f
                                                    }
                                                    val maxY = if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                                                        0f
                                                    } else if (viewportHeightPx.floatValue > 0f) {
                                                        (viewportHeightPx.floatValue * (newScale - 1f)) / 2f
                                                    } else {
                                                        0f
                                                    }
                                                    reflowPanOffset = if (newScale <= 1.02f) {
                                                        Offset.Zero
                                                    } else {
                                                        Offset(
                                                            x = (reflowPanOffset.x + pan.x).coerceIn(-maxX, maxX),
                                                            y = (reflowPanOffset.y + pan.y).coerceIn(-maxY, maxY)
                                                        )
                                                    }
                                                },
                                                onResetZoom = {
                                                    reflowZoomScale = 1f
                                                    reflowPanOffset = Offset.Zero
                                                },
                                                onDoubleTapZoom = {
                                                    if (reflowZoomScale > 1.05f) {
                                                        reflowZoomScale = 1f
                                                        reflowPanOffset = Offset.Zero
                                                    } else {
                                                        reflowZoomScale = 2f
                                                    }
                                                },
                                                onSingleTap = { tapOffset ->
                                                    val w = viewportWidthPx.floatValue
                                                    val h = viewportHeightPx.floatValue
                                                    val inSafeBand = tapOffset.y in topSafeTapPx..(h - bottomSafeTapPx)
                                                    if (
                                                        uiState.settings.tapToTurnPages &&
                                                        bookSettings.pageFlipStyle == PageFlipStyle.HORIZONTAL &&
                                                        reflowZoomScale <= 1.04f &&
                                                        w > edgeTapPx * 2.5f &&
                                                        inSafeBand
                                                    ) {
                                                        when {
                                                            tapOffset.x <= edgeTapPx -> {
                                                                val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                                                if (prev != pagerState.currentPage) {
                                                                    coroutineScope.launch { pagerState.animateScrollToPage(prev) }
                                                                }
                                                            }
                                                            tapOffset.x >= w - edgeTapPx -> {
                                                                val next = (pagerState.currentPage + 1).coerceAtMost((pages.size - 1).coerceAtLeast(0))
                                                                if (next != pagerState.currentPage) {
                                                                    coroutineScope.launch { pagerState.animateScrollToPage(next) }
                                                                }
                                                            }
                                                            else -> viewModel.toggleChrome()
                                                        }
                                                    } else {
                                                        viewModel.toggleChrome()
                                                    }
                                                }
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                if (useOriginalDocx) {
                                    val initialDocxFraction = remember(uiState.document?.bookId, useOriginalDocx) {
                                        val doc = uiState.document
                                        if (doc != null && doc.totalCharacterCount > 0L) {
                                            doc.offsetToPercentage(uiState.currentOffset).coerceIn(0f, 1f)
                                        } else {
                                            (uiState.progressPercent / 100f).coerceIn(0f, 1f)
                                        }
                                    }
                                    DocxOriginalViewer(
                                        filePath = uiState.book?.filePath.orEmpty(),
                                        initialProgressFraction = initialDocxFraction,
                                        externalTargetFraction = docxExternalTargetFraction,
                                        onExternalTargetConsumed = { docxExternalTargetFraction = null },
                                        onProgressChanged = viewModel::onDocxProgressFractionChanged,
                                        onTap = viewModel::toggleChrome,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else if (useOriginalPdfPages) {
                                    val syncedPdfInitialPage = uiState.currentPdfPageIndex
                                        .coerceIn(0, (pdfPageCount - 1).coerceAtLeast(0))
                                    val clipboardManager = LocalClipboardManager.current
                                    PdfPageViewer(
                                        filePath = uiState.book?.filePath.orEmpty(),
                                        pageCount = pdfPageCount,
                                        pageFlipStyle = bookSettings.pageFlipStyle,
                                        initialPage = syncedPdfInitialPage,
                                        volumeButtonsFlip = bookSettings.volumeButtonsFlip,
                                        tapToTurnPages = uiState.settings.tapToTurnPages,
                                        externalTargetPage = pdfExternalTargetPage,
                                        onExternalTargetConsumed = {
                                            pdfExternalTargetPage = null
                                            isTransitioningMode = false
                                        },
                                        onJumpBackTrack = { fromPage, toPage ->
                                            viewModel.recordJumpFrom(fromPage, toPage, isOriginalPdf = true)
                                        },
                                        onPageChanged = { pageIdx ->
                                            if (pdfExternalTargetPage == null) {
                                                viewModel.onPdfPageChanged(pageIdx, pdfPageCount)
                                            }
                                        },
                                        onTap = viewModel::toggleChrome,
                                        annotations = uiState.annotations,
                                        onHighlightText = { selected ->
                                            viewModel.saveTextHighlight(selected, isOriginalPdf = true)
                                            Toast.makeText(context, "Highlighted", Toast.LENGTH_SHORT).show()
                                        },
                                        onHighlightTextWithColor = { selected, color ->
                                            viewModel.saveTextHighlight(selected, color, isOriginalPdf = true)
                                            Toast.makeText(context, "Highlight saved", Toast.LENGTH_SHORT).show()
                                        },
                                        onNote = { selected ->
                                            val matchedBlock = uiState.flattenedBlocks.firstOrNull {
                                                it.block.pdfPageIndex == uiState.currentPdfPageIndex &&
                                                    it.block.text.contains(selected)
                                            } ?: uiState.flattenedBlocks.firstOrNull {
                                                it.block.pdfPageIndex == uiState.currentPdfPageIndex
                                            } ?: ReaderBlockItem(
                                                id = -1,
                                                chapterIndex = uiState.document?.chapterAtOffset(uiState.currentOffset)?.orderIndex ?: 0,
                                                block = DocumentBlock(
                                                    type = BlockType.PARAGRAPH,
                                                    text = selected,
                                                    startOffset = uiState.currentOffset,
                                                    pdfPageIndex = uiState.currentPdfPageIndex
                                                )
                                            )
                                            viewModel.onRequestHighlight(matchedBlock, initialText = selected)
                                        },
                                        onCopyText = { selected ->
                                            clipboardManager.setText(AnnotatedString(selected))
                                            Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                        },
                                        onAddToDictionary = { selected ->
                                            viewModel.addWord(selected)
                                            if (uiState.settings.useExternalDictionaryApp) {
                                                viewModel.suppressNextLeaveHint()
                                                ExternalLookupHelper.lookupInExternalDictionary(context, selected)
                                            } else {
                                                Toast.makeText(context, "Added to dictionary", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        onWebSearch = { selected ->
                                            viewModel.suppressNextLeaveHint()
                                            ExternalLookupHelper.openWebSearch(context, selected)
                                        },
                                        onTranslateText = { selected ->
                                            viewModel.suppressNextLeaveHint()
                                            ExternalLookupHelper.openTranslator(
                                                context = context,
                                                baseUrl = uiState.settings.translatorBaseUrl,
                                                text = selected
                                            )
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    val clipboardManager = LocalClipboardManager.current
                                    var reflowSelectionCopy by remember { mutableStateOf<(() -> Unit)?>(null) }
                                    var reflowSelectionRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
                                    var reflowBoxTopInRoot by remember { mutableFloatStateOf(0f) }
                                    val customTextToolbar = remember {
                                        object : TextToolbar {
                                            override var status: TextToolbarStatus = TextToolbarStatus.Hidden
                                            override fun showMenu(
                                                rect: androidx.compose.ui.geometry.Rect,
                                                onCopyRequested: (() -> Unit)?,
                                                onPasteRequested: (() -> Unit)?,
                                                onCutRequested: (() -> Unit)?,
                                                onSelectAllRequested: (() -> Unit)?
                                            ) {
                                                reflowSelectionCopy = onCopyRequested
                                                reflowSelectionRect = rect
                                                status = if (onCopyRequested != null) {
                                                    TextToolbarStatus.Shown
                                                } else {
                                                    TextToolbarStatus.Hidden
                                                }
                                            }
                                            override fun hide() {
                                                reflowSelectionCopy = null
                                                reflowSelectionRect = null
                                                status = TextToolbarStatus.Hidden
                                            }
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .onGloballyPositioned { coords ->
                                                reflowBoxTopInRoot = coords.positionInRoot().y
                                            }
                                    ) {
                                        CompositionLocalProvider(LocalTextToolbar provides customTextToolbar) {
                                            SelectionContainer {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .graphicsLayer {
                                                            scaleX = reflowZoomScale
                                                            scaleY = reflowZoomScale
                                                            translationX = reflowPanOffset.x
                                                            translationY = reflowPanOffset.y
                                                        }
                                                ) {
                                                    when (bookSettings.pageFlipStyle) {
                                                        PageFlipStyle.HORIZONTAL -> {
                                                            HorizontalPager(
                                                                state = pagerState,
                                                                userScrollEnabled = reflowZoomScale <= 1.05f,
                                                                modifier = Modifier.fillMaxSize()
                                                            ) { pageIndex ->
                                                                pageContent(pageIndex)
                                                            }
                                                        }
                                                        PageFlipStyle.VERTICAL -> {
                                                            LazyColumn(
                                                                state = verticalListState,
                                                                userScrollEnabled = true,
                                                                contentPadding = PaddingValues(
                                                                    horizontal = bookSettings.pageMarginDp.dp,
                                                                    vertical = if (isLandscape) 44.dp else 56.dp
                                                                ),
                                                                verticalArrangement = Arrangement.spacedBy(
                                                                    if (isBookProseMode) 6.dp else 14.dp
                                                                ),
                                                                modifier = Modifier.fillMaxSize()
                                                            ) {
                                                                items(
                                                                    count = uiState.flattenedBlocks.size,
                                                                    key = { idx -> uiState.flattenedBlocks[idx].id }
                                                                ) { idx ->
                                                                    val item = uiState.flattenedBlocks[idx]
                                                                    val prevType = uiState.flattenedBlocks.getOrNull(idx - 1)?.block?.type
                                                                    val isChapterOpening = (idx == 0 && item.block.type == BlockType.PARAGRAPH) ||
                                                                        (prevType == BlockType.HEADING_1 || prevType == BlockType.HEADING_2)
                                                                    ReaderBlockView(
                                                                        block = item.block,
                                                                        filePath = currentFilePath,
                                                                        baseFontSizeSp = bookSettings.fontSizeSp,
                                                                        fontFamily = composeFontFamily,
                                                                        textColor = pageColors.text,
                                                                        secondaryColor = pageColors.secondaryText,
                                                                        accentColor = pageColors.accent,
                                                                        isBookProseMode = isBookProseMode,
                                                                        isChapterOpening = isChapterOpening,
                                                                        annotations = uiState.annotations
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        val copyAction = reflowSelectionCopy
                                        if (copyAction != null) {
                                            val systemClipboard = remember(context) {
                                                context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                            }
                                            val extractSelected: (preserveClipboard: Boolean) -> String = { preserveClipboard ->
                                                val previousClip = if (preserveClipboard) {
                                                    runCatching { systemClipboard?.primaryClip }.getOrNull()
                                                } else {
                                                    null
                                                }
                                                copyAction()
                                                val selected = clipboardManager.getText()?.text.orEmpty().trim()
                                                if (preserveClipboard && systemClipboard != null) {
                                                    runCatching {
                                                        if (previousClip != null) {
                                                            systemClipboard.setPrimaryClip(previousClip)
                                                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                                            systemClipboard.clearPrimaryClip()
                                                        }
                                                    }
                                                }
                                                selected
                                            }
                                            val barHeightPx = with(density) { 58.dp.toPx() }
                                            val gapPx = with(density) { 12.dp.toPx() }
                                            val minTopPx = with(density) { 12.dp.toPx() }
                                            val selRect = reflowSelectionRect
                                            val localTop = if (selRect != null) (selRect.top - reflowBoxTopInRoot) else 160f
                                            val localBottom = if (selRect != null) (selRect.bottom - reflowBoxTopInRoot) else 200f
                                            val maxBottom = (viewportHeightPx.floatValue - barHeightPx - gapPx).coerceAtLeast(minTopPx)
                                            val anchorY = if (localTop - barHeightPx - gapPx >= minTopPx) {
                                                localTop - barHeightPx - gapPx
                                            } else {
                                                (localBottom + gapPx).coerceIn(minTopPx, maxBottom)
                                            }
                                            TextSelectionActionBar(
                                                onHighlight = {
                                                    val text = extractSelected(true)
                                                    customTextToolbar.hide()
                                                    if (text.isNotEmpty()) {
                                                        viewModel.saveTextHighlight(text)
                                                        Toast.makeText(context, "Highlighted", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                onHighlightWithColor = { color ->
                                                    val text = extractSelected(true)
                                                    customTextToolbar.hide()
                                                    if (text.isNotEmpty()) {
                                                        viewModel.saveTextHighlight(text, color)
                                                        Toast.makeText(context, "Highlight saved", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                onNote = {
                                                    val text = extractSelected(true)
                                                    customTextToolbar.hide()
                                                    if (text.isNotEmpty()) {
                                                        val currentBlocks = if (bookSettings.pageFlipStyle == PageFlipStyle.HORIZONTAL) {
                                                            pages.getOrNull(pagerState.currentPage)?.blocks.orEmpty()
                                                        } else {
                                                            uiState.flattenedBlocks.drop(verticalListState.firstVisibleItemIndex).take(8)
                                                        }
                                                        val matched = currentBlocks.firstOrNull { it.block.text.contains(text) }
                                                            ?: uiState.flattenedBlocks.firstOrNull { it.block.text.contains(text) }
                                                            ?: currentBlocks.firstOrNull()
                                                        if (matched != null) {
                                                            viewModel.onRequestHighlight(matched, initialText = text)
                                                        }
                                                    }
                                                },
                                                onCopy = {
                                                    extractSelected(false)
                                                    customTextToolbar.hide()
                                                    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                                },
                                                onDictionary = {
                                                    val text = extractSelected(true)
                                                    customTextToolbar.hide()
                                                    if (text.isNotEmpty()) {
                                                        viewModel.addWord(text)
                                                        if (uiState.settings.useExternalDictionaryApp) {
                                                            viewModel.suppressNextLeaveHint()
                                                            ExternalLookupHelper.lookupInExternalDictionary(context, text)
                                                        } else {
                                                            Toast.makeText(context, "Added to dictionary", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                },
                                                onWebSearch = {
                                                    val text = extractSelected(true)
                                                    customTextToolbar.hide()
                                                    if (text.isNotEmpty()) {
                                                        viewModel.suppressNextLeaveHint()
                                                        ExternalLookupHelper.openWebSearch(context, text)
                                                    }
                                                },
                                                onTranslate = {
                                                    val text = extractSelected(true)
                                                    customTextToolbar.hide()
                                                    if (text.isNotEmpty()) {
                                                        viewModel.suppressNextLeaveHint()
                                                        ExternalLookupHelper.openTranslator(
                                                            context = context,
                                                            baseUrl = uiState.settings.translatorBaseUrl,
                                                            text = text
                                                        )
                                                    }
                                                },
                                                onDismiss = { customTextToolbar.hide() },
                                                modifier = Modifier
                                                    .align(Alignment.TopCenter)
                                                    .offset { IntOffset(0, anchorY.roundToInt()) }
                                                    .padding(horizontal = 12.dp)
                                                    .zIndex(4f)
                                            )
                                        }
                                    }
                                }
                            }

                            val indicatorCurrentPage = if (useOriginalPdfPages) {
                                uiState.currentPdfPageIndex
                            } else if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                                ReaderPaginator.pageIndexForOffset(pages, uiState.currentOffset)
                            } else {
                                pagerState.currentPage
                            }
                            val indicatorTotalPages = if (useOriginalPdfPages) {
                                pdfPageCount.coerceAtLeast(1)
                            } else {
                                pages.size.coerceAtLeast(1)
                            }

                            AnimatedVisibility(
                                visible = !uiState.isChromeVisible,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                ReaderProgressIndicatorBar(
                                    mode = bookSettings.progressIndicatorMode,
                                    currentPage = indicatorCurrentPage,
                                    totalPages = indicatorTotalPages,
                                    progressPercent = uiState.progressPercent,
                                    pageColors = pageColors
                                )
                            }
                        }
                    }
                }
            }
        }

        // Plain opaque reader header (no blur/glass on reading screen)
        AnimatedVisibility(
            visible = uiState.isChromeVisible && !isOverlayOpen,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(2f)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = if (isTablet) 32.dp else 14.dp, vertical = 8.dp)
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                shape = CircleShape,
                color = opaqueChromeBg,
                border = BorderStroke(1.dp, opaqueChromeBorder),
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = pageColors.text
                        )
                    }
                    Text(
                        text = uiState.currentChapterTitle.ifBlank {
                            uiState.book?.displayTitle ?: uiState.document?.title.orEmpty()
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = pageColors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    )
                    Text(
                        text = "${uiState.progressPercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = pageColors.accent,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                    if (uiState.settings.multiDocumentMode) {
                        IconButton(
                            onClick = viewModel::openDocumentSwitcher,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LibraryBooks,
                                contentDescription = "Open documents switcher",
                                tint = pageColors.text
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            val nextLabel = viewModel.cycleReaderOrientation().label
                            Toast.makeText(context, "Orientation: $nextLabel", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenRotation,
                            contentDescription = "Rotate orientation",
                            tint = if (uiState.settings.readerOrientation != ReaderOrientation.AUTO) {
                                pageColors.accent
                            } else {
                                pageColors.text
                            }
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { moreMenuExpanded = true },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More reader options",
                                tint = pageColors.text
                            )
                        }

                        val currentBook = uiState.book
                        DropdownMenu(
                            expanded = moreMenuExpanded,
                            onDismissRequest = { moreMenuExpanded = false },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = opaqueChromeBg
                        ) {
                            DropdownMenuItem(
                                text = { Text("Open with...", color = pageColors.text) },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = pageColors.text)
                                },
                                enabled = currentBook != null,
                                onClick = {
                                    moreMenuExpanded = false
                                    isOpenWithDialogVisible = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(LocalAppStrings.current.shareFile, color = pageColors.text) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Share, null, tint = pageColors.text)
                                },
                                enabled = currentBook != null,
                                onClick = {
                                    moreMenuExpanded = false
                                    currentBook?.let {
                                        OpenDocumentsManager.suppressNextLeaveHintGlobal()
                                        BookFileSharer.shareBooks(context, listOf(it))
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(LocalAppStrings.current.notesAndHighlights, color = pageColors.text) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Bookmark, null, tint = pageColors.text)
                                },
                                onClick = {
                                    moreMenuExpanded = false
                                    isAnnotationsVisible = true
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (currentBook?.isFavorite == true) "Remove from Favorites"
                                        else "Add to Favorites",
                                        color = pageColors.text
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (currentBook?.isFavorite == true) Icons.Rounded.Star
                                        else Icons.Rounded.StarOutline,
                                        null,
                                        tint = if (currentBook?.isFavorite == true) pageColors.accent
                                        else pageColors.text
                                    )
                                },
                                enabled = currentBook != null,
                                onClick = {
                                    moreMenuExpanded = false
                                    viewModel.toggleFavorite()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (currentBook?.toRead == true) "Remove from To Read"
                                        else "Add to To Read",
                                        color = pageColors.text
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Schedule,
                                        null,
                                        tint = if (currentBook?.toRead == true) pageColors.accent
                                        else pageColors.text
                                    )
                                },
                                enabled = currentBook != null,
                                onClick = {
                                    moreMenuExpanded = false
                                    viewModel.toggleToRead()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (currentBook?.haveRead == true) "Unmark Have Read"
                                        else "Mark Have Read",
                                        color = pageColors.text
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DoneAll,
                                        null,
                                        tint = if (currentBook?.haveRead == true) pageColors.accent
                                        else pageColors.text
                                    )
                                },
                                enabled = currentBook != null,
                                onClick = {
                                    moreMenuExpanded = false
                                    viewModel.toggleHaveRead()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Add to Collection", color = pageColors.text) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.LibraryBooks, null, tint = pageColors.text)
                                },
                                enabled = currentBook != null,
                                onClick = {
                                    moreMenuExpanded = false
                                    currentBook?.let { actionsViewModel.openCollectionsSheet(setOf(it.id)) }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(LocalAppStrings.current.moveToTrash, color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                enabled = currentBook != null,
                                onClick = {
                                    moreMenuExpanded = false
                                    viewModel.moveToTrash(onTrashed = onBack)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(LocalAppStrings.current.aboutDocument, color = pageColors.text) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Info, null, tint = pageColors.text)
                                },
                                onClick = {
                                    moreMenuExpanded = false
                                    viewModel.openAboutDialog()
                                }
                            )
                        }
                    }
                }
            }
        }

        // Floating glass bottom toolbar + progress scrubber + popovers
        AnimatedVisibility(
            visible = uiState.isChromeVisible && !isOverlayOpen,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = if (isTablet) 32.dp else 16.dp, vertical = 14.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (uiState.activePopover == ReaderPopover.BRIGHTNESS) {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = if (isTablet) 440.dp else 340.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = opaqueChromeBg,
                        border = BorderStroke(1.dp, opaqueChromeBorder),
                        shadowElevation = 2.dp
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Text(
                                text = "Screen Brightness (${(brightnessLevel * 100).roundToInt()}%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = pageColors.text
                            )
                            Slider(
                                value = brightnessLevel,
                                valueRange = 0.05f..1.0f,
                                onValueChange = { value ->
                                    val clamped = value.coerceIn(0.05f, 1.0f)
                                    brightnessLevel = clamped
                                    activity?.window?.let { window ->
                                        val lp = window.attributes
                                        lp.screenBrightness = clamped
                                        window.attributes = lp
                                    }
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = pageColors.accent,
                                    activeTrackColor = pageColors.accent
                                )
                            )
                        }
                    }
                } else if (uiState.activePopover == ReaderPopover.FONT) {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = if (isTablet) 460.dp else 360.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = opaqueChromeBg,
                        border = BorderStroke(1.dp, opaqueChromeBorder),
                        shadowElevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Font Size (${bookSettings.fontSizeSp.toInt()} sp)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = pageColors.text
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        onClick = { viewModel.adjustBookFontSize(-1f) },
                                        shape = CircleShape,
                                        color = pageColors.secondaryText.copy(alpha = 0.14f),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Remove,
                                                contentDescription = "Decrease font size",
                                                tint = pageColors.text,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = { viewModel.adjustBookFontSize(1f) },
                                        shape = CircleShape,
                                        color = pageColors.secondaryText.copy(alpha = 0.14f),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Increase font size",
                                                tint = pageColors.text,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(pageColors.secondaryText.copy(alpha = 0.12f))
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ReaderFontFamily.entries.forEach { family ->
                                    val selected = bookSettings.fontFamily == family
                                    val label = when (family) {
                                        ReaderFontFamily.SERIF -> "Serif"
                                        ReaderFontFamily.SANS_SERIF -> "Sans"
                                        ReaderFontFamily.MONOSPACE -> "Mono"
                                    }
                                    val selectedPillTextColor = if (pageColors.accent.luminance() > 0.5f) {
                                        Color(0xFF111317)
                                    } else {
                                        Color.White
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .background(if (selected) pageColors.accent else Color.Transparent)
                                            .clickable { viewModel.setBookFontFamily(family) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) selectedPillTextColor else pageColors.text
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Horizontal progress scrubber
                val scrubberTotal = if (useOriginalDocx) {
                    100
                } else if (useOriginalPdfPages) {
                    pdfPageCount
                } else if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                    uiState.flattenedBlocks.size
                } else {
                    pages.size
                }
                val scrubberCurrent = if (useOriginalDocx) {
                    uiState.progressPercent.coerceIn(0, 100)
                } else if (useOriginalPdfPages) {
                    uiState.currentPdfPageIndex
                } else if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                    verticalListState.firstVisibleItemIndex
                } else {
                    pagerState.currentPage
                }

                if (scrubberTotal > 1) {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = if (isTablet) 520.dp else 400.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = opaqueChromeBg,
                        border = BorderStroke(1.dp, opaqueChromeBorder),
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (useOriginalDocx) "${scrubberCurrent}%" else "${scrubberCurrent + 1}/$scrubberTotal",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = pageColors.text
                            )
                            Slider(
                                value = scrubberCurrent.toFloat(),
                                onValueChange = { raw ->
                                    if (useOriginalDocx) {
                                        val pct = raw.coerceIn(0f, 100f)
                                        docxExternalTargetFraction = pct / 100f
                                        viewModel.onDocxProgressFractionChanged(pct / 100f)
                                    } else {
                                        val target = raw.roundToInt().coerceIn(0, scrubberTotal - 1)
                                        if (target != scrubberCurrent) {
                                            if (useOriginalPdfPages) {
                                                pdfExternalTargetPage = target
                                            } else if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                                                coroutineScope.launch { verticalListState.scrollToItem(target) }
                                            } else {
                                                coroutineScope.launch { pagerState.scrollToPage(target) }
                                            }
                                        }
                                    }
                                },
                                valueRange = 0f..(if (useOriginalDocx) 100f else (scrubberTotal - 1).toFloat()),
                                colors = SliderDefaults.colors(
                                    thumbColor = pageColors.accent,
                                    activeTrackColor = pageColors.accent
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${uiState.progressPercent}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = pageColors.accent
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .widthIn(max = if (isTablet) 520.dp else 400.dp)
                        .fillMaxWidth(),
                    shape = CircleShape,
                    color = opaqueChromeBg,
                    border = BorderStroke(1.dp, opaqueChromeBorder),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (isTablet) 24.dp else 10.dp,
                                vertical = 6.dp
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = viewModel::openToc) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.List,
                                contentDescription = "Table of Contents",
                                tint = pageColors.text
                            )
                        }
                        IconButton(onClick = { viewModel.togglePopover(ReaderPopover.BRIGHTNESS) }) {
                            Icon(
                                imageVector = Icons.Rounded.Brightness6,
                                contentDescription = "Brightness",
                                tint = if (uiState.activePopover == ReaderPopover.BRIGHTNESS) {
                                    pageColors.accent
                                } else {
                                    pageColors.text
                                }
                            )
                        }
                        IconButton(onClick = { viewModel.togglePopover(ReaderPopover.FONT) }) {
                            Icon(
                                imageVector = Icons.Rounded.FormatSize,
                                contentDescription = "Font Size",
                                tint = if (uiState.activePopover == ReaderPopover.FONT) {
                                    pageColors.accent
                                } else {
                                    pageColors.text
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
                                    pageColors.accent
                                } else {
                                    pageColors.text
                                }
                            )
                        }
                        IconButton(onClick = viewModel::openBookSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Reader Settings",
                                tint = pageColors.text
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
                val targetBlockIndex = viewModel.jumpToChapter(chapter, isOriginalPdf = useOriginalPdfPages)
                if (targetBlockIndex != null) {
                    if (useOriginalPdfPages && pdfPageCount > 0) {
                        val targetPdfPage = chapter.blocks.firstNotNullOfOrNull { it.pdfPageIndex }
                            ?.coerceIn(0, pdfPageCount - 1)
                            ?: run {
                                val docTotal = uiState.document?.totalCharacterCount ?: 0L
                                if (docTotal > 0L) {
                                    ((chapter.startOffset.toDouble() / docTotal.toDouble()) * (pdfPageCount - 1))
                                        .toInt()
                                        .coerceIn(0, pdfPageCount - 1)
                                } else {
                                    0
                                }
                            }
                        pdfExternalTargetPage = targetPdfPage
                    } else if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                        coroutineScope.launch {
                            verticalListState.scrollToItem(targetBlockIndex)
                        }
                    } else {
                        val targetPage = ReaderPaginator.pageIndexForBlockIndex(pages, targetBlockIndex)
                        coroutineScope.launch {
                            pagerState.scrollToPage(targetPage)
                        }
                    }
                }
            },
            onDismiss = viewModel::dismissToc
        )

        AnnotationsOverlay(
            visible = isAnnotationsVisible,
            annotations = uiState.annotations,
            onSelectAnnotation = { annotation ->
                if (useOriginalPdfPages && pdfPageCount > 0) {
                    val explicitPdfPage = annotation.position
                        .takeIf { it.startsWith("pdf_page:") }
                        ?.removePrefix("pdf_page:")
                        ?.toIntOrNull()
                    val targetPdfPage = explicitPdfPage?.coerceIn(0, pdfPageCount - 1)
                        ?: run {
                            val targetOffset = parseAnnotationOffset(annotation.position)
                            val matchedPdf = targetOffset?.let { off ->
                                uiState.flattenedBlocks.lastOrNull {
                                    it.block.startOffset <= off && it.block.pdfPageIndex != null
                                }?.block?.pdfPageIndex
                            }
                            matchedPdf?.coerceIn(0, pdfPageCount - 1)
                                ?: targetOffset?.let { off ->
                                    val docTotal = uiState.document?.totalCharacterCount ?: 0L
                                    if (docTotal > 0L) {
                                        ((off.toDouble() / docTotal.toDouble()) * (pdfPageCount - 1))
                                            .toInt()
                                            .coerceIn(0, pdfPageCount - 1)
                                    } else {
                                        null
                                    }
                                }
                        }
                    if (targetPdfPage != null) {
                        viewModel.recordJumpFrom(uiState.currentPdfPageIndex, targetPdfPage, isOriginalPdf = true)
                        pdfExternalTargetPage = targetPdfPage
                    }
                } else {
                    val explicitPdfPage = annotation.position
                        .takeIf { it.startsWith("pdf_page:") }
                        ?.removePrefix("pdf_page:")
                        ?.toIntOrNull()
                    val targetOffset = parseAnnotationOffset(annotation.position)
                        ?: explicitPdfPage?.let { pdfPg ->
                            uiState.flattenedBlocks.firstOrNull { (it.block.pdfPageIndex ?: -1) >= pdfPg }?.block?.startOffset
                        }
                    if (targetOffset != null) {
                        if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                            val targetBlock = uiState.flattenedBlocks.indexOfLast {
                                it.block.startOffset <= targetOffset
                            }.coerceAtLeast(0)
                            if (uiState.flattenedBlocks.isNotEmpty()) {
                                coroutineScope.launch {
                                    verticalListState.scrollToItem(targetBlock)
                                }
                            }
                        } else {
                            val targetPage = ReaderPaginator.pageIndexForOffset(pages, targetOffset)
                            coroutineScope.launch {
                                pagerState.scrollToPage(targetPage)
                            }
                        }
                    }
                }
                isAnnotationsVisible = false
            },
            onDeleteAnnotation = viewModel::deleteAnnotation,
            onUpdateAnnotationColor = viewModel::updateAnnotationColor,
            onDismiss = { isAnnotationsVisible = false }
        )

        // Return to Page X pill (10.mp4) when user jumped away
        val returnPage = uiState.jumpReturnPage
        AnimatedVisibility(
            visible = returnPage != null && !isOverlayOpen,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (uiState.isChromeVisible) 136.dp else 44.dp)
        ) {
            if (returnPage != null) {
                Surface(
                    shape = CircleShape,
                    color = glassColors.glassTint,
                    border = BorderStroke(1.dp, glassColors.primaryAccent.copy(alpha = 0.28f)),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Return to Page ${returnPage + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = glassColors.primaryAccent,
                            modifier = Modifier.clickable {
                                val returnIsPdf = uiState.jumpReturnIsPdf
                                val target = viewModel.consumeJumpReturnPage() ?: return@clickable
                                if (useOriginalPdfPages) {
                                    val pdfTarget = if (returnIsPdf) {
                                        target.coerceIn(0, (pdfPageCount - 1).coerceAtLeast(0))
                                    } else {
                                        uiState.currentPdfPageIndex.coerceIn(0, (pdfPageCount - 1).coerceAtLeast(0))
                                    }
                                    pdfExternalTargetPage = pdfTarget
                                } else if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                                    val maxIdx = (uiState.flattenedBlocks.size - 1).coerceAtLeast(0)
                                    val blockTarget = if (returnIsPdf) {
                                        uiState.flattenedBlocks.indexOfFirst { (it.block.pdfPageIndex ?: -1) >= target }
                                            .takeIf { it >= 0 } ?: 0
                                    } else {
                                        target
                                    }.coerceIn(0, maxIdx)
                                    coroutineScope.launch { verticalListState.scrollToItem(blockTarget) }
                                } else {
                                    val pageTarget = if (returnIsPdf) {
                                        val blk = uiState.flattenedBlocks.indexOfFirst { (it.block.pdfPageIndex ?: -1) >= target }
                                        if (blk >= 0) ReaderPaginator.pageIndexForBlockIndex(pages, blk) else 0
                                    } else {
                                        target
                                    }.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                                    coroutineScope.launch { pagerState.scrollToPage(pageTarget) }
                                }
                            }
                        )
                        IconButton(
                            onClick = viewModel::dismissJumpReturn,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                tint = glassColors.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Dedicated per-book Reader Settings sheet
        BookReaderSettingsSheet(
            visible = uiState.isBookSettingsVisible,
            bookTitle = uiState.book?.displayTitle ?: uiState.document?.title.orEmpty(),
            settings = bookSettings,
            isPdf = isPdf,
            isScannedPdf = isScannedPdf,
            reflowEnabled = uiState.settings.reflowEnabled,
            onToggleReflow = viewModel::setReflowEnabled,
            isDocx = isDocx,
            docxReflowEnabled = uiState.settings.docxReflowEnabled,
            onToggleDocxReflow = viewModel::setDocxReflowEnabled,
            tapToTurnPages = uiState.settings.tapToTurnPages,
            onToggleTapToTurnPages = viewModel::setTapToTurnPages,
            readerOrientation = uiState.settings.readerOrientation,
            onSelectReaderOrientation = viewModel::setReaderOrientation,
            onSelectColorMode = viewModel::setColorMode,
            onSelectPageFlipStyle = viewModel::setPageFlipStyle,
            onToggleVolumeButtonsFlip = viewModel::setVolumeButtonsFlip,
            onAdjustFontSize = viewModel::adjustBookFontSize,
            onSelectFontFamily = viewModel::setBookFontFamily,
            onSelectTextDirection = viewModel::setTextDirection,
            onSelectPageMarginDp = viewModel::setPageMarginDp,
            onSelectProgressMode = viewModel::setProgressIndicatorMode,
            onDismiss = viewModel::dismissBookSettings
        )

        if (uiState.isAboutDialogVisible) {
            val aboutCurrentPage = if (useOriginalPdfPages) {
                uiState.currentPdfPageIndex
            } else if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                ReaderPaginator.pageIndexForOffset(pages, uiState.currentOffset)
            } else {
                pagerState.currentPage
            }
            val aboutTotalPages = if (useOriginalPdfPages) {
                pdfPageCount.coerceAtLeast(1)
            } else {
                pages.size.coerceAtLeast(1)
            }
            AboutDocumentDialog(
                book = uiState.book,
                fallbackTitle = uiState.document?.title.orEmpty(),
                chapterCount = uiState.document?.chapters?.size ?: 0,
                currentPage = aboutCurrentPage,
                totalPages = aboutTotalPages,
                progressPercent = uiState.progressPercent,
                onDismiss = viewModel::dismissAboutDialog
            )
        }

        BookActionsOverlays(actionsViewModel = actionsViewModel)

        if (isOpenWithDialogVisible) {
            uiState.book?.let { targetBook ->
                OpenWithAppDialog(
                    book = targetBook,
                    onDismiss = { isOpenWithDialogVisible = false },
                    onSelectApp = { app ->
                        isOpenWithDialogVisible = false
                        OpenDocumentsManager.suppressNextLeaveHintGlobal()
                        BookFileSharer.openWithApp(context, targetBook, app)
                    },
                    onSystemChooser = {
                        isOpenWithDialogVisible = false
                        OpenDocumentsManager.suppressNextLeaveHintGlobal()
                        BookFileSharer.openWithChooser(context, targetBook)
                    }
                )
            }
        }

        uiState.selectedBlockForHighlight?.let { targetItem ->
            HighlightAnnotationDialog(
                blockText = targetItem.block.text,
                initialText = uiState.highlightInitialText,
                translatorBaseUrl = uiState.settings.translatorBaseUrl,
                useExternalDictionaryApp = uiState.settings.useExternalDictionaryApp,
                onAddToDictionary = { word -> viewModel.addWord(word) },
                onToggleBookmark = viewModel::toggleBookmark,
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

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun ReaderProgressIndicatorBar(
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
                    .height(3.dp),
                color = pageColors.accent,
                trackColor = pageColors.secondaryText.copy(alpha = 0.18f)
            )
        }
        ProgressIndicatorMode.PAGE_NUMBER -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${currentPage + 1} / $totalPages",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Serif
                    ),
                    color = pageColors.secondaryText
                )
            }
        }
        ProgressIndicatorMode.PERCENTAGE -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$progressPercent%",
                    style = MaterialTheme.typography.labelSmall,
                    color = pageColors.secondaryText
                )
            }
        }
    }
}

@Composable
private fun ReaderBlockView(
    block: DocumentBlock,
    filePath: String,
    baseFontSizeSp: Float,
    fontFamily: FontFamily,
    textColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    isBookProseMode: Boolean,
    isChapterOpening: Boolean,
    annotations: List<Annotation>
) {
    val styledText: AnnotatedString = remember(
        block,
        textColor,
        accentColor,
        annotations,
        isBookProseMode,
        isChapterOpening,
        baseFontSizeSp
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
                block.text.isNotEmpty() &&
                block.text.first().isLetter()
            ) {
                addStyle(
                    SpanStyle(
                        fontSize = (baseFontSizeSp * 1.55f).sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    ),
                    0,
                    1
                )
            }
            // Apply saved highlight annotations scoped to this block's position range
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
                        addStyle(
                            SpanStyle(background = Color(annotation.color.argbHex).copy(alpha = 0.35f)),
                            idx,
                            end
                        )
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
                        addStyle(
                            SpanStyle(background = Color(annotation.color.argbHex).copy(alpha = 0.35f)),
                            localStart,
                            localEnd
                        )
                    }
                }
            }
        }
    }

    when (block.type) {
        BlockType.HEADING_1 -> {
            Spacer(modifier = Modifier.size(if (isBookProseMode) 14.dp else 6.dp))
            Text(
                text = styledText,
                fontSize = (baseFontSizeSp * 1.45f).sp,
                lineHeight = (baseFontSizeSp * 1.85f).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                color = textColor,
                textAlign = if (isBookProseMode) TextAlign.Center else TextAlign.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (isBookProseMode) 10.dp else 0.dp)
            )
        }
        BlockType.HEADING_2 -> {
            Spacer(modifier = Modifier.size(if (isBookProseMode) 10.dp else 4.dp))
            Text(
                text = styledText,
                fontSize = (baseFontSizeSp * 1.25f).sp,
                lineHeight = (baseFontSizeSp * 1.65f).sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily,
                color = textColor,
                textAlign = if (isBookProseMode) TextAlign.Center else TextAlign.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (isBookProseMode) 6.dp else 0.dp)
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
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, textColor.copy(alpha = 0.14f)),
                    shadowElevation = 1.dp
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
                )
            )
        }
    }
}

@Composable
private fun ReaderTableBlockView(
    rows: List<List<String>>,
    baseFontSizeSp: Float,
    fontFamily: FontFamily,
    textColor: Color
) {
    if (rows.isEmpty()) return
    val maxCols = rows.maxOf { it.size }.coerceAtLeast(1)
    val needsHorizontalScroll = maxCols >= 3
    val colWidths = remember(rows, maxCols) {
        (0 until maxCols).map { colIdx ->
            val maxLen = rows.maxOfOrNull { row ->
                row.getOrNull(colIdx)?.lines()?.maxOfOrNull { it.length } ?: 0
            } ?: 8
            (maxLen * 7.5f + 24f).coerceIn(96f, 180f).dp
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
            Column(modifier = if (needsHorizontalScroll) Modifier else Modifier.fillMaxWidth()) {
                rows.forEachIndexed { rowIdx, row ->
                    if (rowIdx > 0) {
                        HorizontalDivider(thickness = 1.dp, color = borderColor)
                    }
                    Row(
                        modifier = Modifier
                            .then(if (needsHorizontalScroll) Modifier else Modifier.fillMaxWidth())
                            .background(if (rowIdx == 0) headerBg else Color.Transparent)
                    ) {
                        for (colIdx in 0 until maxCols) {
                            val cellText = row.getOrElse(colIdx) { "" }
                            Box(
                                modifier = Modifier
                                    .then(
                                        if (needsHorizontalScroll) {
                                            Modifier.width(colWidths[colIdx])
                                        } else {
                                            Modifier.weight(1f)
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
                                        lineBreak = LineBreak.Heading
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HighlightAnnotationDialog(
    blockText: String,
    initialText: String? = null,
    translatorBaseUrl: String,
    useExternalDictionaryApp: Boolean,
    onAddToDictionary: (String) -> Unit,
    onToggleBookmark: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (highlightedText: String, note: String?, color: AnnotationColor) -> Unit
) {
    val glassColors = LocalGlassColors.current
    val context = LocalContext.current
    var selectedText by remember(blockText, initialText) {
        mutableStateOf((initialText?.takeIf { it.isNotBlank() } ?: blockText).take(240))
    }
    var noteText by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(AnnotationColor.YELLOW) }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .imePadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassPanel(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(28.dp),
            tintAlpha = 0.92f,
            blurRadius = 26.dp,
            shadowElevation = 20.dp,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = LocalAppStrings.current.highlightAndNote,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary
                )

                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = glassColors.textPrimary,
                    unfocusedTextColor = glassColors.textPrimary,
                    cursorColor = glassColors.primaryAccent,
                    focusedBorderColor = glassColors.primaryAccent,
                    unfocusedBorderColor = glassColors.textSecondary.copy(alpha = 0.35f),
                    focusedLabelColor = glassColors.primaryAccent,
                    unfocusedLabelColor = glassColors.textSecondary
                )

                OutlinedTextField(
                    value = selectedText,
                    onValueChange = { selectedText = it },
                    label = { Text("Highlighted text") },
                    maxLines = 3,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssistChip(
                        onClick = {
                            OpenDocumentsManager.suppressNextLeaveHintGlobal()
                            ExternalLookupHelper.openTranslator(
                                context = context,
                                text = selectedText,
                                baseUrl = translatorBaseUrl
                            )
                        },
                        label = { Text("Translate") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    val clipboard = LocalClipboardManager.current
                    AssistChip(
                        onClick = {
                            val trimmed = selectedText.trim()
                            if (trimmed.isNotEmpty()) {
                                clipboard.setText(AnnotatedString(trimmed))
                                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                            }
                        },
                        label = { Text("Copy") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    AssistChip(
                        onClick = {
                            onToggleBookmark()
                            Toast.makeText(context, "Bookmark toggled", Toast.LENGTH_SHORT).show()
                        },
                        label = { Text("Bookmark") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    AssistChip(
                        onClick = {
                            val trimmed = selectedText.trim()
                            if (trimmed.isNotEmpty()) {
                                if (useExternalDictionaryApp) {
                                    OpenDocumentsManager.suppressNextLeaveHintGlobal()
                                    ExternalLookupHelper.lookupInExternalDictionary(context, trimmed)
                                } else {
                                    onAddToDictionary(trimmed)
                                    Toast.makeText(
                                        context,
                                        "Added \"$trimmed\" to Dictionary",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        label = { Text("Dictionary") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.LibraryBooks,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    AssistChip(
                        onClick = {
                            OpenDocumentsManager.suppressNextLeaveHintGlobal()
                            ExternalLookupHelper.openWebSearch(context, selectedText)
                        },
                        label = { Text("Web Search") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }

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
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text(LocalAppStrings.current.cancel)
                    }
                    Spacer(modifier = Modifier.size(10.dp))
                    Button(
                        onClick = { onSave(selectedText, noteText, selectedColor) },
                        colors = ButtonDefaults.buttonColors(containerColor = glassColors.primaryAccent)
                    ) {
                        Text(LocalAppStrings.current.save)
                    }
                }
            }
        }
    }
}

private fun parseAnnotationOffset(position: String): Long? {
    return if (position.startsWith("bookmark:")) {
        position.removePrefix("bookmark:").toLongOrNull()
    } else {
        position.substringBefore(":").toLongOrNull()
    }
}

@Composable
private fun AnnotationsOverlay(
    visible: Boolean,
    annotations: List<Annotation>,
    onSelectAnnotation: (Annotation) -> Unit,
    onDeleteAnnotation: (Long) -> Unit,
    onUpdateAnnotationColor: (Annotation, AnnotationColor) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val sortedAnnotations = remember(annotations) {
        annotations.sortedByDescending { it.timestamp }
    }
    val nestedGroupBg = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        Color.Black.copy(alpha = 0.04f)
    }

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
                LiquidGlassPanel(
                    modifier = Modifier
                        .widthIn(max = 580.dp)
                        .fillMaxWidth()
                        .fillMaxHeight(0.70f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
                    tintAlpha = 0.92f,
                    blurRadius = 26.dp,
                    shadowElevation = 20.dp,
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
                                .padding(top = 10.dp),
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
                                    .border(
                                        width = 0.5.dp,
                                        color = Color.White.copy(alpha = 0.35f),
                                        shape = CircleShape
                                    )
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 14.dp, start = 4.dp, end = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Notes & Highlights",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = glassColors.textPrimary
                            )
                            LiquidGlassCircleButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Close Notes & Highlights",
                                onClick = onDismiss,
                                size = 36.dp
                            )
                        }

                        if (sortedAnnotations.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No notes, highlights, or bookmarks yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glassColors.textSecondary
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(nestedGroupBg),
                                contentPadding = PaddingValues(vertical = 8.dp)
                            ) {
                                items(sortedAnnotations, key = { it.id }) { annotation ->
                                    val isBookmark = annotation.position.startsWith("bookmark:")
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectAnnotation(annotation) }
                                            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isBookmark) glassColors.secondaryTint
                                                            else Color(annotation.color.argbHex)
                                                        )
                                                )
                                                Text(
                                                    text = if (isBookmark) "Bookmark" else "Highlight",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = glassColors.primaryAccent
                                                )
                                            }
                                            Text(
                                                text = annotation.highlightedText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = glassColors.textPrimary,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!annotation.note.isNullOrBlank()) {
                                                Text(
                                                    text = annotation.note,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = glassColors.textSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (!isBookmark) {
                                                Row(
                                                    modifier = Modifier.padding(top = 4.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    AnnotationColor.entries.forEach { colorOption ->
                                                        val isCurrent = annotation.color == colorOption
                                                        Box(
                                                            modifier = Modifier
                                                                .size(if (isCurrent) 20.dp else 16.dp)
                                                                .clip(CircleShape)
                                                                .background(Color(colorOption.argbHex))
                                                                .then(
                                                                    if (isCurrent) {
                                                                        Modifier.border(2.dp, glassColors.textPrimary, CircleShape)
                                                                    } else {
                                                                        Modifier
                                                                    }
                                                                )
                                                                .clickable {
                                                                    onUpdateAnnotationColor(annotation, colorOption)
                                                                }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        IconButton(
                                            onClick = { onDeleteAnnotation(annotation.id) }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete annotation",
                                                tint = glassColors.textSecondary
                                            )
                                        }
                                    }
                                    HorizontalDivider(
                                        color = glassColors.textSecondary.copy(alpha = 0.12f),
                                        modifier = Modifier.padding(horizontal = 16.dp)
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
