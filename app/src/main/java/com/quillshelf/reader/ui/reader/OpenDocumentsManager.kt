package com.quillshelf.reader.ui.reader

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class OpenDocumentEntry(
    val bookId: Long,
    val title: String,
    val formatName: String,
    val progressPercent: Int
)

/**
 * Tracks currently open documents across reader sessions and controls visibility
 * of the multi-document switcher overlay.
 */
@Singleton
class OpenDocumentsManager @Inject constructor() {

    private val _openDocuments = MutableStateFlow<List<OpenDocumentEntry>>(emptyList())
    val openDocuments: StateFlow<List<OpenDocumentEntry>> = _openDocuments.asStateFlow()

    private val _isSwitcherVisible = MutableStateFlow(false)
    val isSwitcherVisible: StateFlow<Boolean> = _isSwitcherVisible.asStateFlow()

    private val _isReaderActive = MutableStateFlow(false)
    val isReaderActive: StateFlow<Boolean> = _isReaderActive.asStateFlow()

    private val activeReaderBookIds = MutableStateFlow<Set<Long>>(emptySet())
    private var anonymousActiveCount = 0

    @Volatile
    private var suppressLeaveHintUntilMillis: Long = 0L

    init {
        suppressHook = { suppressNextLeaveHint() }
    }

    fun suppressNextLeaveHint(durationMs: Long = 3_000L) {
        suppressLeaveHintUntilMillis = System.currentTimeMillis() + durationMs.coerceAtLeast(0L)
    }

    fun shouldSuppressLeaveHint(): Boolean {
        return System.currentTimeMillis() <= suppressLeaveHintUntilMillis
    }

    fun registerOpen(
        bookId: Long,
        title: String,
        formatName: String,
        progressPercent: Int
    ) {
        val entry = OpenDocumentEntry(
            bookId = bookId,
            title = title,
            formatName = formatName,
            progressPercent = progressPercent.coerceIn(0, 100)
        )
        _openDocuments.update { current ->
            if (current.any { it.bookId == bookId }) {
                current.map { if (it.bookId == bookId) entry else it }
            } else {
                current + entry
            }
        }
    }

    fun closeDocument(bookId: Long) {
        activeReaderBookIds.update { it - bookId }
        syncReaderActiveState()
        _openDocuments.update { current ->
            current.filterNot { it.bookId == bookId }
        }
    }

    fun openSwitcher() {
        _isSwitcherVisible.value = true
    }

    fun closeSwitcher() {
        _isSwitcherVisible.value = false
    }

    fun setReaderActive(active: Boolean) {
        synchronized(this) {
            if (active) {
                anonymousActiveCount++
            } else {
                anonymousActiveCount = (anonymousActiveCount - 1).coerceAtLeast(0)
            }
            syncReaderActiveState()
        }
    }

    fun setReaderActive(active: Boolean, bookId: Long) {
        synchronized(this) {
            activeReaderBookIds.update { current ->
                if (active) current + bookId else current - bookId
            }
            syncReaderActiveState()
        }
    }

    private fun syncReaderActiveState() {
        _isReaderActive.value = activeReaderBookIds.value.isNotEmpty() || anonymousActiveCount > 0
    }

    companion object {
        @Volatile
        var suppressHook: (() -> Unit)? = null

        fun suppressNextLeaveHintGlobal() {
            suppressHook?.invoke()
        }
    }
}
