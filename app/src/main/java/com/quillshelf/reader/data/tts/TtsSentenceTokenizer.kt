package com.quillshelf.reader.data.tts

object TtsSentenceTokenizer {

    private val URL_REGEX = Regex("""(?:https?://|www\.)\S+""", RegexOption.IGNORE_CASE)

    private val SINGLE_TOKEN_ABBREVIATIONS = setOf(
        "mr",
        "mrs",
        "dr",
        "ms",
        "prof",
        "sr",
        "jr",
        "st",
        "vs",
        "etc",
        "vol",
        "ch",
        "fig",
        "inc",
        "ltd",
        "co",
        "no",
        "p",
        "pp"
    )

    private val MULTI_DOT_ABBREVIATIONS = setOf(
        "e.g.",
        "i.e.",
        "u.s.",
        "u.k.",
        "a.m.",
        "p.m."
    )

    private val CLOSING_PUNCTUATION = setOf('"', '\'', '\u201D', '\u2019', ')', ']', '}')

    fun tokenize(
        text: String,
        blockIndex: Int = 0,
        startSentenceIndex: Int = 0,
        pdfPageIndex: Int? = null
    ): List<TtsSentence> {
        if (text.isBlank()) return emptyList()

        val urlRanges = URL_REGEX.findAll(text).map { it.range }.toList()
        val result = mutableListOf<TtsSentence>()
        var sentenceStart = skipWhitespace(text, 0)
        var i = sentenceStart
        var nextIndex = startSentenceIndex

        while (i < text.length) {
            val ch = text[i]

            if (isInsideRange(i, urlRanges)) {
                val urlEnd = urlRanges.first { i in it }.last + 1
                i = urlEnd
                continue
            }

            if (ch == '\n' || ch == '\r') {
                val emitted = emitSentenceIfValid(
                    source = text,
                    rawStart = sentenceStart,
                    rawEnd = i,
                    urlRanges = urlRanges,
                    index = nextIndex,
                    blockIndex = blockIndex,
                    pdfPageIndex = pdfPageIndex
                )
                if (emitted != null) {
                    result.add(emitted)
                    nextIndex++
                }
                i = skipWhitespace(text, i + 1)
                sentenceStart = i
                continue
            }

            if (ch == '.' || ch == '!' || ch == '?') {
                if (ch == '.') {
                    if (isPartOfEllipsis(text, i)) {
                        var end = i
                        while (end < text.length && text[end] == '.') end++
                        end = advanceClosingPunctuation(text, end)
                        val nextContent = skipWhitespace(text, end)
                        val continuesMidSentence = nextContent < text.length && text[nextContent].isLowerCase()
                        if (!continuesMidSentence && isBoundaryAfterPunctuation(text, end)) {
                            val emitted = emitSentenceIfValid(
                                source = text,
                                rawStart = sentenceStart,
                                rawEnd = end,
                                urlRanges = urlRanges,
                                index = nextIndex,
                                blockIndex = blockIndex,
                                pdfPageIndex = pdfPageIndex
                            )
                            if (emitted != null) {
                                result.add(emitted)
                                nextIndex++
                            }
                            i = skipWhitespace(text, end)
                            sentenceStart = i
                            continue
                        }
                        i = end
                        continue
                    }

                    if (isDecimalPoint(text, i) || isAbbreviationPeriod(text, i)) {
                        i++
                        continue
                    }
                }

                var end = i + 1
                while (end < text.length && (text[end] == '!' || text[end] == '?' || text[end] == '.')) {
                    end++
                }
                end = advanceClosingPunctuation(text, end)

                if (isBoundaryAfterPunctuation(text, end)) {
                    val emitted = emitSentenceIfValid(
                        source = text,
                        rawStart = sentenceStart,
                        rawEnd = end,
                        urlRanges = urlRanges,
                        index = nextIndex,
                        blockIndex = blockIndex,
                        pdfPageIndex = pdfPageIndex
                    )
                    if (emitted != null) {
                        result.add(emitted)
                        nextIndex++
                    }
                    i = skipWhitespace(text, end)
                    sentenceStart = i
                    continue
                }
                i = end
                continue
            }

            i++
        }

        if (sentenceStart < text.length) {
            val emitted = emitSentenceIfValid(
                source = text,
                rawStart = sentenceStart,
                rawEnd = text.length,
                urlRanges = urlRanges,
                index = nextIndex,
                blockIndex = blockIndex,
                pdfPageIndex = pdfPageIndex
            )
            if (emitted != null) {
                result.add(emitted)
            }
        }

        return result
    }

    fun tokenizeBlocks(
        blocks: List<String>,
        pdfPageIndices: List<Int?>? = null
    ): List<TtsSentence> {
        val all = mutableListOf<TtsSentence>()
        var nextIndex = 0
        blocks.forEachIndexed { blockIdx, blockText ->
            val pageIdx = pdfPageIndices?.getOrNull(blockIdx)
            val sentences = tokenize(
                text = blockText,
                blockIndex = blockIdx,
                startSentenceIndex = nextIndex,
                pdfPageIndex = pageIdx
            )
            all.addAll(sentences)
            nextIndex += sentences.size
        }
        return all
    }

    private fun emitSentenceIfValid(
        source: String,
        rawStart: Int,
        rawEnd: Int,
        urlRanges: List<IntRange>,
        index: Int,
        blockIndex: Int,
        pdfPageIndex: Int?
    ): TtsSentence? {
        var start = rawStart
        var end = rawEnd
        while (start < end && source[start].isWhitespace()) start++
        while (end > start && source[end - 1].isWhitespace()) end--
        if (start >= end) return null

        val rawSlice = source.substring(start, end)
        val withoutUrls = stripUrls(rawSlice, start, urlRanges)
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (withoutUrls.isBlank()) return null

        // Skip fragments consisting solely of punctuation/symbols with no speakable characters.
        if (withoutUrls.none { it.isLetterOrDigit() }) return null

        return TtsSentence(
            index = index,
            text = withoutUrls,
            blockIndex = blockIndex,
            startCharInBlock = start,
            endCharInBlock = end,
            pdfPageIndex = pdfPageIndex
        )
    }

    private fun stripUrls(slice: String, sliceStartOffset: Int, urlRanges: List<IntRange>): String {
        if (urlRanges.isEmpty()) return slice
        val sb = StringBuilder(slice.length)
        var cursor = 0
        val sliceEndOffset = sliceStartOffset + slice.length
        for (range in urlRanges) {
            if (range.last < sliceStartOffset || range.first >= sliceEndOffset) continue
            val relStart = (range.first - sliceStartOffset).coerceIn(0, slice.length)
            val relEnd = (range.last + 1 - sliceStartOffset).coerceIn(0, slice.length)
            if (relStart > cursor) {
                sb.append(slice, cursor, relStart)
            }
            if (relEnd > cursor) {
                cursor = relEnd
            }
        }
        if (cursor < slice.length) {
            sb.append(slice, cursor, slice.length)
        }
        return sb.toString()
    }

    private fun isInsideRange(index: Int, ranges: List<IntRange>): Boolean =
        ranges.any { index in it }

    private fun skipWhitespace(text: String, start: Int): Int {
        var i = start
        while (i < text.length && text[i].isWhitespace()) i++
        return i
    }

    private fun advanceClosingPunctuation(text: String, start: Int): Int {
        var i = start
        while (i < text.length && text[i] in CLOSING_PUNCTUATION) i++
        return i
    }

    private fun isBoundaryAfterPunctuation(text: String, indexAfterPunct: Int): Boolean {
        if (indexAfterPunct >= text.length) return true
        return text[indexAfterPunct].isWhitespace()
    }

    private fun isPartOfEllipsis(text: String, dotIndex: Int): Boolean {
        val prevDot = dotIndex > 0 && text[dotIndex - 1] == '.'
        val nextDot = dotIndex + 1 < text.length && text[dotIndex + 1] == '.'
        return prevDot || nextDot
    }

    private fun isDecimalPoint(text: String, dotIndex: Int): Boolean {
        if (dotIndex <= 0 || dotIndex + 1 >= text.length) return false
        return text[dotIndex - 1].isDigit() && text[dotIndex + 1].isDigit()
    }

    private fun isAbbreviationPeriod(text: String, dotIndex: Int): Boolean {
        val lowerCandidateEnd = dotIndex + 1
        for (abbrev in MULTI_DOT_ABBREVIATIONS) {
            val start = lowerCandidateEnd - abbrev.length
            if (start >= 0 && text.substring(start, lowerCandidateEnd).equals(abbrev, ignoreCase = true)) {
                if (start == 0 || !text[start - 1].isLetter()) {
                    return true
                }
            }
        }

        // Check if dot is inside a multi-dot acronym pattern like "U.S." (even before the final dot)
        if (dotIndex + 2 < text.length && text[dotIndex + 1].isLetter() && text[dotIndex + 2] == '.') {
            val prev = if (dotIndex > 0) text[dotIndex - 1] else ' '
            if (prev.isLetter() && (dotIndex == 1 || !text[dotIndex - 2].isLetter())) {
                return true
            }
        }

        var tokenStart = dotIndex - 1
        while (tokenStart >= 0 && text[tokenStart].isLetter()) {
            tokenStart--
        }
        tokenStart++
        if (tokenStart >= dotIndex) return false

        val token = text.substring(tokenStart, dotIndex).lowercase()
        if (token in SINGLE_TOKEN_ABBREVIATIONS) return true

        // Single uppercase initial like "J." in "J. K. Rowling"
        if (token.length == 1 && text[tokenStart].isUpperCase()) {
            val beforeInitial = if (tokenStart > 0) text[tokenStart - 1] else ' '
            if (!beforeInitial.isLetter()) {
                val afterDot = skipWhitespace(text, dotIndex + 1)
                if (afterDot < text.length && text[afterDot].isUpperCase()) {
                    return true
                }
            }
        }

        return false
    }
}
