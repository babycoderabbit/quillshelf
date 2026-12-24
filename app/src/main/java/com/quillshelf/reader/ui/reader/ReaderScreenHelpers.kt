package com.quillshelf.reader.ui.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.quillshelf.reader.domain.model.ReaderOrientation
import kotlinx.coroutines.delay

/**
 * Forces the requested reading orientation (Portrait, Landscape Left, Landscape Right, or Auto)
 * regardless of the device's system auto-rotate setting, and restores UNSPECIFIED when leaving
 * the reader.
 */
@Composable
fun ReaderOrientationEffect(orientation: ReaderOrientation) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    DisposableEffect(activity, orientation) {
        if (activity != null) {
            activity.requestedOrientation = when (orientation) {
                ReaderOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                ReaderOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                ReaderOrientation.LANDSCAPE_LEFT -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                ReaderOrientation.LANDSCAPE_RIGHT -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
            }
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}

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
 * Returns the device's system screen-off timeout rounded to whole minutes (minimum 1).
 */
fun getSystemScreenTimeoutMinutes(context: Context): Int {
    val ms = try {
        Settings.System.getInt(
            context.contentResolver,
            Settings.System.SCREEN_OFF_TIMEOUT,
            60_000
        ).toLong().coerceAtLeast(60_000L)
    } catch (_: Exception) {
        60_000L
    }
    return (ms / 60_000L).toInt().coerceAtLeast(1)
}

/**
 * Keeps the screen awake for the system screen-off timeout plus [extraMinutes]
 * after each user interaction ([interactionKey] change), then clears FLAG_KEEP_SCREEN_ON.
 * Also clears the flag on ON_PAUSE and re-arms on ON_RESUME.
 */
@Composable
fun ReaderScreenOnTimerEffect(extraMinutes: Int, interactionKey: Int) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val window = remember(context) { context.findActivity()?.window }
    var resumeTick by remember { mutableIntStateOf(0) }

    DisposableEffect(window, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> resumeTick++
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(window, extraMinutes, interactionKey, resumeTick) {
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
