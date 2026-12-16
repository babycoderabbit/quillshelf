package com.quillshelf.reader.domain.model

import java.util.Locale

enum class BookFormat(
    val extension: String,
    val mimeTypes: Set<String>
) {
    PDF(
        extension = "pdf",
        mimeTypes = setOf("application/pdf")
    ),
    EPUB(
        extension = "epub",
        mimeTypes = setOf("application/epub+zip")
    ),
    MOBI(
        extension = "mobi",
        mimeTypes = setOf("application/x-mobipocket-ebook", "application/vnd.amazon.mobi8-ebook")
    ),
    MD(
        extension = "md",
        mimeTypes = setOf("text/markdown", "text/x-markdown")
    ),
    TXT(
        extension = "txt",
        mimeTypes = setOf("text/plain")
    ),
    DOCX(
        extension = "docx",
        mimeTypes = setOf(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        )
    );

    companion object {
        fun fromExtension(ext: String): BookFormat? {
            val normalized = ext.trim().removePrefix(".").lowercase(Locale.ROOT)
            return entries.firstOrNull { it.extension == normalized }
        }

        fun fromFileName(fileName: String): BookFormat? {
            val dotIndex = fileName.lastIndexOf('.')
            if (dotIndex <= 0 || dotIndex == fileName.lastIndex) return null
            val ext = fileName.substring(dotIndex + 1)
            return fromExtension(ext)
        }

        fun isSupportedFileName(fileName: String): Boolean = fromFileName(fileName) != null

        fun extractTitleFromFileName(fileName: String): String {
            val dotIndex = fileName.lastIndexOf('.')
            val baseName = if (dotIndex > 0) fileName.substring(0, dotIndex) else fileName
            return baseName
                .replace('_', ' ')
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifEmpty { fileName }
        }
    }
}
