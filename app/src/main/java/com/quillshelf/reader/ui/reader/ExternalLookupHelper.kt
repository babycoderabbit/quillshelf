package com.quillshelf.reader.ui.reader

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast

/**
 * Helpers for launching external dictionary, translation, and web search intents
 * from reader text selection actions.
 */
object ExternalLookupHelper {

    data class ProcessTextApp(
        val label: String,
        val packageName: String,
        val activityName: String
    )

    private const val GOOGLE_SEARCH_BASE_URL = "https://www.google.com/search?q="

    fun queryProcessTextApps(context: Context): List<ProcessTextApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_PROCESS_TEXT).apply {
            type = "text/plain"
        }
        val resolveInfos = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        }.getOrDefault(emptyList())

        val ownPackage = context.packageName
        return resolveInfos
            .mapNotNull { info ->
                val activityInfo = info.activityInfo ?: return@mapNotNull null
                val pkg = activityInfo.packageName ?: return@mapNotNull null
                val activity = activityInfo.name ?: return@mapNotNull null
                if (pkg == ownPackage) return@mapNotNull null
                val label = runCatching { info.loadLabel(pm)?.toString()?.trim() }
                    .getOrNull()
                    ?.takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null
                ProcessTextApp(
                    label = label,
                    packageName = pkg,
                    activityName = activity
                )
            }
            .distinctBy { it.packageName to it.label.lowercase() }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    fun launchProcessTextApp(context: Context, app: ProcessTextApp, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val intent = Intent(Intent.ACTION_PROCESS_TEXT).apply {
            type = "text/plain"
            component = ComponentName(app.packageName, app.activityName)
            putExtra(Intent.EXTRA_PROCESS_TEXT, trimmed)
            putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure { throwable ->
            if (throwable is ActivityNotFoundException) {
                Toast.makeText(
                    context,
                    "Unable to open ${app.label}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun openTranslator(context: Context, text: String, baseUrl: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        launchActionView(context, baseUrl + Uri.encode(trimmed))
    }

    fun openWebSearch(context: Context, query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        launchActionView(context, GOOGLE_SEARCH_BASE_URL + Uri.encode(trimmed))
    }

    fun lookupInExternalDictionary(context: Context, word: String) {
        val trimmed = word.trim()
        if (trimmed.isEmpty()) return

        val processTextIntent = Intent(Intent.ACTION_PROCESS_TEXT).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_PROCESS_TEXT, trimmed)
            putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
        }

        val resolves = processTextIntent.resolveActivity(context.packageManager) != null
        if (resolves) {
            val chooser = Intent.createChooser(processTextIntent, "Look up \"$trimmed\"").apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            val launched = runCatching {
                context.startActivity(chooser)
            }.onFailure { throwable ->
                if (throwable !is ActivityNotFoundException) {
                    return
                }
            }.isSuccess
            if (launched) {
                return
            }
            // Fall back to web search if no handler can be launched.
        }

        openWebSearch(context, "define $trimmed")
    }

    private fun launchActionView(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure { throwable ->
            if (throwable is ActivityNotFoundException) {
                Toast.makeText(
                    context,
                    "No app available to handle this action",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}
