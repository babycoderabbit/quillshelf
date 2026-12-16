package com.quillshelf.reader.ui.reader

import com.quillshelf.reader.domain.model.Annotation
import com.quillshelf.reader.domain.model.ReaderSettings
import com.quillshelf.reader.domain.model.document.Document
import com.quillshelf.reader.domain.model.document.DocumentBlock

enum class ReaderPopover {
    NONE,
    BRIGHTNESS,
    FONT
}

data class ReaderBlockItem(
    val id: Int,
    val chapterIndex: Int,
    val block: DocumentBlock
)

data class ReaderUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val document: Document? = null,
    val flattenedBlocks: List<ReaderBlockItem> = emptyList(),
    val chapterStartBlockIndices: Map<Int, Int> = emptyMap(),
    val initialScrollBlockIndex: Int = 0,
    val currentOffset: Long = 0L,
    val progressPercent: Int = 0,
    val currentChapterTitle: String = "",
    val chapterProgressList: List<ChapterProgressInfo> = emptyList(),
    val settings: ReaderSettings = ReaderSettings(),
    val isChromeVisible: Boolean = true,
    val isTocVisible: Boolean = false,
    val activePopover: ReaderPopover = ReaderPopover.NONE,
    val isBookmarked: Boolean = false,
    val annotations: List<Annotation> = emptyList(),
    val selectedBlockForHighlight: ReaderBlockItem? = null
)
