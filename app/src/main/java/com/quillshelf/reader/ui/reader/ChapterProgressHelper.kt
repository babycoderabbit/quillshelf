package com.quillshelf.reader.ui.reader

import com.quillshelf.reader.domain.model.document.DocumentChapter
import kotlin.math.roundToInt

enum class ChapterStatus {
    COMPLETED,
    IN_PROGRESS,
    UNREAD
}

data class ChapterProgressInfo(
    val chapter: DocumentChapter,
    val status: ChapterStatus,
    val progressPercent: Int
)

object ChapterProgressHelper {

    fun computePageProgressFraction(pageIndex: Int, totalPages: Int): Float {
        val safeTotal = totalPages.coerceAtLeast(1)
        if (safeTotal <= 1) return 1f
        return (pageIndex.coerceIn(0, safeTotal - 1).toFloat() / (safeTotal - 1).toFloat())
            .coerceIn(0f, 1f)
    }

    fun computePageProgressPercent(pageIndex: Int, totalPages: Int): Int {
        return (computePageProgressFraction(pageIndex, totalPages) * 100f)
            .roundToInt()
            .coerceIn(0, 100)
    }

    fun computeChapterProgress(
        chapters: List<DocumentChapter>,
        currentOffset: Long
    ): List<ChapterProgressInfo> {
        return chapters.map { chapter ->
            val length = (chapter.endOffset - chapter.startOffset).coerceAtLeast(1L)
            when {
                currentOffset >= chapter.endOffset && chapter.endOffset > chapter.startOffset -> {
                    ChapterProgressInfo(
                        chapter = chapter,
                        status = ChapterStatus.COMPLETED,
                        progressPercent = 100
                    )
                }
                currentOffset >= chapter.startOffset && currentOffset < chapter.endOffset -> {
                    val pct = (((currentOffset - chapter.startOffset).toDouble() / length.toDouble()) * 100.0)
                        .roundToInt()
                        .coerceIn(1, 99)
                    ChapterProgressInfo(
                        chapter = chapter,
                        status = ChapterStatus.IN_PROGRESS,
                        progressPercent = pct
                    )
                }
                else -> {
                    ChapterProgressInfo(
                        chapter = chapter,
                        status = ChapterStatus.UNREAD,
                        progressPercent = 0
                    )
                }
            }
        }
    }

    fun computeChapterProgressForPdfPage(
        chapters: List<DocumentChapter>,
        currentPdfPage: Int,
        totalPdfPages: Int
    ): List<ChapterProgressInfo> {
        if (chapters.isEmpty()) return emptyList()
        val maxPage = (totalPdfPages - 1).coerceAtLeast(0)
        val clampedPage = currentPdfPage.coerceIn(0, maxPage)
        return chapters.mapIndexed { idx, chapter ->
            val startPage = chapter.blocks.mapNotNull { it.pdfPageIndex }.minOrNull()
                ?: if (idx == 0) 0 else -1
            val nextStartPage = chapters.getOrNull(idx + 1)
                ?.blocks?.mapNotNull { it.pdfPageIndex }?.minOrNull()
            val endPage = chapter.blocks.mapNotNull { it.pdfPageIndex }.maxOrNull()
                ?: nextStartPage?.let { (it - 1).coerceAtLeast(startPage) }
                ?: maxPage
            if (startPage < 0) {
                ChapterProgressInfo(
                    chapter = chapter,
                    status = ChapterStatus.UNREAD,
                    progressPercent = 0
                )
            } else {
                val safeEnd = (nextStartPage?.let { (it - 1).coerceAtLeast(startPage) } ?: endPage)
                    .coerceAtLeast(startPage)
                when {
                    clampedPage > safeEnd -> ChapterProgressInfo(
                        chapter = chapter,
                        status = ChapterStatus.COMPLETED,
                        progressPercent = 100
                    )
                    clampedPage in startPage..safeEnd -> {
                        val span = (safeEnd - startPage + 1).coerceAtLeast(1)
                        val pct = (((clampedPage - startPage + 1).toDouble() / span.toDouble()) * 100.0)
                            .roundToInt()
                            .coerceIn(1, 99)
                        ChapterProgressInfo(
                            chapter = chapter,
                            status = if (clampedPage == maxPage && idx == chapters.lastIndex) {
                                ChapterStatus.COMPLETED
                            } else {
                                ChapterStatus.IN_PROGRESS
                            },
                            progressPercent = if (clampedPage == maxPage && idx == chapters.lastIndex) {
                                100
                            } else {
                                pct
                            }
                        )
                    }
                    else -> ChapterProgressInfo(
                        chapter = chapter,
                        status = ChapterStatus.UNREAD,
                        progressPercent = 0
                    )
                }
            }
        }
    }
}
