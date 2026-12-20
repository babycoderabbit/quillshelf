package com.quillshelf.reader.ui.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay

/**
 * Toggles immersive full-screen mode by hiding/showing system bars with transient
 * swipe reveal, always restoring system bars when disposed.
 */
@Composable
fun FullScreenImmersiveEffect(enabled: Boolean) {
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val window = remember(view) { view.context.findActivity()?.window }

    val applySystemBars: (Boolean) -> Unit = remember(window) {
        { hideBars ->
            window?.let { win ->
                val controller = WindowCompat.getInsetsController(win, win.decorView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (hideBars) {
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }

    DisposableEffect(enabled, view, window, lifecycleOwner) {
        view.post { applySystemBars(enabled) }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                view.post { applySystemBars(enabled) }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            applySystemBars(false)
        }
    }
}

/**
 * Keeps the screen awake for the system screen-off timeout plus [extraMinutes]
 * after each user interaction ([interactionKey] change), then clears FLAG_KEEP_SCREEN_ON.
 */
@Composable
fun ReaderScreenOnTimerEffect(extraMinutes: Int, interactionKey: Int) {
    val context = LocalContext.current
    val window = remember(context) { context.findActivity()?.window }

    DisposableEffect(window) {
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(window, extraMinutes, interactionKey) {
        if (window == null || extraMinutes <= 0) {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            return@LaunchedEffect
        }

        val baseTimeoutMs = try {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_OFF_TIMEOUT,
                60_000
            ).toLong().coerceAtLeast(0L)
        } catch (_: Exception) {
            60_000L
        }

        val totalDurationMs = baseTimeoutMs + extraMinutes * 60_000L
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        try {
            delay(totalDurationMs)
        } finally {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
