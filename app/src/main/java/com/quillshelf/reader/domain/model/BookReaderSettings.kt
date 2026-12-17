package com.quillshelf.reader.domain.model

enum class ReaderColorMode(val label: String) {
    WHITE("White"),
    BLACK("Black"),
    SEPIA("Sepia"),
    GRAY_SOFT("Gray"),
    HIGH_CONTRAST("High Contrast"),
    FOLLOW_SYSTEM("Follow System")
}

enum class PageFlipStyle(val label: String) {
    HORIZONTAL("Horizontal"),
    VERTICAL("Vertical")
}

enum class ReaderTextDirection(val label: String) {
    SYSTEM("System"),
    LTR("LTR"),
    RTL("RTL")
}

enum class ProgressIndicatorMode(val label: String) {
    LINE("Line"),
    PAGE_NUMBER("Page #"),
    PERCENTAGE("Percent"),
    DISABLED("Off")
}

data class BookReaderSettings(
    val bookId: Long,
    val colorMode: ReaderColorMode = ReaderColorMode.FOLLOW_SYSTEM,
    val pageFlipStyle: PageFlipStyle = PageFlipStyle.HORIZONTAL,
    val volumeButtonsFlip: Boolean = false,
    val fontSizeSp: Float = 17f,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.SERIF,
    val textDirection: ReaderTextDirection = ReaderTextDirection.SYSTEM,
    val pageMarginDp: Int = 20,
    val progressIndicatorMode: ProgressIndicatorMode = ProgressIndicatorMode.LINE
)
