package com.quillshelf.reader.ui.reader

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.quillshelf.reader.data.engine.docx.DocxHtmlRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.atomic.AtomicBoolean

private const val LARGE_HTML_THRESHOLD_CHARS = 900_000
private const val DOCX_LOCAL_HOST = "quillshelf.local"
private const val DOCX_LOCAL_BASE_URL = "https://$DOCX_LOCAL_HOST/"

private sealed interface DocxLoadState {
    data object Loading : DocxLoadState
    data class Ready(val html: String, val mediaDir: File, val indexFile: File? = null) : DocxLoadState
    data class Error(val message: String) : DocxLoadState
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DocxOriginalViewer(
    filePath: String,
    initialProgressFraction: Float,
    externalTargetFraction: Float?,
    onExternalTargetConsumed: () -> Unit,
    onProgressChanged: (Float) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    onTextSelected: ((text: String, bounds: Rect) -> Unit)? = null,
    onSelectionCleared: (() -> Unit)? = null,
    clearSelectionSignal: Int = 0,
    pageColors: ReaderPageColors? = null,
    volumeButtonsFlip: Boolean = false
) {
    val context = LocalContext.current
    val currentOnProgressChanged by rememberUpdatedState(onProgressChanged)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnExternalTargetConsumed by rememberUpdatedState(onExternalTargetConsumed)
    val currentExternalTargetFraction by rememberUpdatedState(externalTargetFraction)
    val currentInitialFraction by rememberUpdatedState(initialProgressFraction)
    val currentOnTextSelected by rememberUpdatedState(onTextSelected)
    val currentOnSelectionCleared by rememberUpdatedState(onSelectionCleared)

    var loadState by remember(filePath) { mutableStateOf<DocxLoadState>(DocxLoadState.Loading) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageLoaded by remember(filePath) { mutableStateOf(false) }
    val isDisposed = remember { AtomicBoolean(false) }

    LaunchedEffect(filePath) {
        loadState = DocxLoadState.Loading
        pageLoaded = false
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val mediaDir = DocxHtmlRenderer.getCacheDir(context.cacheDir, filePath)
                val inputStream = if (filePath.startsWith("content://") || filePath.startsWith("file://")) {
                    context.contentResolver.openInputStream(Uri.parse(filePath))
                } else {
                    val file = File(filePath)
                    if (file.exists() && file.canRead()) file.inputStream() else null
                } ?: error("Unable to open DOCX file")

                val html = inputStream.use { stream ->
                    DocxHtmlRenderer.renderToHtml(stream, mediaDir)
                }
                val indexFile = if (html.length > LARGE_HTML_THRESHOLD_CHARS) {
                    runCatching {
                        File(mediaDir, "index.html").also { it.writeText(html, Charsets.UTF_8) }
                    }.getOrNull()
                } else {
                    null
                }
                DocxLoadState.Ready(html = html, mediaDir = mediaDir, indexFile = indexFile)
            }
        }
        loadState = result.getOrElse { err ->
            DocxLoadState.Error(err.message ?: "Unable to render DOCX document")
        }
    }

    LaunchedEffect(externalTargetFraction, pageLoaded, webViewRef) {
        val target = externalTargetFraction ?: return@LaunchedEffect
        val wv = webViewRef
        if (pageLoaded && wv != null) {
            val clamped = target.coerceIn(0f, 1f)
            wv.evaluateJavascript(
                "window.__quillshelfScrollToFraction && window.__quillshelfScrollToFraction($clamped);",
                null
            )
            currentOnExternalTargetConsumed()
        }
    }

    DisposableEffect(volumeButtonsFlip, webViewRef) {
        val wv = webViewRef
        val handler: (Int) -> Boolean = { delta ->
            if (wv != null && wv.height > 0) {
                val stepPx = (wv.height * 0.85f).toInt().coerceAtLeast(100) * delta
                val canScroll = wv.canScrollVertically(if (delta > 0) 1 else -1)
                if (canScroll) {
                    wv.scrollBy(0, stepPx)
                    true
                } else {
                    false
                }
            } else {
                false
            }
        }
        if (volumeButtonsFlip && wv != null) {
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

    LaunchedEffect(clearSelectionSignal, webViewRef) {
        if (clearSelectionSignal > 0) {
            webViewRef?.evaluateJavascript("window.__quillshelfClearSelection && window.__quillshelfClearSelection();", null)
        }
    }

    DisposableEffect(Unit) {
        isDisposed.set(false)
        onDispose {
            isDisposed.set(true)
            webViewRef?.apply {
                stopLoading()
                removeJavascriptInterface("QuillshelfBridge")
                destroy()
            }
            webViewRef = null
        }
    }

    val effectiveBg = pageColors?.background ?: MaterialTheme.colorScheme.background
    val effectiveText = pageColors?.text ?: MaterialTheme.colorScheme.onBackground
    val effectiveSecondaryText = pageColors?.secondaryText ?: MaterialTheme.colorScheme.onSurfaceVariant
    val effectiveAccent = pageColors?.accent ?: MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(effectiveBg),
        contentAlignment = Alignment.Center
    ) {
        when (val state = loadState) {
            DocxLoadState.Loading -> {
                CircularProgressIndicator(color = effectiveAccent)
            }
            is DocxLoadState.Error -> {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Unable to display original layout",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = effectiveText,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = effectiveSecondaryText,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is DocxLoadState.Ready -> {
                var loadedState by remember(filePath) { mutableStateOf<DocxLoadState.Ready?>(null) }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        WebView(viewContext).apply {
                            settings.apply {
                                blockNetworkLoads = false
                                allowFileAccess = false
                                allowContentAccess = false
                                builtInZoomControls = true
                                displayZoomControls = false
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                javaScriptEnabled = true
                                domStorageEnabled = false
                                databaseEnabled = false
                            }
                            addJavascriptInterface(
                                object {
                                    @JavascriptInterface
                                    fun onProgressChanged(fraction: Double) {
                                        if (isDisposed.get() || fraction.isNaN() || fraction.isInfinite()) return
                                        val clamped = fraction.toFloat().coerceIn(0f, 1f)
                                        post {
                                            if (isDisposed.get()) return@post
                                            currentOnProgressChanged(clamped)
                                        }
                                    }

                                    @JavascriptInterface
                                    fun onTap() {
                                        if (isDisposed.get()) return
                                        post {
                                            if (isDisposed.get()) return@post
                                            currentOnTap()
                                        }
                                    }

                                    @JavascriptInterface
                                    fun onSelectionChanged(
                                        text: String,
                                        left: Double,
                                        top: Double,
                                        right: Double,
                                        bottom: Double,
                                        viewportWidth: Double,
                                        viewportHeight: Double
                                    ) {
                                        if (isDisposed.get()) return
                                        val trimmed = text.trim()
                                        if (trimmed.isEmpty()) {
                                            post {
                                                if (isDisposed.get()) return@post
                                                currentOnSelectionCleared?.invoke()
                                            }
                                            return
                                        }
                                        post {
                                            if (isDisposed.get()) return@post
                                            val w = width.toFloat().coerceAtLeast(1f)
                                            val h = height.toFloat().coerceAtLeast(1f)
                                            val vw = viewportWidth.toFloat().coerceAtLeast(1f)
                                            val vh = viewportHeight.toFloat().coerceAtLeast(1f)
                                            val scaleX = w / vw
                                            val scaleY = h / vh
                                            val bounds = Rect(
                                                left = (left.toFloat() * scaleX).coerceIn(0f, w),
                                                top = (top.toFloat() * scaleY).coerceIn(0f, h),
                                                right = (right.toFloat() * scaleX).coerceIn(0f, w),
                                                bottom = (bottom.toFloat() * scaleY).coerceIn(0f, h)
                                            )
                                            currentOnTextSelected?.invoke(trimmed, bounds)
                                        }
                                    }

                                    @JavascriptInterface
                                    fun onSelectionCleared() {
                                        if (isDisposed.get()) return
                                        post {
                                            if (isDisposed.get()) return@post
                                            currentOnSelectionCleared?.invoke()
                                        }
                                    }
                                },
                                "QuillshelfBridge"
                            )
                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): WebResourceResponse {
                                    val url = request?.url
                                    if (url == null ||
                                        !url.scheme.equals("https", ignoreCase = true) ||
                                        !url.host.equals(DOCX_LOCAL_HOST, ignoreCase = true)
                                    ) {
                                        return WebResourceResponse(
                                            "text/plain",
                                            "UTF-8",
                                            403,
                                            "Forbidden",
                                            emptyMap(),
                                            ByteArrayInputStream(ByteArray(0))
                                        )
                                    }
                                    val relPath = (url.path ?: "").removePrefix("/")
                                    val decoded = runCatching { Uri.decode(relPath) }.getOrDefault(relPath)
                                    if (decoded.isBlank() || decoded.contains("..")) {
                                        return WebResourceResponse(
                                            "text/plain",
                                            "UTF-8",
                                            404,
                                            "Not Found",
                                            emptyMap(),
                                            ByteArrayInputStream(ByteArray(0))
                                        )
                                    }
                                    val mediaRoot = state.mediaDir
                                    val targetFile = File(mediaRoot, decoded)
                                    val canonicalRoot = runCatching { mediaRoot.canonicalPath }.getOrNull()
                                    val canonicalTarget = runCatching { targetFile.canonicalPath }.getOrNull()
                                    if (canonicalRoot == null ||
                                        canonicalTarget == null ||
                                        !canonicalTarget.startsWith(canonicalRoot + File.separator) ||
                                        !targetFile.isFile
                                    ) {
                                        return WebResourceResponse(
                                            "text/plain",
                                            "UTF-8",
                                            404,
                                            "Not Found",
                                            emptyMap(),
                                            ByteArrayInputStream(ByteArray(0))
                                        )
                                    }
                                    val mimeType = when (targetFile.extension.lowercase()) {
                                        "html", "htm" -> "text/html"
                                        "png" -> "image/png"
                                        "jpg", "jpeg" -> "image/jpeg"
                                        "gif" -> "image/gif"
                                        "webp" -> "image/webp"
                                        "svg" -> "image/svg+xml"
                                        "bmp" -> "image/bmp"
                                        "css" -> "text/css"
                                        else -> "application/octet-stream"
                                    }
                                    val stream = runCatching { FileInputStream(targetFile) }.getOrNull()
                                        ?: return WebResourceResponse(
                                            "text/plain",
                                            "UTF-8",
                                            404,
                                            "Not Found",
                                            emptyMap(),
                                            ByteArrayInputStream(ByteArray(0))
                                        )
                                    return WebResourceResponse(
                                        mimeType,
                                        "UTF-8",
                                        stream
                                    )
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val uri = request?.url ?: return true
                                    val scheme = uri.scheme?.lowercase()
                                    return when (scheme) {
                                        "https" -> {
                                            if (uri.host.equals(DOCX_LOCAL_HOST, ignoreCase = true)) {
                                                false
                                            } else {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, uri)
                                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                }
                                                true
                                            }
                                        }
                                        "http", "mailto" -> {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, uri)
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                            true
                                        }
                                        else -> true
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    pageLoaded = true
                                    if (currentExternalTargetFraction == null) {
                                        val restore = currentInitialFraction.coerceIn(0f, 1f)
                                        if (restore > 0.001f) {
                                            view?.evaluateJavascript(
                                                "window.__quillshelfScrollToFraction && window.__quillshelfScrollToFraction($restore);",
                                                null
                                            )
                                        }
                                    }
                                }
                            }
                            webViewRef = this
                        }
                    },
                    update = { webView ->
                        if (loadedState !== state) {
                            loadedState = state
                            val prewrittenIndex = state.indexFile
                            if (prewrittenIndex != null && prewrittenIndex.exists()) {
                                webView.loadUrl("${DOCX_LOCAL_BASE_URL}index.html")
                            } else {
                                webView.loadDataWithBaseURL(DOCX_LOCAL_BASE_URL, state.html, "text/html", "UTF-8", null)
                            }
                        }
                    }
                )
            }
        }
    }
}
