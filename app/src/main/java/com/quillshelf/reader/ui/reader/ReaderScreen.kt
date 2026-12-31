package com.quillshelf.reader.ui.reader

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.quillshelf.reader.data.tts.TtsModelDownloadState
import com.quillshelf.reader.data.tts.TtsVoiceCatalog
import com.quillshelf.reader.domain.model.Annotation
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.PageFlipStyle
import com.quillshelf.reader.domain.model.ProgressIndicatorMode
import com.quillshelf.reader.domain.model.ReaderColorMode
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.ReaderOrientation
import com.quillshelf.reader.domain.model.ReaderTextDirection
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.ui.components.BookActionsOverlays
import com.quillshelf.reader.ui.components.BookActionsViewModel
import com.quillshelf.reader.ui.components.BookFileSharer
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
    onTtsListenClick: (() -> Unit)? = null,
    onOpenTtsVoices: () -> Unit = {},
    viewModel: ReaderViewModel = hiltViewModel(),
    actionsViewModel: BookActionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val openDocumentsCount by viewModel.openDocumentsCount.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val ttsCurrentSentence by viewModel.ttsCurrentSentence.collectAsStateWithLifecycle()
    val ttsDownloads by viewModel.ttsDownloads.collectAsStateWithLifecycle()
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
    val composeFontFamily = when (bookSettings.fontFamily) {
        ReaderFontFamily.SERIF -> FontFamily.Serif
        ReaderFontFamily.SANS_SERIF -> FontFamily.SansSerif
        ReaderFontFamily.MONOSPACE -> FontFamily.Monospace
    }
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
    var showVoiceDownloadPrompt by remember { mutableStateOf(false) }
    var pendingTtsStart by remember { mutableStateOf<(() -> Unit)?>(null) }
    var isTtsPlayerCollapsed by remember { mutableStateOf(false) }
    var isQuickControlsVisible by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isChromeVisible) {
        if (!uiState.isChromeVisible) {
            isQuickControlsVisible = false
        }
    }

    val activeBookIdStr = uiState.book?.id?.toString()
    val isTtsActiveForThisBook = activeBookIdStr != null &&
        ttsState.isVisible &&
        ttsState.bookId == activeBookIdStr
    val ttsBottomClearanceDp = when {
        isTtsActiveForThisBook && !isTtsPlayerCollapsed -> 74.dp
        isTtsActiveForThisBook -> 64.dp
        else -> 0.dp
    }
    val defaultVoiceDownloadState = ttsDownloads[TtsVoiceCatalog.DEFAULT_PACK_ID]

    LaunchedEffect(defaultVoiceDownloadState, showVoiceDownloadPrompt) {
        if (showVoiceDownloadPrompt && defaultVoiceDownloadState is TtsModelDownloadState.Downloaded) {
            showVoiceDownloadPrompt = false
            val action = pendingTtsStart
            pendingTtsStart = null
            action?.invoke()
        }
    }

    LaunchedEffect(ttsState.errorMessage) {
        val err = ttsState.errorMessage ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = err,
            actionLabel = "Voices",
            duration = SnackbarDuration.Long
        )
        viewModel.clearTtsError()
        if (result == SnackbarResult.ActionPerformed) {
            onOpenTtsVoices()
        }
    }

    var hasPromptedNotificationPermission by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* playback proceeds regardless of grant */ }

    val triggerTtsStart: (() -> Unit) -> Unit = { startAction ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasPromptedNotificationPermission &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            hasPromptedNotificationPermission = true
            runCatching {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (viewModel.isSelectedVoiceReady()) {
            startAction()
        } else {
            pendingTtsStart = startAction
            showVoiceDownloadPrompt = true
        }
    }

    LaunchedEffect(
        ttsCurrentSentence,
        ttsState.isPlaying,
        isTtsActiveForThisBook,
        uiState.settings.ttsAutoTurnPages,
        useOriginalPdfPages,
        useOriginalDocx,
        bookSettings.pageFlipStyle,
        pages
    ) {
        val sentence = ttsCurrentSentence ?: return@LaunchedEffect
        if (!isTtsActiveForThisBook || !ttsState.isPlaying || !uiState.settings.ttsAutoTurnPages) {
            return@LaunchedEffect
        }
        if (useOriginalPdfPages) {
            val targetPdfPage = sentence.pdfPageIndex ?: return@LaunchedEffect
            if (targetPdfPage in 0 until pdfPageCount && targetPdfPage != uiState.currentPdfPageIndex) {
                pdfExternalTargetPage = targetPdfPage
            }
        } else if (useOriginalDocx) {
            val blocks = uiState.flattenedBlocks
            if (blocks.isNotEmpty()) {
                val safeBlockIdx = sentence.blockIndex.coerceIn(0, blocks.lastIndex)
                val totalChars = uiState.document?.totalCharacterCount ?: 0L
                val fraction = if (totalChars > 0L) {
                    (blocks[safeBlockIdx].block.startOffset.toFloat() / totalChars.toFloat()).coerceIn(0f, 1f)
                } else {
                    (safeBlockIdx.toFloat() / (blocks.size - 1).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                }
                if (kotlin.math.abs(fraction - uiState.progressFraction) > 0.02f) {
                    docxExternalTargetFraction = fraction
                }
            }
        } else {
            val targetBlock = sentence.blockIndex.coerceIn(0, (uiState.flattenedBlocks.size - 1).coerceAtLeast(0))
            if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                val itemInfo = verticalListState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetBlock }
                if (itemInfo == null && uiState.flattenedBlocks.isNotEmpty()) {
                    verticalListState.animateScrollToItem(targetBlock)
                } else if (itemInfo != null) {
                    val vpStart = verticalListState.layoutInfo.viewportStartOffset
                    val vpEnd = verticalListState.layoutInfo.viewportEndOffset
                    val viewportHeight = (vpEnd - vpStart).coerceAtLeast(1)
                    val safeTop = vpStart + (viewportHeight * 0.18f).toInt()
                    val safeBottom = vpEnd - (viewportHeight * 0.22f).toInt()
                    val targetCenterY = vpStart + (viewportHeight * 0.40f).toInt()
                    val blockText = uiState.flattenedBlocks.getOrNull(targetBlock)?.block?.text.orEmpty()
                    val approxSentenceOffset = if (blockText.isNotEmpty() && itemInfo.size > 0) {
                        val ratio = (sentence.startCharInBlock.toFloat() / blockText.length.toFloat()).coerceIn(0f, 1f)
                        (ratio * itemInfo.size).toInt()
                    } else {
                        0
                    }
                    val sentenceY = itemInfo.offset + approxSentenceOffset
                    if (itemInfo.size > viewportHeight * 0.75f || sentenceY < safeTop || sentenceY > safeBottom) {
                        val delta = (sentenceY - targetCenterY).toFloat()
                        if (kotlin.math.abs(delta) > viewportHeight * 0.08f) {
                            verticalListState.animateScrollBy(delta)
                        }
                    }
                }
            } else if (pages.isNotEmpty()) {
                val parentBlock = uiState.flattenedBlocks.getOrNull(targetBlock)?.block
                val targetPage = if (parentBlock != null) {
                    val sentenceOffset = parentBlock.startOffset + sentence.startCharInBlock.coerceAtLeast(0)
                    ReaderPaginator.pageIndexForOffset(pages, sentenceOffset)
                } else {
                    ReaderPaginator.pageIndexForBlockIndex(pages, targetBlock)
                }.coerceIn(0, pages.lastIndex)
                if (targetPage != pagerState.currentPage && !pagerState.isScrollInProgress) {
                    pagerState.animateScrollToPage(targetPage)
                }
            }
        }
    }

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
    val opaqueChromeBg = remember(bookSettings.colorMode, pageColors.background, isDarkPage) {
        if (isDarkPage) {
            lerp(pageColors.background, Color(0xFF2E2A25), 0.72f)
        } else {
            lerp(pageColors.background, Color(0xFFEBE2D3), 0.42f)
        }
    }
    val opaqueChromeBorder = pageColors.secondaryText.copy(alpha = if (isDarkPage) 0.28f else 0.20f)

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
                            mutableMapOf<Long, BlockLayoutEntry>()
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
                                        val blockTtsRange = if (
                                            isTtsActiveForThisBook &&
                                            uiState.settings.ttsHighlightSentence &&
                                            ttsCurrentSentence?.blockIndex == bIdx
                                        ) {
                                            val parentStart = uiState.flattenedBlocks.getOrNull(bIdx)?.block?.startOffset
                                                ?: item.block.startOffset
                                            val chunkOffset = (item.block.startOffset - parentStart).coerceAtLeast(0L).toInt()
                                            val s = (ttsCurrentSentence!!.startCharInBlock - chunkOffset).coerceIn(0, item.block.text.length)
                                            val e = (ttsCurrentSentence!!.endCharInBlock - chunkOffset).coerceIn(0, item.block.text.length)
                                            if (e > s) s until e else null
                                        } else {
                                            null
                                        }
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
                                            activeTtsSentenceRange = blockTtsRange,
                                            zoomScale = reflowZoomScale,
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
                                            val bottomMarginPx = with(density) { ((if (uiState.isChromeVisible) 64.dp else 14.dp) + ttsBottomClearanceDp).toPx() }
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
                                                    val targetOffset = uiState.currentOffset
                                                    val matchedBlock = uiState.flattenedBlocks
                                                        .filter { it.block.text.contains(text) }
                                                        .minByOrNull { block ->
                                                            val bStart = block.block.startOffset
                                                            val bEnd = bStart + block.block.text.length
                                                            when {
                                                                targetOffset in bStart..bEnd -> 0L
                                                                targetOffset < bStart -> bStart - targetOffset
                                                                else -> targetOffset - bEnd
                                                            }
                                                        } ?: uiState.flattenedBlocks.firstOrNull {
                                                            it.block.startOffset >= targetOffset
                                                        } ?: ReaderBlockItem(
                                                            id = -1,
                                                            chapterIndex = uiState.document?.chapterAtOffset(targetOffset)?.orderIndex ?: 0,
                                                            block = DocumentBlock(
                                                                type = BlockType.PARAGRAPH,
                                                                text = text,
                                                                startOffset = targetOffset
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
                                                onReadFromHere = {
                                                    val text = selectedDocx
                                                    val anchorBlockIdx = uiState.flattenedBlocks
                                                        .indexOfLast { it.block.startOffset <= uiState.currentOffset }
                                                        .takeIf { it >= 0 }
                                                        ?: 0
                                                    clearDocxSelection()
                                                    triggerTtsStart {
                                                        viewModel.startTtsFromText(
                                                            text = text,
                                                            blockIndex = anchorBlockIdx
                                                        )
                                                    }
                                                },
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
                                                    ExternalLookupHelper.launchProcessTextApp(context, app, text)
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
                                        activeTtsSpokenText = if (
                                            isTtsActiveForThisBook &&
                                            uiState.settings.ttsHighlightSentence
                                        ) {
                                            ttsCurrentSentence?.text
                                        } else {
                                            null
                                        },
                                        activeTtsPageIndex = if (
                                            isTtsActiveForThisBook &&
                                            uiState.settings.ttsHighlightSentence
                                        ) {
                                            ttsCurrentSentence?.pdfPageIndex
                                        } else {
                                            null
                                        },
                                        onReadFromHere = { selected, pageIdx ->
                                            triggerTtsStart {
                                                viewModel.startTtsFromText(
                                                    text = selected,
                                                    pdfPageIndex = pageIdx
                                                )
                                            }
                                        },
                                        bottomClearanceDp = (if (uiState.isChromeVisible) 64.dp else 24.dp) + ttsBottomClearanceDp,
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
                                                    val baseVerticalPadDp = if (isLandscape) 44.dp else 56.dp
                                                    val zoomExtraVerticalPadDp = if (reflowZoomScale > 1.02f && viewportHeightPx.floatValue > 0f) {
                                                        with(density) {
                                                            ((viewportHeightPx.floatValue * (reflowZoomScale - 1f)) / (2f * reflowZoomScale)).toDp()
                                                        }
                                                    } else {
                                                        0.dp
                                                    }
                                                    LazyColumn(
                                                        state = verticalListState,
                                                        userScrollEnabled = !isDraggingReflowHandle,
                                                        contentPadding = PaddingValues(
                                                            horizontal = bookSettings.pageMarginDp.dp,
                                                            vertical = baseVerticalPadDp + zoomExtraVerticalPadDp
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
                                                            val vertTtsRange = if (
                                                                isTtsActiveForThisBook &&
                                                                uiState.settings.ttsHighlightSentence &&
                                                                ttsCurrentSentence?.blockIndex == idx
                                                            ) {
                                                                val s = ttsCurrentSentence!!.startCharInBlock
                                                                val e = ttsCurrentSentence!!.endCharInBlock
                                                                if (e > s) s until e else null
                                                            } else {
                                                                null
                                                            }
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
                                                                activeTtsSentenceRange = vertTtsRange,
                                                                zoomScale = reflowZoomScale,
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
                                                zoomScale = reflowZoomScale,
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
                                            val bottomMarginPx = with(density) { ((if (uiState.isChromeVisible) 64.dp else 14.dp) + ttsBottomClearanceDp).toPx() }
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
                                                onReadFromHere = {
                                                    val text = selection.selectedText
                                                    val bIdx = selection.startBlockIndex
                                                    val pdfIdx = selection.startBlockItem.block.pdfPageIndex
                                                    clearActiveSelection()
                                                    triggerTtsStart {
                                                        viewModel.startTtsFromText(
                                                            text = text,
                                                            blockIndex = bIdx,
                                                            pdfPageIndex = pdfIdx
                                                        )
                                                    }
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
                                                        ExternalLookupHelper.launchProcessTextApp(context, app, text)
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

        // Warm Bronze & Honey soft floating top controls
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
            Row(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = opaqueChromeBg.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, opaqueChromeBorder),
                    shadowElevation = 2.dp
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
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = uiState.currentChapterTitle.ifBlank {
                            uiState.book?.displayTitle ?: uiState.document?.title.orEmpty()
                        },
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = composeFontFamily,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.2.sp
                        ),
                        color = pageColors.text.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!uiState.isLoading) {
                        Text(
                            text = "${displayedProgressPercent}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = pageColors.accent
                        )
                    }
                }

                val effectiveOnTtsListenClick = onTtsListenClick ?: {
                    triggerTtsStart {
                        val startBlock = when {
                            useOriginalPdfPages -> uiState.flattenedBlocks
                                .indexOfFirst { (it.block.pdfPageIndex ?: -1) >= uiState.currentPdfPageIndex }
                                .coerceAtLeast(0)
                            bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL ->
                                verticalListState.firstVisibleItemIndex.coerceAtLeast(0)
                            else -> {
                                val firstBlockId = pages.getOrNull(pagerState.currentPage)?.blocks?.firstOrNull()?.id
                                if (firstBlockId != null) {
                                    uiState.flattenedBlocks.indexOfFirst { it.id == firstBlockId }.coerceAtLeast(0)
                                } else {
                                    0
                                }
                            }
                        }
                        viewModel.startTtsFromCurrentPosition(
                            startBlockIndex = startBlock,
                            startCharOffset = 0,
                            pdfPageIndex = if (useOriginalPdfPages) uiState.currentPdfPageIndex else null
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = opaqueChromeBg.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, opaqueChromeBorder),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { isQuickControlsVisible = !isQuickControlsVisible },
                            modifier = Modifier.size(42.dp)
                        ) {
                            Text(
                                text = "Aa",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                ),
                                color = if (isQuickControlsVisible) pageColors.accent else pageColors.text
                            )
                        }
                        IconButton(
                            onClick = effectiveOnTtsListenClick,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = "Listen aloud",
                                tint = if (isTtsActiveForThisBook) pageColors.accent else pageColors.text,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (uiState.settings.multiDocumentMode) {
                            Box(contentAlignment = Alignment.Center) {
                                IconButton(
                                    onClick = viewModel::openDocumentSwitcher,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Layers,
                                        contentDescription = if (openDocumentsCount > 1) {
                                            "Open documents switcher ($openDocumentsCount open)"
                                        } else {
                                            "Open documents switcher"
                                        },
                                        tint = pageColors.text,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                if (openDocumentsCount > 1) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 5.dp, end = 5.dp)
                                            .size(15.dp)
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
                        Box {
                            IconButton(
                                onClick = { moreMenuExpanded = true },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More reader options",
                                    tint = pageColors.text,
                                    modifier = Modifier.size(19.dp)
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
        }

        // Unified Quick Controls Panel anchored below the top bar
        AnimatedVisibility(
            visible = uiState.isChromeVisible && isQuickControlsVisible && !isOverlayOpen,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(top = 68.dp, start = if (isTablet) 32.dp else 16.dp, end = if (isTablet) 32.dp else 16.dp)
                .zIndex(4f)
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = if (isTablet) 460.dp else 380.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = opaqueChromeBg,
                border = BorderStroke(1.dp, opaqueChromeBorder),
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = {
                                isQuickControlsVisible = false
                                viewModel.openToc()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = pageColors.secondaryText.copy(alpha = 0.12f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.List,
                                    contentDescription = "Table of Contents",
                                    tint = pageColors.text,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Contents",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = pageColors.text,
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            onClick = viewModel::toggleBookmark,
                            shape = RoundedCornerShape(14.dp),
                            color = if (uiState.isBookmarked) {
                                pageColors.accent.copy(alpha = 0.16f)
                            } else {
                                pageColors.secondaryText.copy(alpha = 0.12f)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (uiState.isBookmarked) {
                                        Icons.Rounded.Bookmark
                                    } else {
                                        Icons.Rounded.BookmarkBorder
                                    },
                                    contentDescription = "Bookmark",
                                    tint = if (uiState.isBookmarked) pageColors.accent else pageColors.text,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (uiState.isBookmarked) "Saved" else "Bookmark",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = if (uiState.isBookmarked) pageColors.accent else pageColors.text,
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            onClick = {
                                val nextLabel = viewModel.cycleReaderOrientation().label
                                Toast.makeText(context, "Orientation: $nextLabel", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (uiState.settings.readerOrientation != ReaderOrientation.AUTO) {
                                pageColors.accent.copy(alpha = 0.16f)
                            } else {
                                pageColors.secondaryText.copy(alpha = 0.12f)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ScreenRotation,
                                    contentDescription = "Rotate orientation",
                                    tint = if (uiState.settings.readerOrientation != ReaderOrientation.AUTO) {
                                        pageColors.accent
                                    } else {
                                        pageColors.text
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Rotate",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = if (uiState.settings.readerOrientation != ReaderOrientation.AUTO) {
                                        pageColors.accent
                                    } else {
                                        pageColors.text
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            onClick = {
                                isQuickControlsVisible = false
                                viewModel.openBookSettings()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = pageColors.secondaryText.copy(alpha = 0.12f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Book settings",
                                    tint = pageColors.text,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Settings",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = pageColors.text,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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

                    if (!useOriginalPdfPages && !useOriginalDocx) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    } else {
                        Text(
                            text = "Switch to Reflow mode in Settings to change font size or typeface.",
                            style = MaterialTheme.typography.labelSmall,
                            color = pageColors.secondaryText
                        )
                    }
                }
            }
        }

        // Minimal Warm Bronze & Honey floating bottom controls + thin straight-line progress bar
        AnimatedVisibility(
            visible = uiState.isChromeVisible && !isOverlayOpen,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .displayCutoutPadding()
                .fillMaxWidth()
                .padding(horizontal = if (isTablet) 32.dp else 16.dp, vertical = 6.dp)
        ) {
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

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = if (isTablet) 520.dp else 360.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = CircleShape,
                        color = opaqueChromeBg.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, opaqueChromeBorder),
                        shadowElevation = 2.dp
                    ) {
                        IconButton(
                            onClick = viewModel::toggleBookmark,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.isBookmarked) {
                                    Icons.Rounded.Bookmark
                                } else {
                                    Icons.Rounded.BookmarkBorder
                                },
                                contentDescription = if (uiState.isBookmarked) "Remove bookmark" else "Bookmark page",
                                tint = if (uiState.isBookmarked) pageColors.accent else pageColors.text,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    val stepPage: (Int) -> Unit = { delta ->
                        if (useOriginalDocx) {
                            val nextFraction = ((displayedProgressPercent + delta * 5) / 100f).coerceIn(0f, 1f)
                            docxExternalTargetFraction = nextFraction
                            viewModel.onDocxProgressFractionChanged(nextFraction)
                        } else if (useOriginalPdfPages) {
                            val next = (activeCurrentPage + delta).coerceIn(0, (activeTotalPages - 1).coerceAtLeast(0))
                            if (next != activeCurrentPage) {
                                pdfExternalTargetPage = next
                            }
                        } else if (bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL) {
                            val stepPx = (viewportHeightPx.floatValue * 0.85f).coerceAtLeast(180f) * delta
                            coroutineScope.launch { verticalListState.animateScrollBy(stepPx) }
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
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = opaqueChromeBg.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, opaqueChromeBorder),
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            IconButton(
                                onClick = { stepPage(-1) },
                                enabled = scrubberCurrent > 0 || (!useOriginalDocx && bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL && verticalListState.canScrollBackward),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronLeft,
                                    contentDescription = "Previous page",
                                    tint = pageColors.text,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = if (useOriginalDocx) {
                                    "${displayedProgressPercent}%"
                                } else {
                                    "${activeCurrentPage + 1} / $activeTotalPages"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = composeFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp
                                ),
                                color = pageColors.text,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            IconButton(
                                onClick = { stepPage(1) },
                                enabled = scrubberCurrent < scrubberTotal - 1 || (!useOriginalDocx && bookSettings.pageFlipStyle == PageFlipStyle.VERTICAL && verticalListState.canScrollForward),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Next page",
                                    tint = pageColors.text,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = opaqueChromeBg.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, opaqueChromeBorder),
                        shadowElevation = 2.dp
                    ) {
                        IconButton(
                            onClick = { isAnnotationsVisible = true },
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = "Highlights and notes",
                                tint = pageColors.text,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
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

                    Row(
                        modifier = Modifier
                            .widthIn(max = if (isTablet) 600.dp else 460.dp)
                            .fillMaxWidth()
                            .background(pageColors.background.copy(alpha = 0.88f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = displayCurrentLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = pageColors.secondaryText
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
                                activeTrackColor = pageColors.accent,
                                inactiveTrackColor = pageColors.secondaryText.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(20.dp)
                        )
                        Text(
                            text = displayPercentLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = pageColors.accent
                        )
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
                .padding(bottom = (if (uiState.isChromeVisible) 56.dp else 36.dp) + ttsBottomClearanceDp)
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

        AnimatedVisibility(
            visible = isTtsActiveForThisBook && !isOverlayOpen,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (uiState.isChromeVisible) 56.dp else 18.dp
                )
                .zIndex(3f)
        ) {
            ReaderTtsMiniPlayer(
                isPlaying = ttsState.isPlaying,
                isCollapsed = isTtsPlayerCollapsed,
                pageColors = pageColors,
                onTogglePlayPause = viewModel::toggleTtsPlayPause,
                onPrevious = viewModel::ttsPrevious,
                onNext = viewModel::ttsNext,
                onSpeedChange = viewModel::setTtsSpeed,
                onToggleCollapse = { isTtsPlayerCollapsed = !isTtsPlayerCollapsed },
                onClose = {
                    isTtsPlayerCollapsed = false
                    viewModel.stopTts()
                },
                isSynthesizing = ttsState.isSynthesizing,
                speed = ttsState.speed,
                voiceLabel = ttsState.voiceLabel,
                sleepTimerRemainingSec = ttsState.sleepTimerRemainingSec,
                stopAtChapterEnd = ttsState.stopAtChapterEnd,
                onSelectSleepTimerMinutes = viewModel::setTtsSleepTimer,
                onToggleStopAtChapterEnd = viewModel::setTtsStopAtChapterEnd,
                onOpenVoiceManager = onOpenTtsVoices
            )
        }

        if (showVoiceDownloadPrompt) {
            val isDl = defaultVoiceDownloadState is TtsModelDownloadState.Downloading ||
                defaultVoiceDownloadState is TtsModelDownloadState.Extracting
            val dlProgress = when (defaultVoiceDownloadState) {
                is TtsModelDownloadState.Downloading -> defaultVoiceDownloadState.progress
                is TtsModelDownloadState.Extracting -> 0.99f
                else -> 0f
            }
            val dlStatus = when (defaultVoiceDownloadState) {
                is TtsModelDownloadState.Extracting -> "Extracting voice pack…"
                is TtsModelDownloadState.Downloading -> "Downloading… ${(defaultVoiceDownloadState.progress * 100).toInt()}%"
                else -> null
            }
            val dlError = (defaultVoiceDownloadState as? TtsModelDownloadState.Error)?.message
            VoiceDownloadPromptDialog(
                onDownloadNow = viewModel::downloadDefaultVoicePack,
                onOpenVoiceManager = {
                    showVoiceDownloadPrompt = false
                    pendingTtsStart = null
                    onOpenTtsVoices()
                },
                onUseDeviceVoice = {
                    viewModel.useSystemDeviceVoice()
                    showVoiceDownloadPrompt = false
                    val action = pendingTtsStart
                    pendingTtsStart = null
                    action?.invoke()
                },
                onCancel = {
                    if (isDl) {
                        viewModel.cancelDefaultVoiceDownload()
                    }
                    showVoiceDownloadPrompt = false
                    pendingTtsStart = null
                },
                isDownloading = isDl,
                downloadProgress = dlProgress,
                statusMessage = dlStatus,
                errorMessage = dlError,
                surfaceColor = opaqueChromeBg,
                textColor = pageColors.text,
                secondaryTextColor = pageColors.secondaryText,
                accentColor = pageColors.accent
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = (if (uiState.isChromeVisible) 60.dp else 40.dp) + ttsBottomClearanceDp, start = 16.dp, end = 16.dp)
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
