package com.quillshelf.reader.ui.reader

import com.quillshelf.reader.domain.model.document.DocumentChapter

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
                        .toInt()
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
}
