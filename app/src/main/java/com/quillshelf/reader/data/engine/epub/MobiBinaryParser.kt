package com.quillshelf.reader.data.engine.epub

import com.quillshelf.reader.data.engine.common.HtmlToBlocksConverter
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.Document
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.domain.model.document.DocumentChapter
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset

/**
 * Lightweight PalmDOC / MOBI binary parser used as a fallback when Readium's EPUB parser
 * does not support legacy .mobi files.
 */
object MobiBinaryParser {

    private const val MAX_MOBI_OUTPUT_BYTES = 32 * 1024 * 1024

    fun parse(
        bookId: Long,
        fallbackTitle: String,
        fallbackAuthor: String?,
        bytes: ByteArray
    ): Document {
        require(bytes.size >= 86) { "Invalid MOBI file: header too short" }

        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val recordCount = buffer.getShort(76).toInt() and 0xFFFF
        require(recordCount >= 2 && bytes.size.toLong() >= 78L + recordCount.toLong() * 8L) {
            "Invalid MOBI PalmDB record table"
        }

        val recordOffsets = LongArray(recordCount) { idx ->
            val offset = buffer.getInt(78 + idx * 8).toLong()
            require(offset in 0L..bytes.size.toLong()) { "Invalid MOBI record offset" }
            offset
        }

        fun recordSlice(index: Int): ByteArray {
            val start = recordOffsets[index]
            val end = if (index + 1 < recordCount) {
                recordOffsets[index + 1]
            } else {
                bytes.size.toLong()
            }
            require(end >= start && end <= bytes.size.toLong()) { "Invalid MOBI record range" }
            return bytes.copyOfRange(start.toInt(), end.toInt())
        }

        val headerRecord = recordSlice(0)
        require(headerRecord.size >= 16) { "Invalid PalmDOC header record" }
        val hdrBuf = ByteBuffer.wrap(headerRecord).order(ByteOrder.BIG_ENDIAN)

        val compression = hdrBuf.getShort(0).toInt() and 0xFFFF
        val encryptionType = hdrBuf.getShort(12).toInt() and 0xFFFF
        if (encryptionType != 0) {
            error("This MOBI file is DRM-protected and cannot be opened.")
        }
        if (compression == 17480) {
            error("Unsupported MOBI compression (HUFF/CDIC). Please convert this book to EPUB.")
        }
        val textRecordCount = (hdrBuf.getShort(8).toInt() and 0xFFFF)
            .coerceAtMost(recordCount - 1)

        var encoding = Charsets.UTF_8
        var title = fallbackTitle
        var author = fallbackAuthor
        var extraDataFlags = 0

        // Check MOBI header magic at offset 16
        if (headerRecord.size >= 132 &&
            headerRecord[16] == 'M'.code.toByte() &&
            headerRecord[17] == 'O'.code.toByte() &&
            headerRecord[18] == 'B'.code.toByte() &&
            headerRecord[19] == 'I'.code.toByte()
        ) {
            val headerLenLong = headerRecord.size.toLong()
            val textEncodingCode = hdrBuf.getInt(28)
            encoding = if (textEncodingCode == 1252) Charset.forName("windows-1252") else Charsets.UTF_8
            val mobiHeaderLen = hdrBuf.getInt(20).toLong()
            if (mobiHeaderLen >= 228L && headerRecord.size >= 244) {
                extraDataFlags = hdrBuf.getShort(242).toInt() and 0xFFFF
            }
            val fullNameOffset = hdrBuf.getInt(84).toLong()
            val fullNameLen = hdrBuf.getInt(88).toLong()
            if (fullNameOffset >= 0L && fullNameLen > 0L &&
                fullNameOffset + fullNameLen <= headerLenLong
            ) {
                val parsedTitle = String(
                    headerRecord,
                    fullNameOffset.toInt(),
                    fullNameLen.toInt(),
                    encoding
                ).trim()
                if (parsedTitle.isNotEmpty()) title = parsedTitle
            }

            // EXTH header for author (record type 100)
            val exthFlags = hdrBuf.getInt(128)
            val exthStart = 16L + mobiHeaderLen
            if ((exthFlags and 0x40) != 0 &&
                mobiHeaderLen >= 0L &&
                exthStart >= 0L &&
                exthStart + 12L <= headerLenLong &&
                headerRecord[exthStart.toInt()] == 'E'.code.toByte() &&
                headerRecord[exthStart.toInt() + 1] == 'X'.code.toByte() &&
                headerRecord[exthStart.toInt() + 2] == 'T'.code.toByte() &&
                headerRecord[exthStart.toInt() + 3] == 'H'.code.toByte()
            ) {
                val exthCount = hdrBuf.getInt(exthStart.toInt() + 8)
                var pos = exthStart + 12L
                for (i in 0 until exthCount) {
                    if (pos < 0L || pos + 8L > headerLenLong) break
                    val posInt = pos.toInt()
                    val recType = hdrBuf.getInt(posInt)
                    val recLen = hdrBuf.getInt(posInt + 4).toLong()
                    if (recLen < 8L || pos + recLen > headerLenLong) break
                    if (recType == 100) {
                        val parsedAuthor = String(
                            headerRecord,
                            posInt + 8,
                            (recLen - 8L).toInt(),
                            encoding
                        ).trim()
                        if (parsedAuthor.isNotEmpty()) author = parsedAuthor
                    }
                    pos += recLen
                }
            }
        }

        val textOut = ByteArrayOutputStream(64 * 1024)
        var totalOutputBytes = 0
        for (i in 1..textRecordCount) {
            val rawRec = recordSlice(i)
            val rec = stripExtraData(rawRec, extraDataFlags)
            if (rec.isEmpty()) continue
            val remaining = MAX_MOBI_OUTPUT_BYTES - totalOutputBytes
            if (remaining <= 0) {
                error("MOBI decompressed content exceeds maximum allowed size ($MAX_MOBI_OUTPUT_BYTES bytes)")
            }
            val chunk = when (compression) {
                1 -> {
                    if (rec.size > remaining) {
                        error("MOBI content exceeds maximum allowed size ($MAX_MOBI_OUTPUT_BYTES bytes)")
                    }
                    rec
                }
                2 -> decompressPalmDoc(rec, remaining)
                else -> error("Unsupported MOBI compression code ($compression).")
            }
            totalOutputBytes += chunk.size
            textOut.write(chunk)
        }

        val rawContent = textOut.toByteArray().toString(encoding)
        val sections = rawContent.split(Regex("<mbp:pagebreak\\s*/?>", RegexOption.IGNORE_CASE))
        val chapters = mutableListOf<DocumentChapter>()
        var currentOffset = 0L

        for ((index, section) in sections.withIndex()) {
            val blocks = HtmlToBlocksConverter.convert(section, initialOffset = currentOffset)
            if (blocks.isEmpty()) continue
            val heading = blocks.firstOrNull {
                it.type == BlockType.HEADING_1 || it.type == BlockType.HEADING_2
            }?.text?.take(100) ?: "Section ${chapters.size + 1}"

            val startOffset = blocks.first().startOffset
            val lastBlock = blocks.last()
            val endOffset = lastBlock.startOffset + lastBlock.text.length
            chapters.add(
                DocumentChapter(
                    title = heading,
                    orderIndex = chapters.size,
                    startOffset = startOffset,
                    endOffset = endOffset,
                    blocks = blocks
                )
            )
            currentOffset = endOffset + 2L
        }

        if (chapters.isEmpty()) {
            val fallbackBlocks = HtmlToBlocksConverter.convert(rawContent)
            val total = fallbackBlocks.lastOrNull()?.let { it.startOffset + it.text.length } ?: 0L
            chapters.add(
                DocumentChapter(
                    title = title,
                    orderIndex = 0,
                    startOffset = 0L,
                    endOffset = total,
                    blocks = fallbackBlocks
                )
            )
        }

        val totalChars = chapters.last().endOffset
        return Document(
            bookId = bookId,
            title = title,
            author = author,
            format = BookFormat.MOBI,
            chapters = chapters,
            totalCharacterCount = totalChars,
            hasChapterStructure = chapters.size > 1
        )
    }

    private fun stripExtraData(record: ByteArray, extraDataFlags: Int): ByteArray {
        if (extraDataFlags == 0 || record.isEmpty()) return record
        var end = record.size
        // Bits 15 down to 1 indicate variable-length backward-encoded trailing sections
        for (bit in 15 downTo 1) {
            if (end <= 0) break
            if ((extraDataFlags and (1 shl bit)) != 0) {
                var size = 0
                var shift = 0
                var pos = end - 1
                while (pos >= 0 && shift < 28) {
                    val b = record[pos--].toInt() and 0xFF
                    size = size or ((b and 0x7F) shl shift)
                    shift += 7
                    if ((b and 0x80) != 0) break
                }
                end = (end - size).coerceAtLeast(0)
            }
        }
        // Bit 0 indicates multibyte UTF-8 overlap count stored in final byte
        if ((extraDataFlags and 1) != 0 && end > 0) {
            val overlap = (record[end - 1].toInt() and 0x03) + 1
            end = (end - overlap).coerceAtLeast(0)
        }
        return if (end == record.size) record else record.copyOfRange(0, end)
    }

    private fun decompressPalmDoc(data: ByteArray, maxOutputBytes: Int): ByteArray {
        val initialCap = (data.size.toLong() * 2L).coerceIn(64L, maxOutputBytes.toLong()).toInt()
        var out = ByteArray(initialCap)
        var outSize = 0

        fun ensureCapacity(additional: Int) {
            val needed = outSize.toLong() + additional.toLong()
            if (needed > maxOutputBytes.toLong()) {
                error("MOBI decompressed content exceeds maximum allowed size ($MAX_MOBI_OUTPUT_BYTES bytes)")
            }
            if (needed > out.size.toLong()) {
                val doubled = out.size.toLong() * 2L
                val newSize = maxOf(doubled, needed).coerceAtMost(maxOutputBytes.toLong()).toInt()
                out = out.copyOf(newSize)
            }
        }

        fun writeByte(b: Int) {
            ensureCapacity(1)
            out[outSize++] = b.toByte()
        }

        var i = 0
        while (i < data.size) {
            val c = data[i++].toInt() and 0xFF
            when {
                c == 0 -> writeByte(0)
                c in 1..8 -> {
                    val count = c.coerceAtMost(data.size - i)
                    ensureCapacity(count)
                    System.arraycopy(data, i, out, outSize, count)
                    outSize += count
                    i += count
                }
                c in 0x09..0x7F -> writeByte(c)
                c in 0x80..0xBF -> {
                    if (i >= data.size) break
                    val next = data[i++].toInt() and 0xFF
                    val combined = (c shl 8) or next
                    val distance = (combined shr 3) and 0x07FF
                    val length = (combined and 0x0007) + 3
                    if (distance > 0 && outSize >= distance) {
                        ensureCapacity(length)
                        for (k in 0 until length) {
                            val srcIdx = outSize - distance
                            if (srcIdx < 0) break
                            out[outSize++] = out[srcIdx]
                        }
                    }
                }
                else -> {
                    // 0xC0..0xFF: space followed by (c xor 0x80)
                    writeByte(' '.code)
                    writeByte(c xor 0x80)
                }
            }
        }
        return if (outSize == out.size) out else out.copyOf(outSize)
    }
}
