package com.quillshelf.reader.ui.reader

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.quillshelf.reader.data.engine.docx.DocxHtmlRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val LARGE_HTML_THRESHOLD_CHARS = 900_000

private sealed interface DocxLoadState {
    data object Loading : DocxLoadState
    data class Ready(val html: String, val mediaDir: File) : DocxLoadState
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentOnProgressChanged by rememberUpdatedState(onProgressChanged)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnExternalTargetConsumed by rememberUpdatedState(onExternalTargetConsumed)
    val currentInitialFraction by rememberUpdatedState(initialProgressFraction)

    var loadState by remember(filePath) { mutableStateOf<DocxLoadState>(DocxLoadState.Loading) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageLoaded by remember(filePath) { mutableStateOf(false) }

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
                DocxLoadState.Ready(html = html, mediaDir = mediaDir)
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
            wv.evaluateJavascript("window.__quillshelfScrollToFraction($clamped);", null)
            currentOnExternalTargetConsumed()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                removeJavascriptInterface("QuillshelfBridge")
                destroy()
            }
            webViewRef = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFE8EBF0)),
        contentAlignment = Alignment.Center
    ) {
        when (val state = loadState) {
            DocxLoadState.Loading -> {
                CircularProgressIndicator()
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
                        color = Color(0xFF1A1A1A),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF4B5563),
                        textAlign = TextAlign.Center
                    )
                }
            }
            is DocxLoadState.Ready -> {
                var loadedSignature by remember(filePath) { mutableStateOf<Int?>(null) }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        WebView(viewContext).apply {
                            settings.apply {
                                blockNetworkLoads = true
                                allowFileAccess = true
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
                                        val clamped = fraction.toFloat().coerceIn(0f, 1f)
                                        post { currentOnProgressChanged(clamped) }
                                    }

                                    @JavascriptInterface
                                    fun onTap() {
                                        post { currentOnTap() }
                                    }
                                },
                                "QuillshelfBridge"
                            )
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val scheme = request?.url?.scheme?.lowercase()
                                    // Keep everything strictly offline; block external navigation
                                    return scheme != "file"
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    pageLoaded = true
                                    val restore = currentInitialFraction.coerceIn(0f, 1f)
                                    if (restore > 0.001f) {
                                        view?.evaluateJavascript(
                                            "window.__quillshelfScrollToFraction($restore);",
                                            null
                                        )
                                    }
                                }
                            }
                            webViewRef = this
                        }
                    },
                    update = { webView ->
                        val sig = state.html.hashCode()
                        if (loadedSignature != sig) {
                            loadedSignature = sig
                            if (state.html.length > LARGE_HTML_THRESHOLD_CHARS) {
                                val indexFile = File(state.mediaDir, "index.html")
                                runCatching {
                                    indexFile.writeText(state.html, Charsets.UTF_8)
                                    webView.loadUrl("file://${indexFile.absolutePath}")
                                }.onFailure {
                                    val baseUrl = "file://${state.mediaDir.absolutePath}/"
                                    webView.loadDataWithBaseURL(baseUrl, state.html, "text/html", "UTF-8", null)
                                }
                            } else {
                                val baseUrl = "file://${state.mediaDir.absolutePath}/"
                                webView.loadDataWithBaseURL(baseUrl, state.html, "text/html", "UTF-8", null)
                            }
                        }
                    }
                )
            }
        }
    }
}
