package com.quillshelf.reader.data.engine.common

data class StyledTextRun(
    val text: String,
    val fontSize: Float = 12f,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isHeadingStyle: Boolean = false,
    val headingLevel: Int? = null,
    val pageIndex: Int = 0,
    val isParagraphBreak: Boolean = false,
    val isSoftLineBreak: Boolean = false,
    val tableRows: List<List<String>>? = null,
    val imagePageIndex: Int? = null,
    val imageCropRect: List<Float>? = null
)
