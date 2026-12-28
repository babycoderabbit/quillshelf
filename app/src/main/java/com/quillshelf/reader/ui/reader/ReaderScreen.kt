package com.quillshelf.reader.ui.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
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
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.core.view.WindowCompat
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
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
import com.quillshelf.reader.domain.model.ReaderColorMode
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
    val openDocumentsCount by viewModel.openDocumentsCount.collectAsStateWithLifecycle()
    val glassColors = LocalGlassColors.current
    val snackbarHostState = remember { SnackbarHostState() }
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
    var committedViewportWidthDp by remember { mutableFloatStateOf(0f) }
    var committedViewportHeightDp by remember { mutableFloatStateOf(0f) }
    var committedFontSizeSp by remember { mutableFloatStateOf(bookSettings.fontSizeSp) }
    var committedPageMarginDp by remember { mutableIntStateOf(bookSettings.pageMarginDp) }
    var committedIsLandscape by remember { mutableStateOf(isLandscape) }

    val pages = remember(
        uiState.flattenedBlocks,
        committedFontSizeSp,
        committedPageMarginDp,
        committedIsLandscape,
        committedViewportWidthDp,
        committedViewportHeightDp,
        bookSettings.fontFamily
    ) {
        ReaderPaginator.paginate(
            blocks = uiState.flattenedBlocks,
            fontSizeSp = committedFontSizeSp,
            pageMarginDp = committedPageMarginDp,
            isLandscape = committedIsLandscape,
            viewportWidthDp = committedViewportWidthDp,
            viewportHeightDp = committedViewportHeightDp,
            fontFamily = bookSettings.fontFamily
        )
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { pages.size.coerceAtLeast(1) }
    )
    val verticalListState = rememberLazyListState()
    var pdfExternalTargetPage by remember { mutableStateOf<Int?>(null) }
    var docxExternalTargetFraction by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(
        measuredViewportWidthDp,
        measuredViewportHeightDp,
        bookSettings.fontSizeSp,
        bookSettings.pageMarginDp,
        isLandscape,
        pagerState.isScrollInProgress
    ) {
        if (!pagerState.isScrollInProgress) {
            if (measuredViewportWidthDp > 0f &&
                (committedViewportWidthDp == 0f || kotlin.math.abs(measuredViewportWidthDp - committedViewportWidthDp) > 8f)
            ) {
                committedViewportWidthDp = measuredViewportWidthDp
            }
            if (measuredViewportHeightDp > 0f &&
                (committedViewportHeightDp == 0f || kotlin.math.abs(measuredViewportHeightDp - committedViewportHeightDp) > 8f)
            ) {
                committedViewportHeightDp = measuredViewportHeightDp
            }
            committedFontSizeSp = bookSettings.fontSizeSp
            committedPageMarginDp = bookSettings.pageMarginDp
            committedIsLandscape = isLandscape
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (!scrolling && kotlin.math.abs(pagerState.currentPageOffsetFraction) > 0.01f) {
                    pagerState.scrollToPage(pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0)))
                }
            }
    }

    val isPdf = uiState.book?.format == BookFormat.PDF
    val isDocx = uiState.book?.format == BookFormat.DOCX
    val pdfPageCount = uiState.document?.pdfPageCount ?: 0
    val isScannedPdf = isPdf && pdfPageCount > 0 && (uiState.document?.totalCharacterCount ?: 0L) < 100L
    val useOriginalPdfPages = isPdf && pdfPageCount > 0 && (isScannedPdf || !uiState.settings.reflowEnabled)
    val useOriginalDocx = isDocx && !uiState.settings.docxReflowEnabled
    var previousUseOriginalPdfPages by remember(uiState.document?.bookId) { mutableStateOf(useOriginalPdfPages) }
    var previousUseOriginalDocx by remember(uiState.document?.bookId) { mutableStateOf(useOriginalDocx) }
    var isTransitioningMode by remember { mutableStateOf(false) }
    var activeReflowSelection by remember { mutableStateOf<ActiveReflowSelection?>(null) }
    var activeSelectionSelectAll by remember { mutableStateOf<(() -> Unit)?>(null) }
    var isDraggingReflowHandle by remember { mutableStateOf(false) }
    var dragLoupeState by remember { mutableStateOf<ReflowDragLoupeState?>(null) }
    var editingExistingAnnotation by remember { mutableStateOf<Annotation?>(null) }
    var docxSelectedText by remember(uiState.document?.bookId) { mutableStateOf<String?>(null) }
    var docxSelectionBounds by remember(uiState.document?.bookId) { mutableStateOf<Rect?>(null) }
    var docxClearSelectionSignal by remember(uiState.document?.bookId) { mutableIntStateOf(0) }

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
    val dropCapColor = remember(bookSettings.colorMode, pageColors, isDarkPage) {
        when (bookSettings.colorMode) {
            ReaderColorMode.HIGH_CONTRAST -> pageColors.accent
            ReaderColorMode.BLACK,
            ReaderColorMode.GRAY_SOFT -> lerp(pageColors.accent, Color.White, 0.38f)
            ReaderColorMode.FOLLOW_SYSTEM -> if (isDarkPage) {
                if (pageColors.accent.luminance() < 0.62f) {
                    lerp(pageColors.accent, Color.White, 0.55f)
                } else {
                    pageColors.accent
                }
            } else {
                pageColors.accent
            }
            ReaderColorMode.WHITE,
            ReaderColorMode.SEPIA -> pageColors.accent
        }
    }
    val opaqueChromeBg = if (isDarkPage) Color(0xFF1A1C20) else Color(0xFFF3F4F8)
    val opaqueChromeBorder = pageColors.secondaryText.copy(alpha = 0.24f)

    val currentView = LocalView.current
    val useLightSystemBars = !isDarkPage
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

    // Mode transition & initial Original PDF / DOCX restore ONLY (never re-runs on pages recomposition)
    LaunchedEffect(uiState.document?.bookId, useOriginalPdfPages, useOriginalDocx) {
        val modeChanged = previousUseOriginalPdfPages != useOriginalPdfPages ||
            previousUseOriginalDocx != useOriginalDocx
        val transitioningToOriginalPdf = !previousUseOriginalPdfPages && useOriginalPdfPages
        if (modeChanged) {
            reflowZoomScale = 1f
            reflowPanOffset = Offset.Zero
            activeReflowSelection = null
            activeSelectionSelectAll = null
            isDraggingReflowHandle = false
            dragLoupeState = null
            docxSelectedText = null
            docxSelectionBounds = null
            viewModel.dismissJumpReturn()
        }
        previousUseOriginalDocx = useOriginalDocx
        if (useOriginalDocx) {
            previousUseOriginalPdfPages = false
            hasRestoredPosition = true
            isTransitioningMode = false
            return@LaunchedEffect
        }
        if (useOriginalPdfPages) {
            if (!hasRestoredPosition || transitioningToOriginalPdf) {
                isTransitioningMode = true
                pdfExternalTargetPage = uiState.currentPdfPageIndex.coerceIn(0, (pdfPageCount - 1).coerceAtLeast(0))
                hasRestoredPosition = true
            }
            previousUseOriginalPdfPages = true
        }
    }

    // Reflowed mode position restore & pagination sync
    LaunchedEffect(uiState.document?.bookId, pages, bookSettings.pageFlipStyle, useOriginalPdfPages, useOriginalDocx) {
        if (useOriginalDocx || useOriginalPdfPages) {
            return@LaunchedEffect
        }
        val transitioningFromOriginalPdf = previousUseOriginalPdfPages
        previousUseOriginalPdfPages = false
        reflowZoomScale = 1f
        reflowPanOffset = Offset.Zero
        val doc = uiState.document
        isTransitioningMode = true
        try {
            if (doc != null && !hasRestoredPosition) {
                val targetBlock = if (uiState.currentOffset > 0L && uiState.flattenedBlocks.isNotEmpty()) {
                    uiState.flattenedBlocks.indexOfLast {
                        it.block.startOffset <= uiState.currentOffset
                    }.takeIf { it >= 0 } ?: uiState.initialScrollBlockIndex
                } else if (doc.format == BookFormat.PDF && uiState.currentPdfPageIndex > 0) {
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
                } else if (!pagerState.isScrollInProgress) {
                    val targetPage = if (uiState.currentOffset > 0L) {
                        ReaderPaginator.pageIndexForOffset(pages, uiState.currentOffset)
                    } else if (doc.format == BookFormat.PDF && uiState.currentPdfPageIndex > 0 && uiState.flattenedBlocks.isNotEmpty()) {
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
                    if (transitioningFromOriginalPdf && uiState.flattenedBlocks.isNotEmpty()) {
                        val blockOffset = uiState.flattenedBlocks.getOrNull(targetBlock)?.block?.startOffset ?: 0L
                        val mappedPage = ReaderPaginator.pageIndexForOffset(pages, blockOffset)
                        viewModel.onVisibleBlockChanged(
                            firstVisibleIndex = targetBlock,
                            isAtBottom = false,
                            pageIndex = mappedPage,
                            totalPages = pages.size.coerceAtLeast(1)
                        )
                    }
                } else if (!pagerState.isScrollInProgress) {
                    val clampedPage = (if (exactPdfBlock != null) {
                        ReaderPaginator.pageIndexForBlockIndex(pages, exactPdfBlock)
                    } else {
                        ReaderPaginator.pageIndexForOffset(pages, uiState.currentOffset)
                    }).coerceIn(0, pages.lastIndex)
                    if (pagerState.currentPage != clampedPage) {
                        pagerState.scrollToPage(clampedPage)
                    }
                    if (transitioningFromOriginalPdf) {
                        val page = pages.getOrNull(clampedPage)
                        if (page != null) {
                            viewModel.onPageChanged(
                                pageIndex = clampedPage,
                                totalPages = pages.size,
                                pageStartOffset = page.startOffset,
                                isLastPage = clampedPage == pages.lastIndex,
                                pageEndOffset = page.endOffset
                            )
                        }
                    }
                }
            }
        } finally {
            isTransitioningMode = false
        }
    }

    LaunchedEffect(pagerState.currentPage, verticalListState.isScrollInProgress) {
        if (!isDraggingReflowHandle) {
            activeReflowSelection = null
            activeSelectionSelectAll = null
        }
    }

    BackHandler(enabled = activeReflowSelection != null || docxSelectedText != null) {
        activeReflowSelection = null
        activeSelectionSelectAll = null
        isDraggingReflowHandle = false
        dragLoupeState = null
        if (docxSelectedText != null) {
            docxSelectedText = null
            docxSelectionBounds = null
            docxClearSelectionSignal++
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

    LaunchedEffect(verticalListState, uiState.flattenedBlocks, pages, hasRestoredPosition, bookSettings.pageFlipStyle, useOriginalPdfPages, useOriginalDocx) {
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
                val blockOffset = uiState.flattenedBlocks.getOrNull(blockIdx)?.block?.startOffset ?: 0L
                val mappedPage = if (isAtBottom) {
                    (pages.size - 1).coerceAtLeast(0)
                } else {
                    ReaderPaginator.pageIndexForOffset(pages, blockOffset)
                }
                viewModel.onVisibleBlockChanged(
                    firstVisibleIndex = blockIdx,
                    isAtBottom = isAtBottom,
                    pageIndex = mappedPage,
                    totalPages = pages.size.coerceAtLeast(1)
                )
            }
    }

    val viewportWidthPx = remember { mutableFloatStateOf(0f) }
    val viewportHeightPx = remember { mutableFloatStateOf(0f) }

    DisposableEffect(
        bookSettings.volumeButtonsFlip,
        bookSettings.pageFlipStyle,
        uiState.settings.defaultFlipAnimation,
        useOriginalPdfPages,
        useOriginalDocx,
        pagerState,
        verticalListState,
        pages.size,
        uiState.flattenedBlocks.size
    ) {
        var registeredHandler: ((Int) -> Boolean)? = null
        if (!useOriginalPdfPages && !useOriginalDocx) {
            if (bookSettings.volumeButtonsFlip) {
                val handler: (Int) -> Boolean = { delta ->
                    if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                        val stepPx = (viewportHeightPx.floatValue * 0.85f).coerceAtLeast(180f) * delta
                        val canScroll = if (delta > 0) {
                            verticalListState.canScrollForward
                        } else {
                            verticalListState.canScrollBackward
                        }
                        if (canScroll) {
                            coroutineScope.launch { verticalListState.animateScrollBy(stepPx) }
                            true
                        } else {
                            false
                        }
                    } else {
                        val next = (pagerState.currentPage + delta).coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                        if (next != pagerState.currentPage) {
                            coroutineScope.launch {
                                if (uiState.settings.defaultFlipAnimation) {
                                    pagerState.animateScrollToPage(next)
                                } else {
                                    pagerState.scrollToPage(next)
                                }
                            }
                            true
                        } else {
                            false
                        }
                    }
                }
                registeredHandler = handler
                VolumeKeyPageTurnDispatcher.onVolumePageTurn = handler
            } else {
                VolumeKeyPageTurnDispatcher.onVolumePageTurn = null
            }
        }
        onDispose {
            if (registeredHandler != null && VolumeKeyPageTurnDispatcher.onVolumePageTurn === registeredHandler) {
                VolumeKeyPageTurnDispatcher.onVolumePageTurn = null
            }
        }
    }

    val activeCurrentPage = when {
        useOriginalPdfPages -> uiState.currentPdfPageIndex.coerceIn(0, (pdfPageCount - 1).coerceAtLeast(0))
        bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL ->
            ReaderPaginator.pageIndexForOffset(pages, uiState.currentOffset)
        else -> pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    }
    val activeTotalPages = if (useOriginalPdfPages) {
        pdfPageCount.coerceAtLeast(1)
    } else {
        pages.size.coerceAtLeast(1)
    }
    val displayedProgressPercent = when {
        useOriginalDocx -> uiState.progressPercent.coerceIn(0, 100)
        isPdf && pdfPageCount > 0 -> ChapterProgressHelper.computePageProgressPercent(
            uiState.currentPdfPageIndex.coerceIn(0, (pdfPageCount - 1).coerceAtLeast(0)),
            pdfPageCount
        )
        else -> ChapterProgressHelper.computePageProgressPercent(activeCurrentPage, activeTotalPages)
    }

    val collectionsSheetIds by actionsViewModel.collectionsSheetBookIds.collectAsStateWithLifecycle()
    val isOverlayOpen = uiState.isTocVisible ||
        uiState.isBookSettingsVisible ||
        uiState.isAboutDialogVisible ||
        isAnnotationsVisible ||
        isOpenWithDialogVisible ||
        collectionsSheetIds != null ||
        uiState.selectedBlockForHighlight != null ||
        editingExistingAnnotation != null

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
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                uiState.isLoading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = pageColors.accent)
                        val loadingTitle = uiState.book?.displayTitle ?: uiState.document?.title
                        if (!loadingTitle.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = loadingTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = pageColors.secondaryText,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
                        val blockIndexById = remember(uiState.flattenedBlocks) {
                            uiState.flattenedBlocks.withIndex().associate { it.value.id to it.index }
                        }
                        val visibleBlockRegistry = remember(uiState.document?.bookId) {
                            mutableMapOf<Int, BlockLayoutEntry>()
                        }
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
                                        .verticalScroll(
                                            state = rememberScrollState(),
                                            enabled = !isDraggingReflowHandle
                                        )
                                        .padding(
                                            horizontal = bookSettings.pageMarginDp.dp,
                                            vertical = if (isLandscape) 44.dp else 56.dp
                                        ),
                                    verticalArrangement = Arrangement.spacedBy(
                                        if (isBookProseMode) 6.dp else 14.dp
                                    )
                                ) {
                                    if (isBookProseMode && runningTitle.isNotBlank()) {
                                        Text(
                                            text = runningTitle.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = composeFontFamily,
                                                letterSpacing = 1.4.sp,
                                                fontSize = 10.sp
                                            ),
                                            color = pageColors.secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 12.dp)
                                                .graphicsLayer {
                                                    alpha = if (uiState.isChromeVisible) 0f else 1f
                                                }
                                        )
                                    }
                                    val pageBlocks = page?.blocks.orEmpty()
                                    pageBlocks.forEach { item ->
                                        val bIdx = blockIndexById[item.id] ?: 0
                                        val prevIdx = bIdx - 1
                                        val prevType = if (prevIdx >= 0) {
                                            uiState.flattenedBlocks.getOrNull(prevIdx)?.block?.type
                                        } else {
                                            null
                                        }
                                        val isChapterOpening = isRealChapterOpeningParagraph(
                                            block = item.block,
                                            previousBlockType = prevType
                                        )
                                        ReaderBlockView(
                                            item = item,
                                            blockIndex = bIdx,
                                            filePath = currentFilePath,
                                            baseFontSizeSp = bookSettings.fontSizeSp,
                                            fontFamily = composeFontFamily,
                                            textColor = pageColors.text,
                                            secondaryColor = pageColors.secondaryText,
                                            accentColor = pageColors.accent,
                                            dropCapColor = dropCapColor,
                                            isBookProseMode = isBookProseMode,
                                            isChapterOpening = isChapterOpening,
                                            annotations = uiState.annotations,
                                            activeSelection = activeReflowSelection,
                                            flattenedBlocks = uiState.flattenedBlocks,
                                            visibleBlockRegistry = visibleBlockRegistry,
                                            onBlockLayoutUpdated = { id, entry ->
                                                visibleBlockRegistry[id] = entry
                                            },
                                            onBlockDisposed = { id ->
                                                visibleBlockRegistry.remove(id)
                                            },
                                            onSelectionStateChanged = { newSel, selectAll ->
                                                activeReflowSelection = newSel
                                                activeSelectionSelectAll = selectAll
                                            },
                                            onDragLoupeChanged = { dragging, loupe ->
                                                isDraggingReflowHandle = dragging
                                                dragLoupeState = loupe
                                            },
                                            onClearSelection = {
                                                activeReflowSelection = null
                                                activeSelectionSelectAll = null
                                                isDraggingReflowHandle = false
                                                dragLoupeState = null
                                            }
                                        )
                                    }
                                }
                            }

                            val edgeTapPx = with(density) { 48.dp.toPx() }
                            val topSafeTapPx = with(density) { 96.dp.toPx() }
                            val bottomSafeTapPx = with(density) { 120.dp.toPx() }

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
                                                    if (activeReflowSelection != null) {
                                                        activeReflowSelection = null
                                                        activeSelectionSelectAll = null
                                                    } else if (reflowZoomScale > 1.05f) {
                                                        reflowZoomScale = 1f
                                                        reflowPanOffset = Offset.Zero
                                                    } else {
                                                        reflowZoomScale = 2f
                                                    }
                                                },
                                                onSingleTap = { tapOffset ->
                                                    if (activeReflowSelection != null) {
                                                        activeReflowSelection = null
                                                        activeSelectionSelectAll = null
                                                        return@twoFingerPinchZoom
                                                    }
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
                                                                    coroutineScope.launch {
                                                                        if (uiState.settings.defaultFlipAnimation) {
                                                                            pagerState.animateScrollToPage(prev)
                                                                        } else {
                                                                            pagerState.scrollToPage(prev)
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                            tapOffset.x >= w - edgeTapPx -> {
                                                                val next = (pagerState.currentPage + 1).coerceAtMost((pages.size - 1).coerceAtLeast(0))
                                                                if (next != pagerState.currentPage) {
                                                                    coroutineScope.launch {
                                                                        if (uiState.settings.defaultFlipAnimation) {
                                                                            pagerState.animateScrollToPage(next)
                                                                        } else {
                                                                            pagerState.scrollToPage(next)
                                                                        }
                                                                    }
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
                                    val clipboardManager = LocalClipboardManager.current
                                    val initialDocxFraction = remember(uiState.document?.bookId, useOriginalDocx) {
                                        val doc = uiState.document
                                        if (doc != null && doc.totalCharacterCount > 0L) {
                                            doc.offsetToPercentage(uiState.currentOffset).coerceIn(0f, 1f)
                                        } else {
                                            (uiState.progressPercent / 100f).coerceIn(0f, 1f)
                                        }
                                    }
                                    var docxBarHeightPx by remember {
                                        mutableFloatStateOf(with(density) { 124.dp.toPx() })
                                    }
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        DocxOriginalViewer(
                                            filePath = uiState.book?.filePath.orEmpty(),
                                            initialProgressFraction = initialDocxFraction,
                                            externalTargetFraction = docxExternalTargetFraction,
                                            onExternalTargetConsumed = { docxExternalTargetFraction = null },
                                            onProgressChanged = viewModel::onDocxProgressFractionChanged,
                                            onTap = viewModel::toggleChrome,
                                            onTextSelected = { selected, bounds ->
                                                docxSelectedText = selected
                                                docxSelectionBounds = bounds
                                            },
                                            onSelectionCleared = {
                                                docxSelectedText = null
                                                docxSelectionBounds = null
                                            },
                                            clearSelectionSignal = docxClearSelectionSignal,
                                            volumeButtonsFlip = bookSettings.volumeButtonsFlip,
                                            pageColors = pageColors,
                                            modifier = Modifier.fillMaxSize()
                                        )

                                        val selectedDocx = docxSelectedText
                                        val boundsDocx = docxSelectionBounds
                                        if (!selectedDocx.isNullOrEmpty() && boundsDocx != null) {
                                            val gapPx = with(density) { 26.dp.toPx() }
                                            val belowGapPx = with(density) { 34.dp.toPx() }
                                            val minTopPx = with(density) { (if (uiState.isChromeVisible) 76.dp else 12.dp).toPx() }
                                            val bottomMarginPx = with(density) { (if (uiState.isChromeVisible) 168.dp else 14.dp).toPx() }
                                            val viewH = viewportHeightPx.floatValue.coerceAtLeast(1f)
                                            val localTop = boundsDocx.top.coerceIn(0f, viewH)
                                            val localBottom = boundsDocx.bottom.coerceIn(localTop, viewH)
                                            val maxBottomY = (viewH - docxBarHeightPx - bottomMarginPx)
                                                .coerceAtLeast(minTopPx)
                                            val aboveY = localTop - docxBarHeightPx - gapPx
                                            val anchorY = when {
                                                aboveY >= minTopPx -> aboveY
                                                localBottom + belowGapPx <= maxBottomY -> localBottom + belowGapPx
                                                else -> maxBottomY
                                            }.coerceIn(minTopPx, maxBottomY)
                                            val clearDocxSelection = {
                                                docxSelectedText = null
                                                docxSelectionBounds = null
                                                docxClearSelectionSignal++
                                            }
                                            ReflowSelectionFloatingBar(
                                                existingAnnotation = null,
                                                surfaceColor = opaqueChromeBg,
                                                borderColor = opaqueChromeBorder,
                                                contentColor = pageColors.text,
                                                secondaryContentColor = pageColors.secondaryText,
                                                onSelectColor = { color ->
                                                    val text = selectedDocx
                                                    clearDocxSelection()
                                                    viewModel.saveTextHighlight(text, color)
                                                    Toast.makeText(context, "Highlight saved", Toast.LENGTH_SHORT).show()
                                                },
                                                onCopy = {
                                                    val text = selectedDocx
                                                    clearDocxSelection()
                                                    clipboardManager.setText(AnnotatedString(text))
                                                    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                                },
                                                onNote = {
                                                    val text = selectedDocx
                                                    clearDocxSelection()
                                                    val matchedBlock = uiState.flattenedBlocks.firstOrNull {
                                                        it.block.text.contains(text)
                                                    } ?: uiState.flattenedBlocks.firstOrNull {
                                                        it.block.startOffset >= uiState.currentOffset
                                                    } ?: ReaderBlockItem(
                                                        id = -1,
                                                        chapterIndex = uiState.document?.chapterAtOffset(uiState.currentOffset)?.orderIndex ?: 0,
                                                        block = DocumentBlock(
                                                            type = BlockType.PARAGRAPH,
                                                            text = text,
                                                            startOffset = uiState.currentOffset
                                                        )
                                                    )
                                                    viewModel.onRequestHighlight(matchedBlock, initialText = text)
                                                },
                                                onDelete = null,
                                                onTranslate = {
                                                    val text = selectedDocx
                                                    clearDocxSelection()
                                                    viewModel.suppressNextLeaveHint()
                                                    ExternalLookupHelper.openTranslator(
                                                        context = context,
                                                        baseUrl = uiState.settings.translatorBaseUrl,
                                                        text = text
                                                    )
                                                },
                                                onDictionary = {
                                                    val text = selectedDocx
                                                    clearDocxSelection()
                                                    viewModel.addWord(text)
                                                    if (uiState.settings.useExternalDictionaryApp) {
                                                        viewModel.suppressNextLeaveHint()
                                                        ExternalLookupHelper.lookupInExternalDictionary(context, text)
                                                    } else {
                                                        Toast.makeText(context, "Added to dictionary", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                onSelectAll = null,
                                                onAllHighlights = {
                                                    clearDocxSelection()
                                                    isAnnotationsVisible = true
                                                },
                                                onWebSearch = {
                                                    val text = selectedDocx
                                                    clearDocxSelection()
                                                    viewModel.suppressNextLeaveHint()
                                                    ExternalLookupHelper.openWebSearch(context, text)
                                                },
                                                onShare = {
                                                    val text = selectedDocx
                                                    clearDocxSelection()
                                                    viewModel.suppressNextLeaveHint()
                                                    sharePlainText(context, text)
                                                },
                                                onProcessTextApp = { app ->
                                                    val text = selectedDocx
                                                    clearDocxSelection()
                                                    viewModel.suppressNextLeaveHint()
                                                    launchProcessTextAppLocal(context, app, text)
                                                },
                                                modifier = Modifier
                                                    .align(Alignment.TopCenter)
                                                    .offset { IntOffset(0, anchorY.roundToInt()) }
                                                    .padding(horizontal = 12.dp)
                                                    .onSizeChanged { size ->
                                                        if (size.height > 0) {
                                                            docxBarHeightPx = size.height.toFloat()
                                                        }
                                                    }
                                            )
                                        }
                                    }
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
                                    var reflowBoxOriginInRoot by remember { mutableStateOf(Offset.Zero) }
                                    var floatingBarHeightPx by remember {
                                        mutableFloatStateOf(with(density) { 124.dp.toPx() })
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .onGloballyPositioned { coords ->
                                                reflowBoxOriginInRoot = coords.positionInRoot()
                                            }
                                    ) {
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
                                                        pageSize = PageSize.Fill,
                                                        pageSpacing = 0.dp,
                                                        contentPadding = PaddingValues(0.dp),
                                                        beyondViewportPageCount = 1,
                                                        flingBehavior = PagerDefaults.flingBehavior(
                                                            state = pagerState,
                                                            pagerSnapDistance = PagerSnapDistance.atMost(1)
                                                        ),
                                                        userScrollEnabled = reflowZoomScale <= 1.05f && !isDraggingReflowHandle,
                                                        modifier = Modifier.fillMaxSize()
                                                    ) { pageIndex ->
                                                        Box(modifier = Modifier.fillMaxSize()) {
                                                            pageContent(pageIndex)
                                                        }
                                                    }
                                                }
                                                PageFlipStyle.VERTICAL -> {
                                                    LazyColumn(
                                                        state = verticalListState,
                                                        userScrollEnabled = !isDraggingReflowHandle,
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
                                                            val prevType = uiState.flattenedBlocks
                                                                .getOrNull(idx - 1)?.block?.type
                                                            val isChapterOpening = isRealChapterOpeningParagraph(
                                                                block = item.block,
                                                                previousBlockType = prevType
                                                            )
                                                            ReaderBlockView(
                                                                item = item,
                                                                blockIndex = idx,
                                                                filePath = currentFilePath,
                                                                baseFontSizeSp = bookSettings.fontSizeSp,
                                                                fontFamily = composeFontFamily,
                                                                textColor = pageColors.text,
                                                                secondaryColor = pageColors.secondaryText,
                                                                accentColor = pageColors.accent,
                                                                dropCapColor = dropCapColor,
                                                                isBookProseMode = isBookProseMode,
                                                                isChapterOpening = isChapterOpening,
                                                                annotations = uiState.annotations,
                                                                activeSelection = activeReflowSelection,
                                                                flattenedBlocks = uiState.flattenedBlocks,
                                                                visibleBlockRegistry = visibleBlockRegistry,
                                                                onBlockLayoutUpdated = { id, entry ->
                                                                    visibleBlockRegistry[id] = entry
                                                                },
                                                                onBlockDisposed = { id ->
                                                                    visibleBlockRegistry.remove(id)
                                                                },
                                                                onSelectionStateChanged = { newSel, selectAll ->
                                                                    activeReflowSelection = newSel
                                                                    activeSelectionSelectAll = selectAll
                                                                },
                                                                onDragLoupeChanged = { dragging, loupe ->
                                                                    isDraggingReflowHandle = dragging
                                                                    dragLoupeState = loupe
                                                                },
                                                                onClearSelection = {
                                                                    activeReflowSelection = null
                                                                    activeSelectionSelectAll = null
                                                                    isDraggingReflowHandle = false
                                                                    dragLoupeState = null
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        val selection = activeReflowSelection
                                        if (selection != null) {
                                            ReflowTeardropHandleOverlay(
                                                selection = selection,
                                                visibleBlockRegistry = visibleBlockRegistry,
                                                flattenedBlocks = uiState.flattenedBlocks,
                                                reflowBoxOriginInRoot = reflowBoxOriginInRoot,
                                                viewportWidthPx = viewportWidthPx.floatValue,
                                                accentColor = pageColors.accent,
                                                onSelectionUpdated = { newSel ->
                                                    activeReflowSelection = newSel
                                                },
                                                onSelectAllUpdated = { selectAll ->
                                                    activeSelectionSelectAll = selectAll
                                                },
                                                onDragLoupeChanged = { dragging, loupe ->
                                                    isDraggingReflowHandle = dragging
                                                    dragLoupeState = loupe
                                                }
                                            )
                                        }

                                        val activeLoupe = dragLoupeState
                                        if (isDraggingReflowHandle && activeLoupe != null) {
                                            ReflowDragLoupeBubble(
                                                loupe = activeLoupe,
                                                reflowBoxOriginInRoot = reflowBoxOriginInRoot,
                                                viewportWidthPx = viewportWidthPx.floatValue,
                                                surfaceColor = opaqueChromeBg,
                                                accentColor = pageColors.accent,
                                                textColor = pageColors.text,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .zIndex(6f)
                                            )
                                        }

                                        if (selection != null && selection.selectedText.isNotEmpty() && !isDraggingReflowHandle) {
                                            val gapPx = with(density) { 26.dp.toPx() }
                                            val belowGapPx = with(density) { 34.dp.toPx() }
                                            val minTopPx = with(density) { (if (uiState.isChromeVisible) 76.dp else 12.dp).toPx() }
                                            val bottomMarginPx = with(density) { (if (uiState.isChromeVisible) 168.dp else 14.dp).toPx() }
                                            val viewH = viewportHeightPx.floatValue.coerceAtLeast(1f)
                                            val localTop = (selection.selectionBoundsInRoot.top - reflowBoxOriginInRoot.y)
                                                .coerceIn(0f, viewH)
                                            val localBottom = (selection.selectionBoundsInRoot.bottom - reflowBoxOriginInRoot.y)
                                                .coerceIn(localTop, viewH)
                                            val maxBottomY = (viewH - floatingBarHeightPx - bottomMarginPx)
                                                .coerceAtLeast(minTopPx)
                                            val aboveY = localTop - floatingBarHeightPx - gapPx
                                            val anchorY = when {
                                                aboveY >= minTopPx -> aboveY
                                                localBottom + belowGapPx <= maxBottomY -> localBottom + belowGapPx
                                                else -> maxBottomY
                                            }.coerceIn(minTopPx, maxBottomY)
                                            val clearActiveSelection = {
                                                activeReflowSelection = null
                                                activeSelectionSelectAll = null
                                                isDraggingReflowHandle = false
                                                dragLoupeState = null
                                            }
                                            ReflowSelectionFloatingBar(
                                                existingAnnotation = selection.existingAnnotation,
                                                surfaceColor = opaqueChromeBg,
                                                borderColor = opaqueChromeBorder,
                                                contentColor = pageColors.text,
                                                secondaryContentColor = pageColors.secondaryText,
                                                onSelectColor = { color ->
                                                    val existing = selection.existingAnnotation
                                                    if (existing != null) {
                                                        viewModel.updateAnnotationColor(existing, color)
                                                        activeReflowSelection = selection.copy(
                                                            existingAnnotation = existing.copy(color = color)
                                                        )
                                                        Toast.makeText(context, "Highlight updated", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        viewModel.saveMultiBlockHighlight(
                                                            startItem = selection.startBlockItem,
                                                            startCharIndex = selection.startCharIndex,
                                                            endItem = selection.endBlockItem,
                                                            endCharIndex = selection.endCharIndex,
                                                            combinedText = selection.selectedText,
                                                            color = color
                                                        )
                                                        clearActiveSelection()
                                                        Toast.makeText(context, "Highlight saved", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                onCopy = {
                                                    val text = selection.selectedText
                                                    clearActiveSelection()
                                                    if (text.isNotEmpty()) {
                                                        clipboardManager.setText(AnnotatedString(text))
                                                        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                onNote = {
                                                    val existing = selection.existingAnnotation
                                                    val text = selection.selectedText
                                                    val blockItem = selection.startBlockItem
                                                    val explicitPos = if (selection.isMultiBlock) {
                                                        val sp = selection.startBlockItem.block.startOffset + selection.startCharIndex
                                                        val ep = selection.endBlockItem.block.startOffset + selection.endCharIndex
                                                        if (ep > sp) "$sp:$ep" else null
                                                    } else {
                                                        null
                                                    }
                                                    clearActiveSelection()
                                                    if (existing != null) {
                                                        editingExistingAnnotation = existing
                                                    } else if (text.isNotEmpty()) {
                                                        viewModel.onRequestHighlight(
                                                            blockItem,
                                                            initialText = text,
                                                            explicitPosition = explicitPos
                                                        )
                                                    }
                                                },
                                                onDelete = selection.existingAnnotation?.let { existing ->
                                                    {
                                                        viewModel.deleteAnnotation(existing.id)
                                                        clearActiveSelection()
                                                        coroutineScope.launch {
                                                            val res = snackbarHostState.showSnackbar(
                                                                message = "Highlight deleted",
                                                                actionLabel = "Undo",
                                                                duration = SnackbarDuration.Short
                                                            )
                                                            if (res == SnackbarResult.ActionPerformed) {
                                                                viewModel.restoreAnnotation(existing)
                                                            }
                                                        }
                                                    }
                                                },
                                                onTranslate = {
                                                    val text = selection.selectedText
                                                    clearActiveSelection()
                                                    if (text.isNotEmpty()) {
                                                        viewModel.suppressNextLeaveHint()
                                                        ExternalLookupHelper.openTranslator(
                                                            context = context,
                                                            baseUrl = uiState.settings.translatorBaseUrl,
                                                            text = text
                                                        )
                                                    }
                                                },
                                                onDictionary = {
                                                    val text = selection.selectedText
                                                    clearActiveSelection()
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
                                                onSelectAll = {
                                                    activeSelectionSelectAll?.invoke()
                                                },
                                                onAllHighlights = {
                                                    clearActiveSelection()
                                                    isAnnotationsVisible = true
                                                },
                                                onWebSearch = {
                                                    val text = selection.selectedText
                                                    clearActiveSelection()
                                                    if (text.isNotEmpty()) {
                                                        viewModel.suppressNextLeaveHint()
                                                        ExternalLookupHelper.openWebSearch(context, text)
                                                    }
                                                },
                                                onShare = {
                                                    val text = selection.selectedText
                                                    clearActiveSelection()
                                                    if (text.isNotEmpty()) {
                                                        viewModel.suppressNextLeaveHint()
                                                        sharePlainText(context, text)
                                                    }
                                                },
                                                onProcessTextApp = { app ->
                                                    val text = selection.selectedText
                                                    clearActiveSelection()
                                                    if (text.isNotEmpty()) {
                                                        viewModel.suppressNextLeaveHint()
                                                        launchProcessTextAppLocal(context, app, text)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .align(Alignment.TopCenter)
                                                    .offset { IntOffset(0, anchorY.roundToInt()) }
                                                    .padding(horizontal = 12.dp)
                                                    .onSizeChanged { size ->
                                                        if (size.height > 0) {
                                                            floatingBarHeightPx = size.height.toFloat()
                                                        }
                                                    }
                                                    .zIndex(4f)
                                            )
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = !uiState.isChromeVisible &&
                                    bookSettings.progressIndicatorMode != ProgressIndicatorMode.DISABLED,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                ReaderProgressIndicatorBar(
                                    mode = bookSettings.progressIndicatorMode,
                                    currentPage = activeCurrentPage,
                                    totalPages = activeTotalPages,
                                    progressPercent = displayedProgressPercent,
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
                    IconButton(
                        onClick = {
                            viewModel.flushReadingProgress()
                            onBack()
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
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
                    if (!uiState.isLoading) {
                        Text(
                            text = "${displayedProgressPercent}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = pageColors.accent,
                            modifier = Modifier.padding(end = 2.dp)
                        )
                    }
                    if (uiState.settings.multiDocumentMode) {
                        Box(contentAlignment = Alignment.Center) {
                            IconButton(
                                onClick = viewModel::openDocumentSwitcher,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Layers,
                                    contentDescription = if (openDocumentsCount > 1) {
                                        "Open documents switcher ($openDocumentsCount open)"
                                    } else {
                                        "Open documents switcher"
                                    },
                                    tint = pageColors.text
                                )
                            }
                            if (openDocumentsCount > 1) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(pageColors.accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (openDocumentsCount > 9) "9+" else openDocumentsCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (pageColors.accent.luminance() > 0.5f) Color(0xFF111317) else Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            val nextLabel = viewModel.cycleReaderOrientation().label
                            Toast.makeText(context, "Orientation: $nextLabel", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(44.dp)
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
                            modifier = Modifier.size(44.dp)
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
                                    Icon(Icons.Rounded.CollectionsBookmark, null, tint = pageColors.text)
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
                                        modifier = Modifier.size(44.dp)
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
                                        modifier = Modifier.size(44.dp)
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
                } else {
                    activeTotalPages
                }
                val scrubberCurrent = if (useOriginalDocx) {
                    displayedProgressPercent
                } else {
                    activeCurrentPage
                }

                if (scrubberTotal > 1) {
                    var isScrubbing by remember(useOriginalDocx, useOriginalPdfPages, scrubberTotal) {
                        mutableStateOf(false)
                    }
                    var scrubPreviewValue by remember(useOriginalDocx, useOriginalPdfPages, scrubberTotal) {
                        mutableFloatStateOf(scrubberCurrent.toFloat())
                    }
                    val sliderDisplayValue = if (isScrubbing) scrubPreviewValue else scrubberCurrent.toFloat()
                    val displayCurrentLabel = if (useOriginalDocx) {
                        "${sliderDisplayValue.roundToInt().coerceIn(0, 100)}%"
                    } else {
                        "${sliderDisplayValue.roundToInt().coerceIn(0, scrubberTotal - 1) + 1}/$scrubberTotal"
                    }
                    val displayPercentLabel = if (isScrubbing) {
                        if (useOriginalDocx) {
                            "${sliderDisplayValue.roundToInt().coerceIn(0, 100)}%"
                        } else if (isPdf && pdfPageCount > 0 && !useOriginalPdfPages) {
                            val scrubPage = sliderDisplayValue.roundToInt().coerceIn(0, scrubberTotal - 1)
                            val scrubPdfPage = pages.getOrNull(scrubPage)?.blocks
                                ?.firstNotNullOfOrNull { it.block.pdfPageIndex }
                                ?: uiState.currentPdfPageIndex
                            "${ChapterProgressHelper.computePageProgressPercent(scrubPdfPage.coerceIn(0, pdfPageCount - 1), pdfPageCount)}%"
                        } else {
                            "${ChapterProgressHelper.computePageProgressPercent(sliderDisplayValue.roundToInt(), scrubberTotal)}%"
                        }
                    } else {
                        "${displayedProgressPercent}%"
                    }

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
                                text = displayCurrentLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = pageColors.text
                            )
                            Slider(
                                value = sliderDisplayValue,
                                onValueChange = { raw ->
                                    isScrubbing = true
                                    scrubPreviewValue = raw
                                },
                                onValueChangeFinished = {
                                    val committed = scrubPreviewValue
                                    isScrubbing = false
                                    if (useOriginalDocx) {
                                        val fraction = (committed / 100f).coerceIn(0f, 1f)
                                        docxExternalTargetFraction = fraction
                                        viewModel.onDocxProgressFractionChanged(fraction)
                                    } else {
                                        val target = committed.roundToInt().coerceIn(0, scrubberTotal - 1)
                                        if (target != scrubberCurrent) {
                                            if (useOriginalPdfPages) {
                                                pdfExternalTargetPage = target
                                            } else if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                                                val targetBlockId = pages.getOrNull(target)?.blocks?.firstOrNull()?.id ?: 0
                                                val safeBlock = targetBlockId.coerceIn(0, (uiState.flattenedBlocks.size - 1).coerceAtLeast(0))
                                                coroutineScope.launch { verticalListState.scrollToItem(safeBlock) }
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
                                text = displayPercentLabel,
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
                    if (useOriginalDocx) {
                        val doc = uiState.document
                        if (doc != null) {
                            docxExternalTargetFraction = doc.offsetToPercentage(chapter.startOffset).coerceIn(0f, 1f)
                        }
                    } else if (useOriginalPdfPages && pdfPageCount > 0) {
                        pdfExternalTargetPage = viewModel.resolveTargetPdfPage(chapter)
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
                if (useOriginalDocx) {
                    val targetOffset = parseAnnotationOffset(annotation.position)
                    val doc = uiState.document
                    if (targetOffset != null && doc != null) {
                        viewModel.recordJumpFrom(
                            fromPage = uiState.currentPageIndex,
                            toPage = ReaderPaginator.pageIndexForOffset(pages, targetOffset),
                            isOriginalPdf = false
                        )
                        docxExternalTargetFraction = doc.offsetToPercentage(targetOffset).coerceIn(0f, 1f)
                    }
                } else if (useOriginalPdfPages && pdfPageCount > 0) {
                    val explicitPdfPage = annotation.position
                        .takeIf { it.startsWith("pdf_page:") }
                        ?.removePrefix("pdf_page:")
                        ?.toIntOrNull()
                    val scannedBookmarkPage = if (isScannedPdf && annotation.position.startsWith("bookmark:")) {
                        annotation.position.removePrefix("bookmark:").toIntOrNull()
                    } else {
                        null
                    }
                    val targetPdfPage = (explicitPdfPage ?: scannedBookmarkPage)?.coerceIn(0, pdfPageCount - 1)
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
                                            .roundToInt()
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
            onDeleteAnnotation = { annotation ->
                viewModel.deleteAnnotation(annotation.id)
                coroutineScope.launch {
                    val res = snackbarHostState.showSnackbar(
                        message = "Highlight deleted",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.restoreAnnotation(annotation)
                    }
                }
            },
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
                        modifier = Modifier.padding(start = 14.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Return to Page ${returnPage + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = glassColors.primaryAccent,
                            modifier = Modifier
                                .clickable {
                                    val (target, returnOffset, returnIsPdf) = viewModel.consumeJumpReturn()
                                        ?: return@clickable
                                    if (useOriginalDocx) {
                                        val doc = uiState.document
                                        if (doc != null && returnOffset != null) {
                                            docxExternalTargetFraction = doc.offsetToPercentage(returnOffset).coerceIn(0f, 1f)
                                        }
                                    } else if (useOriginalPdfPages) {
                                        val pdfTarget = if (returnIsPdf) {
                                            target.coerceIn(0, (pdfPageCount - 1).coerceAtLeast(0))
                                        } else {
                                            uiState.currentPdfPageIndex.coerceIn(0, (pdfPageCount - 1).coerceAtLeast(0))
                                        }
                                        pdfExternalTargetPage = pdfTarget
                                    } else if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                                        val maxIdx = (uiState.flattenedBlocks.size - 1).coerceAtLeast(0)
                                        val blockTarget = when {
                                            returnIsPdf -> uiState.flattenedBlocks
                                                .indexOfFirst { (it.block.pdfPageIndex ?: -1) >= target }
                                                .takeIf { it >= 0 } ?: 0
                                            returnOffset != null -> uiState.flattenedBlocks
                                                .indexOfLast { it.block.startOffset <= returnOffset }
                                                .takeIf { it >= 0 } ?: target
                                            else -> target
                                        }.coerceIn(0, maxIdx)
                                        coroutineScope.launch { verticalListState.scrollToItem(blockTarget) }
                                    } else {
                                        val pageTarget = when {
                                            returnIsPdf -> {
                                                val blk = uiState.flattenedBlocks.indexOfFirst { (it.block.pdfPageIndex ?: -1) >= target }
                                                if (blk >= 0) ReaderPaginator.pageIndexForBlockIndex(pages, blk) else 0
                                            }
                                            returnOffset != null -> ReaderPaginator.pageIndexForOffset(pages, returnOffset)
                                            else -> target
                                        }.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                                        coroutineScope.launch { pagerState.scrollToPage(pageTarget) }
                                    }
                                }
                                .padding(vertical = 8.dp)
                        )
                        IconButton(
                            onClick = viewModel::dismissJumpReturn,
                            modifier = Modifier.size(44.dp)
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

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (uiState.isChromeVisible) 140.dp else 48.dp, start = 16.dp, end = 16.dp)
                .zIndex(5f)
        )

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
            AboutDocumentDialog(
                book = uiState.book,
                fallbackTitle = uiState.document?.title.orEmpty(),
                chapterCount = uiState.document?.chapters?.size ?: 0,
                currentPage = activeCurrentPage,
                totalPages = activeTotalPages,
                progressPercent = displayedProgressPercent,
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
                isBookmarked = uiState.isBookmarked,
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
                        color = color,
                        isOriginalPdf = useOriginalPdfPages,
                        pdfPageIndex = targetItem.block.pdfPageIndex ?: uiState.currentPdfPageIndex,
                        explicitPosition = uiState.highlightExplicitPosition
                    )
                }
            )
        }

        editingExistingAnnotation?.let { existingAnnotation ->
            HighlightAnnotationDialog(
                blockText = existingAnnotation.highlightedText,
                initialText = existingAnnotation.highlightedText,
                initialNote = existingAnnotation.note.orEmpty(),
                initialColor = existingAnnotation.color,
                isBookmarked = uiState.isBookmarked,
                translatorBaseUrl = uiState.settings.translatorBaseUrl,
                useExternalDictionaryApp = uiState.settings.useExternalDictionaryApp,
                onAddToDictionary = { word -> viewModel.addWord(word) },
                onToggleBookmark = viewModel::toggleBookmark,
                onDismiss = { editingExistingAnnotation = null },
                onSave = { selectedText, note, color ->
                    viewModel.updateAnnotation(
                        annotation = existingAnnotation,
                        highlightedText = selectedText,
                        note = note,
                        color = color
                    )
                    editingExistingAnnotation = null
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
                    .background(pageColors.background)
                    .padding(top = 6.dp, bottom = 8.dp),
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
                    .background(pageColors.background)
                    .padding(top = 6.dp, bottom = 8.dp),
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
    flattenedBlocks: List<ReaderBlockItem>,
    visibleBlockRegistry: Map<Int, BlockLayoutEntry>,
    onBlockLayoutUpdated: (Int, BlockLayoutEntry) -> Unit,
    onBlockDisposed: (Int) -> Unit,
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

    val isInActiveSelectionRange = activeSelection != null &&
        blockIndex in activeSelection.startBlockIndex..activeSelection.endBlockIndex
    val activeLocalRange: Pair<Int, Int>? = if (isInActiveSelectionRange && activeSelection != null && block.text.isNotEmpty()) {
        val s = when {
            activeSelection.startBlockIndex == activeSelection.endBlockIndex ->
                activeSelection.startCharIndex.coerceIn(0, block.text.length)
            blockIndex == activeSelection.startBlockIndex ->
                activeSelection.startCharIndex.coerceIn(0, block.text.length)
            else -> 0
        }
        val e = when {
            activeSelection.startBlockIndex == activeSelection.endBlockIndex ->
                activeSelection.endCharIndex.coerceIn(s, block.text.length)
            blockIndex == activeSelection.endBlockIndex ->
                activeSelection.endCharIndex.coerceIn(0, block.text.length)
            else -> block.text.length
        }
        if (s < e) s to e else null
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
        activeSelection?.existingAnnotation?.id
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
        }
    }

    var textLayoutResult by remember(item.id) { mutableStateOf<TextLayoutResult?>(null) }
    var textCoordinates by remember(item.id) { mutableStateOf<LayoutCoordinates?>(null) }
    val latestActiveSelection by rememberUpdatedState(activeSelection)
    val latestHighlightRanges by rememberUpdatedState(blockHighlightRanges)
    val latestFlattenedBlocks by rememberUpdatedState(flattenedBlocks)
    val latestRegistry by rememberUpdatedState(visibleBlockRegistry)
    val latestBlockIndex by rememberUpdatedState(blockIndex)
    val latestOnSelectionStateChanged by rememberUpdatedState(onSelectionStateChanged)
    val latestOnDragLoupeChanged by rememberUpdatedState(onDragLoupeChanged)
    val latestOnClearSelection by rememberUpdatedState(onClearSelection)
    val latestOnBlockLayoutUpdated by rememberUpdatedState(onBlockLayoutUpdated)
    val latestOnBlockDisposed by rememberUpdatedState(onBlockDisposed)

    DisposableEffect(item.id) {
        onDispose {
            latestOnBlockDisposed(item.id)
        }
    }

    LaunchedEffect(item.id, blockIndex, textLayoutResult, textCoordinates) {
        val layout = textLayoutResult
        val coords = textCoordinates
        if (layout != null && coords != null && coords.isAttached) {
            latestOnBlockLayoutUpdated(item.id, BlockLayoutEntry(item, blockIndex, layout, coords))
        }
    }

    val selectableTextModifier = Modifier
        .onGloballyPositioned { coords ->
            textCoordinates = coords
            val layout = textLayoutResult
            if (layout != null && coords.isAttached) {
                latestOnBlockLayoutUpdated(item.id, BlockLayoutEntry(item, latestBlockIndex, layout, coords))
            }
        }
        .pointerInput(item.id, block.text) {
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
                        val tappedInsideActive = bIdx in currentSel.startBlockIndex..currentSel.endBlockIndex &&
                            tappedChar >= 0 &&
                            when {
                                currentSel.startBlockIndex == currentSel.endBlockIndex ->
                                    tappedChar in currentSel.startCharIndex until currentSel.endCharIndex
                                bIdx == currentSel.startBlockIndex ->
                                    tappedChar >= currentSel.startCharIndex
                                bIdx == currentSel.endBlockIndex ->
                                    tappedChar < currentSel.endCharIndex
                                else -> true
                            }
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
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            change.consume()
                            if (!change.pressed) break
                            val rootPos = if (coords.isAttached) coords.localToRoot(change.position) else change.position
                            val hit = hitTestBlockAtRoot(rootPos, latestRegistry)
                            if (hit != null) {
                                val (targetEntry, dragChar) = hit
                                val (dragStart, dragEnd) = findWordBounds(targetEntry.item.block.text, dragChar)
                                val movingForward = targetEntry.blockIndex > bIdx ||
                                    (targetEntry.blockIndex == bIdx && dragEnd >= anchorEnd)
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
            wrapWithSelectionHandles(Modifier.padding(start = 14.dp)) {
                Text(
                    text = styledText,
                    fontSize = baseFontSizeSp.sp,
                    lineHeight = (baseFontSizeSp * 1.55f).sp,
                    fontStyle = FontStyle.Italic,
                    fontFamily = fontFamily,
                    color = secondaryColor,
                    onTextLayout = { textLayoutResult = it },
                    modifier = selectableTextModifier
                )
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
private fun ReaderTableBlockView(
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HighlightAnnotationDialog(
    blockText: String,
    initialText: String? = null,
    initialNote: String = "",
    initialColor: AnnotationColor = AnnotationColor.YELLOW,
    isBookmarked: Boolean = false,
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
        mutableStateOf((initialText?.takeIf { it.isNotBlank() } ?: blockText).take(2000))
    }
    var noteText by remember(blockText, initialNote) { mutableStateOf(initialNote) }
    var selectedColor by remember(blockText, initialColor) { mutableStateOf(initialColor) }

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
                    color = glassColors.textPrimary,
                    modifier = Modifier.semantics { heading() }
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
                            val wasBookmarked = isBookmarked
                            onToggleBookmark()
                            Toast.makeText(
                                context,
                                if (wasBookmarked) "Bookmark removed" else "Bookmark added",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        label = { Text(if (isBookmarked) "Bookmarked" else "Bookmark") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = null,
                                tint = if (isBookmarked) glassColors.primaryAccent else glassColors.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    AssistChip(
                        onClick = {
                            val trimmed = selectedText.trim()
                            if (trimmed.isNotEmpty()) {
                                onAddToDictionary(trimmed)
                                if (useExternalDictionaryApp) {
                                    OpenDocumentsManager.suppressNextLeaveHintGlobal()
                                    ExternalLookupHelper.lookupInExternalDictionary(context, trimmed)
                                } else {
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
                                imageVector = Icons.Rounded.MenuBook,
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
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnnotationColor.entries.forEach { color ->
                        val isSelected = color == selectedColor
                        val colorLabel = "${color.name.lowercase().replaceFirstChar { it.uppercase() }} highlight"
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .semantics {
                                    contentDescription = colorLabel
                                    role = Role.RadioButton
                                    selected = isSelected
                                }
                                .clickable { selectedColor = color },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(color.argbHex))
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(2.5.dp, glassColors.textPrimary, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                            )
                        }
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
    onDeleteAnnotation: (Annotation) -> Unit,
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
                var sheetDragY by remember(visible) { mutableFloatStateOf(0f) }
                LiquidGlassPanel(
                    modifier = Modifier
                        .offset { IntOffset(0, sheetDragY.roundToInt().coerceAtLeast(0)) }
                        .widthIn(max = 580.dp)
                        .fillMaxWidth()
                        .fillMaxHeight(0.70f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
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
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    state = rememberDraggableState { delta ->
                                        sheetDragY = (sheetDragY + delta).coerceAtLeast(0f)
                                    },
                                    onDragStopped = {
                                        if (sheetDragY > 140f) {
                                            onDismiss()
                                        }
                                        sheetDragY = 0f
                                    }
                                )
                                .padding(top = 12.dp, bottom = 4.dp),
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
                                        color = if (glassColors.isDark) {
                                            Color.White.copy(alpha = 0.35f)
                                        } else {
                                            Color.Black.copy(alpha = 0.14f)
                                        },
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
                                color = glassColors.textPrimary,
                                modifier = Modifier.semantics { heading() }
                            )
                            LiquidGlassCircleButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Close Notes & Highlights",
                                onClick = onDismiss,
                                size = 44.dp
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
                                                    modifier = Modifier.padding(top = 2.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    AnnotationColor.entries.forEach { colorOption ->
                                                        val isCurrent = annotation.color == colorOption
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
                                                                .clickable {
                                                                    onUpdateAnnotationColor(annotation, colorOption)
                                                                },
                                                            contentAlignment = Alignment.Center
                                                        ) {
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
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        IconButton(
                                            onClick = { onDeleteAnnotation(annotation) },
                                            modifier = Modifier.size(44.dp)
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

private data class BlockLayoutEntry(
    val item: ReaderBlockItem,
    val blockIndex: Int,
    val layout: TextLayoutResult,
    val coords: LayoutCoordinates
)

private data class ReflowDragLoupeState(
    val snippet: String,
    val highlightStart: Int,
    val highlightEnd: Int,
    val anchorInRoot: Offset
)

private data class ActiveReflowSelection(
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

private fun buildReflowSelection(
    flattenedBlocks: List<ReaderBlockItem>,
    aItem: ReaderBlockItem,
    aBlockIndex: Int,
    aChar: Int,
    bItem: ReaderBlockItem,
    bBlockIndex: Int,
    bChar: Int,
    registry: Map<Int, BlockLayoutEntry>,
    existingAnnotation: Annotation? = null
): ActiveReflowSelection {
    val swap = aBlockIndex > bBlockIndex || (aBlockIndex == bBlockIndex && aChar > bChar)
    val sItem = if (swap) bItem else aItem
    val sIdx = if (swap) bBlockIndex else aBlockIndex
    val sCharRaw = if (swap) bChar else aChar
    val eItem = if (swap) aItem else bItem
    val eIdx = if (swap) aBlockIndex else bBlockIndex
    val eCharRaw = if (swap) aChar else bChar

    val sChar = sCharRaw.coerceIn(0, sItem.block.text.length)
    val eChar = if (sIdx == eIdx) {
        eCharRaw.coerceIn(sChar, eItem.block.text.length)
    } else {
        eCharRaw.coerceIn(0, eItem.block.text.length)
    }

    val textParts = mutableListOf<String>()
    for (idx in sIdx..eIdx) {
        val blkText = flattenedBlocks.getOrNull(idx)?.block?.text ?: continue
        val part = when {
            sIdx == eIdx -> blkText.substring(sChar, eChar)
            idx == sIdx -> blkText.substring(sChar)
            idx == eIdx -> blkText.substring(0, eChar)
            else -> blkText
        }
        val trimmed = part.trim()
        if (trimmed.isNotEmpty()) textParts.add(trimmed)
    }
    val combinedText = textParts.joinToString("\n\n")

    val startEntry = registry[sItem.id]?.takeIf { it.coords.isAttached }
    val endEntry = registry[eItem.id]?.takeIf { it.coords.isAttached }
    val bounds = when {
        startEntry != null && endEntry != null && sIdx == eIdx ->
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

private fun hitTestBlockAtRoot(
    rootPos: Offset,
    registry: Map<Int, BlockLayoutEntry>
): Pair<BlockLayoutEntry, Int>? {
    val attached = registry.values
        .filter { it.coords.isAttached && it.item.block.text.isNotEmpty() }
    if (attached.isEmpty()) return null

    val exactMatch = attached.firstOrNull { entry ->
        val top = entry.coords.positionInRoot().y
        val bottom = top + entry.coords.size.height
        rootPos.y in top..bottom
    }

    val chosen = exactMatch ?: attached.minByOrNull { entry ->
        val top = entry.coords.positionInRoot().y
        val bottom = top + entry.coords.size.height
        when {
            rootPos.y < top -> top - rootPos.y
            rootPos.y > bottom -> rootPos.y - bottom
            else -> 0f
        }
    } ?: return null

    val origin = chosen.coords.positionInRoot()
    val localX = (rootPos.x - origin.x).coerceIn(0f, chosen.layout.size.width.toFloat())
    val localY = (rootPos.y - origin.y).coerceIn(0f, chosen.layout.size.height.toFloat())
    val maxIdx = (chosen.item.block.text.length - 1).coerceAtLeast(0)
    val charIdx = chosen.layout.getOffsetForPosition(Offset(localX, localY)).coerceIn(0, maxIdx)
    return chosen to charIdx
}

private fun buildLoupeState(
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
private fun ReflowDragLoupeBubble(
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
private fun ReflowTeardropHandleOverlay(
    selection: ActiveReflowSelection,
    visibleBlockRegistry: Map<Int, BlockLayoutEntry>,
    flattenedBlocks: List<ReaderBlockItem>,
    reflowBoxOriginInRoot: Offset,
    viewportWidthPx: Float,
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
    val latestOnSelectionUpdated by rememberUpdatedState(onSelectionUpdated)
    val latestOnSelectAllUpdated by rememberUpdatedState(onSelectAllUpdated)
    val latestOnDragLoupeChanged by rememberUpdatedState(onDragLoupeChanged)

    val startEntry = visibleBlockRegistry[selection.startBlockItem.id]?.takeIf { it.coords.isAttached }
    val endEntry = visibleBlockRegistry[selection.endBlockItem.id]?.takeIf { it.coords.isAttached }

    if (startEntry != null && startEntry.item.block.text.isNotEmpty()) {
        val sText = startEntry.item.block.text
        val safeStart = selection.startCharIndex.coerceIn(0, (sText.length - 1).coerceAtLeast(0))
        val startBox = startEntry.layout.getBoundingBox(safeStart)
        val startOrigin = startEntry.coords.positionInRoot()
        val handleX = (startOrigin.x - reflowBoxOriginInRoot.x + startBox.left - handleTouchPx + handleVisualOffsetPx)
            .coerceAtLeast(minStartHandleBoxX)
        val handleY = startOrigin.y - reflowBoxOriginInRoot.y + startBox.bottom - handleVisualOffsetPx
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
                        val anchorEntry = latestRegistry[initialSel.startBlockItem.id]?.takeIf { it.coords.isAttached }
                        val anchorStartBox = anchorEntry?.let {
                            val idx = initialSel.startCharIndex.coerceIn(0, (it.item.block.text.length - 1).coerceAtLeast(0))
                            it.layout.getBoundingBox(idx)
                        }
                        val anchorOrigin = anchorEntry?.coords?.positionInRoot() ?: Offset.Zero
                        val anchorRootX = if (anchorEntry != null && anchorStartBox != null) {
                            anchorOrigin.x + anchorStartBox.left
                        } else {
                            downRoot.x
                        }
                        val anchorRootY = if (anchorEntry != null && anchorStartBox != null) {
                            anchorOrigin.y + anchorStartBox.top + anchorStartBox.height * 0.5f
                        } else {
                            downRoot.y
                        }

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
                                val hit = hitTestBlockAtRoot(targetRoot, latestRegistry) ?: continue
                                val (entry, rawIdx) = hit
                                val (wordStart, wordEnd) = findWordBounds(entry.item.block.text, rawIdx)
                                val movingAfterFixed = entry.blockIndex > fixedBlockIndex ||
                                    (entry.blockIndex == fixedBlockIndex && wordStart >= fixedChar)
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
        val endOrigin = endEntry.coords.positionInRoot()
        val handleX = (endOrigin.x - reflowBoxOriginInRoot.x + endBox.right - handleVisualOffsetPx)
            .coerceIn(0f, maxEndHandleBoxX)
        val handleY = endOrigin.y - reflowBoxOriginInRoot.y + endBox.bottom - handleVisualOffsetPx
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
                        val anchorEntry = latestRegistry[initialSel.endBlockItem.id]?.takeIf { it.coords.isAttached }
                        val anchorEndBox = anchorEntry?.let {
                            val idx = (initialSel.endCharIndex - 1).coerceIn(0, (it.item.block.text.length - 1).coerceAtLeast(0))
                            it.layout.getBoundingBox(idx)
                        }
                        val anchorOrigin = anchorEntry?.coords?.positionInRoot() ?: Offset.Zero
                        val anchorRootX = if (anchorEntry != null && anchorEndBox != null) {
                            anchorOrigin.x + anchorEndBox.right
                        } else {
                            downRoot.x
                        }
                        val anchorRootY = if (anchorEntry != null && anchorEndBox != null) {
                            anchorOrigin.y + anchorEndBox.top + anchorEndBox.height * 0.5f
                        } else {
                            downRoot.y
                        }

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
                                val hit = hitTestBlockAtRoot(targetRoot, latestRegistry) ?: continue
                                val (entry, rawIdx) = hit
                                val (wordStart, wordEnd) = findWordBounds(entry.item.block.text, rawIdx)
                                val movingBeforeFixed = entry.blockIndex < fixedBlockIndex ||
                                    (entry.blockIndex == fixedBlockIndex && wordEnd <= fixedChar)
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

private data class ProcessTextAppEntry(
    val label: String,
    val packageName: String,
    val activityName: String
)

private fun queryProcessTextAppsLocal(context: Context): List<ProcessTextAppEntry> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_PROCESS_TEXT).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
    }
    val resolveInfos = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
    }.getOrDefault(emptyList())

    val selfPackage = context.packageName
    return resolveInfos
        .filter { it.activityInfo != null && it.activityInfo.packageName != selfPackage }
        .map { info ->
            val label = runCatching { info.loadLabel(pm).toString() }
                .getOrDefault(info.activityInfo.packageName)
            ProcessTextAppEntry(
                label = label,
                packageName = info.activityInfo.packageName,
                activityName = info.activityInfo.name
            )
        }
        .distinctBy { "${it.packageName}/${it.activityName}" }
        .sortedBy { it.label.lowercase() }
}

private fun launchProcessTextAppLocal(
    context: Context,
    app: ProcessTextAppEntry,
    text: String
) {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return
    val intent = Intent(Intent.ACTION_PROCESS_TEXT).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_PROCESS_TEXT, trimmed)
        putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
        setClassName(app.packageName, app.activityName)
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "Unable to open ${app.label}", Toast.LENGTH_SHORT).show()
    }
}

private data class BlockHighlightRange(
    val annotation: Annotation,
    val localStart: Int,
    val localEnd: Int
)

private fun sharePlainText(context: Context, text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(sendIntent, "Share text")
    if (context !is Activity) {
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
}

private fun isRealChapterOpeningParagraph(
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

private fun findWordBounds(text: String, charIndex: Int): Pair<Int, Int> {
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

private fun computeSelectionBoundsInRoot(
    layout: TextLayoutResult,
    coords: LayoutCoordinates,
    startIndex: Int,
    endIndex: Int
): Rect {
    val rootOrigin = coords.positionInRoot()
    val textLen = layout.layoutInput.text.length
    if (textLen == 0) {
        return Rect(
            left = rootOrigin.x,
            top = rootOrigin.y,
            right = rootOrigin.x + coords.size.width,
            bottom = rootOrigin.y + coords.size.height
        )
    }
    val safeStart = startIndex.coerceIn(0, textLen - 1)
    val safeEnd = (endIndex - 1).coerceIn(safeStart, textLen - 1)
    val startBox = layout.getBoundingBox(safeStart)
    val endBox = layout.getBoundingBox(safeEnd)
    val top = minOf(startBox.top, endBox.top)
    val bottom = maxOf(startBox.bottom, endBox.bottom)
    val left = minOf(startBox.left, endBox.left)
    val right = maxOf(startBox.right, endBox.right)
    return Rect(
        left = rootOrigin.x + left,
        top = rootOrigin.y + top,
        right = rootOrigin.x + right,
        bottom = rootOrigin.y + bottom
    )
}

@Composable
private fun ReflowSelectionFloatingBar(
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
    onAllHighlights: () -> Unit,
    onWebSearch: () -> Unit,
    onShare: () -> Unit,
    onProcessTextApp: ((ProcessTextAppEntry) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var moreExpanded by remember { mutableStateOf(false) }
    val processTextApps = remember(moreExpanded) {
        if (moreExpanded && onProcessTextApp != null) queryProcessTextAppsLocal(context) else emptyList()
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
private fun ReflowBarActionItem(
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
