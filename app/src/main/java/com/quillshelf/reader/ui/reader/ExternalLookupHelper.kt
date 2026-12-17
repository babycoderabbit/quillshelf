package com.quillshelf.reader.ui.reader

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * Helpers for launching external dictionary, translation, and web search intents
 * from reader text selection actions.
 */
object ExternalLookupHelper {

    private const val GOOGLE_SEARCH_BASE_URL = "https://www.google.com/search?q="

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
