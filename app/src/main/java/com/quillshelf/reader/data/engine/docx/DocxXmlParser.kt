package com.quillshelf.reader.data.engine.docx

import com.quillshelf.reader.data.engine.common.ChapterDetectionHeuristic
import com.quillshelf.reader.data.engine.common.ReflowEngine
import com.quillshelf.reader.data.engine.common.StyledTextRun
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.document.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipInputStream

object DocxXmlParser {

    private const val WORD_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private const val MAX_ENTRY_BYTES = 10L * 1024L * 1024L
    private const val MAX_TOTAL_BYTES = 50L * 1024L * 1024L

    private data class StyleInfo(
        val headingLevel: Int? = null,
        val fontSizePt: Float? = null,
        val isBold: Boolean = false
    )

    fun parse(
        bookId: Long,
        title: String,
        author: String?,
        inputStream: InputStream
    ): Document {
        var documentXmlBytes: ByteArray? = null
        var stylesXmlBytes: ByteArray? = null
        var numberingXmlBytes: ByteArray? = null

        var totalBytesRead = 0L
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val normalizedName = entry.name.replace('\\', '/').lowercase(Locale.ROOT)
                when (normalizedName) {
                    "word/document.xml" -> {
                        val bytes = readZipEntryBounded(zip, totalBytesRead)
                        totalBytesRead += bytes.size
                        documentXmlBytes = bytes
                    }
                    "word/styles.xml" -> {
                        val bytes = readZipEntryBounded(zip, totalBytesRead)
                        totalBytesRead += bytes.size
                        stylesXmlBytes = bytes
                    }
                    "word/numbering.xml" -> {
                        val bytes = readZipEntryBounded(zip, totalBytesRead)
                        totalBytesRead += bytes.size
                        numberingXmlBytes = bytes
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val docBytes = documentXmlBytes
            ?: error("Invalid DOCX archive: word/document.xml not found")

        val styleMap = stylesXmlBytes?.let { parseStyles(it) } ?: emptyMap()
        val numberingMap = numberingXmlBytes?.let { parseNumbering(it) } ?: emptyMap()
        val runs = parseDocumentXml(docBytes, styleMap, numberingMap)
        val reflowed = ReflowEngine.reflow(runs, preserveLineBreaks = true)
        val bodyFontSize = ReflowEngine.computeBodyFontSize(runs)
        val totalChars = reflowed.lastOrNull()?.let { it.block.startOffset + it.block.text.length } ?: 0L
        val (chapters, hasStructure) = runCatching {
            ChapterDetectionHeuristic.detectChapters(
                blocks = reflowed,
                bodyFontSize = bodyFontSize,
                fallbackTitle = title
            ) to true
        }.getOrElse {
            listOf(
                com.quillshelf.reader.domain.model.document.DocumentChapter(
                    title = title,
                    orderIndex = 0,
                    startOffset = 0L,
                    endOffset = totalChars,
                    blocks = reflowed.map { it.block }
                )
            ) to false
        }

        return Document(
            bookId = bookId,
            title = title,
            author = author,
            format = BookFormat.DOCX,
            chapters = chapters,
            totalCharacterCount = totalChars,
            hasChapterStructure = hasStructure
        )
    }

    private fun parseStyles(bytes: ByteArray): Map<String, StyleInfo> {
        val doc = newXmlBuilder().parse(ByteArrayInputStream(bytes))
        val result = mutableMapOf<String, StyleInfo>()
        val styleNodes = doc.getElementsByTagNameNS("*", "style")
        for (i in 0 until styleNodes.length) {
            val el = styleNodes.item(i) as? Element ?: continue
            val styleId = el.getWordAttr("styleId") ?: continue
            val nameEl = el.firstChildElement("name")
            val styleName = nameEl?.getWordAttr("val").orEmpty()

            val headingLevel = resolveHeadingLevel(styleId, styleName)
            val rPr = el.firstChildElement("rPr")
            val szHalfPts = rPr?.firstChildElement("sz")?.getWordAttr("val")?.toFloatOrNull()
            val fontSize = szHalfPts?.div(2f)
            val isBold = rPr?.firstChildElement("b")?.let { isToggleEnabled(it) } ?: false

            result[styleId] = StyleInfo(
                headingLevel = headingLevel,
                fontSizePt = fontSize,
                isBold = isBold
            )
        }
        return result
    }

    private fun parseNumbering(bytes: ByteArray): Map<String, Map<Int, Boolean>> {
        val doc = newXmlBuilder().parse(ByteArrayInputStream(bytes))
        val abstractFormats = mutableMapOf<String, Map<Int, Boolean>>()
        val abstractNodes = doc.getElementsByTagNameNS("*", "abstractNum")
        for (i in 0 until abstractNodes.length) {
            val el = abstractNodes.item(i) as? Element ?: continue
            val abstractId = el.getWordAttr("abstractNumId") ?: continue
            val levelMap = mutableMapOf<Int, Boolean>()
            val lvlNodes = el.childNodes
            for (j in 0 until lvlNodes.length) {
                val lvlEl = lvlNodes.item(j) as? Element ?: continue
                if (lvlEl.localNameOrTag() != "lvl") continue
                val ilvl = lvlEl.getWordAttr("ilvl")?.toIntOrNull() ?: continue
                val numFmt = lvlEl.firstChildElement("numFmt")?.getWordAttr("val")?.lowercase().orEmpty()
                levelMap[ilvl] = numFmt != "bullet" && numFmt != "none" && numFmt.isNotEmpty()
            }
            abstractFormats[abstractId] = levelMap
        }

        val numIdToFormats = mutableMapOf<String, Map<Int, Boolean>>()
        val numNodes = doc.getElementsByTagNameNS("*", "num")
        for (i in 0 until numNodes.length) {
            val el = numNodes.item(i) as? Element ?: continue
            val numId = el.getWordAttr("numId") ?: continue
            val abstractId = el.firstChildElement("abstractNumId")?.getWordAttr("val") ?: continue
            abstractFormats[abstractId]?.let { numIdToFormats[numId] = it }
        }
        return numIdToFormats
    }

    private fun parseDocumentXml(
        bytes: ByteArray,
        styleMap: Map<String, StyleInfo>,
        numberingMap: Map<String, Map<Int, Boolean>>
    ): List<StyledTextRun> {
        val doc = newXmlBuilder().parse(ByteArrayInputStream(bytes))
        val body = doc.getElementsByTagNameNS("*", "body").item(0) as? Element ?: return emptyList()

        val runs = mutableListOf<StyledTextRun>()
        val listCounters = mutableMapOf<String, Int>()
        extractBodyContainer(body, styleMap, numberingMap, listCounters, runs)
        return runs
    }

    private fun extractBodyContainer(
        container: Element,
        styleMap: Map<String, StyleInfo>,
        numberingMap: Map<String, Map<Int, Boolean>>,
        listCounters: MutableMap<String, Int>,
        outRuns: MutableList<StyledTextRun>
    ) {
        val children = container.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val el = node as Element
            when (el.localNameOrTag()) {
                "p" -> extractParagraph(el, styleMap, numberingMap, listCounters, outRuns)
                "tbl" -> extractTable(el, styleMap, numberingMap, listCounters, outRuns)
                "sdt", "sdtContent", "ins", "customXml" -> {
                    extractBodyContainer(el, styleMap, numberingMap, listCounters, outRuns)
                }
            }
        }
    }

    private fun extractTable(
        tblEl: Element,
        styleMap: Map<String, StyleInfo>,
        numberingMap: Map<String, Map<Int, Boolean>>,
        listCounters: MutableMap<String, Int>,
        outRuns: MutableList<StyledTextRun>
    ) {
        val rows = tblEl.childNodes
        val tableRows = mutableListOf<List<String>>()
        for (r in 0 until rows.length) {
            val rowEl = rows.item(r) as? Element ?: continue
            if (rowEl.localNameOrTag() != "tr") continue
            val cells = rowEl.childNodes
            val rowCellsText = mutableListOf<String>()
            for (c in 0 until cells.length) {
                val cellEl = cells.item(c) as? Element ?: continue
                if (cellEl.localNameOrTag() != "tc") continue
                val cellRuns = mutableListOf<StyledTextRun>()
                extractBodyContainer(cellEl, styleMap, numberingMap, mutableMapOf(), cellRuns)
                val trimmed = cellRuns.dropLastWhile { it.isParagraphBreak }
                val cellText = buildString {
                    trimmed.forEach { run ->
                        if (run.isParagraphBreak) {
                            if (isNotEmpty() && last() != '\n') append('\n')
                        } else {
                            append(run.text)
                        }
                    }
                }.trim()
                rowCellsText.add(cellText)
            }
            if (rowCellsText.any { it.isNotEmpty() }) {
                tableRows.add(rowCellsText)
            }
        }
        if (tableRows.isNotEmpty()) {
            val summaryText = tableRows.joinToString("\n") { row ->
                row.filter { it.isNotEmpty() }.joinToString(" | ")
            }
            outRuns.add(
                StyledTextRun(
                    text = summaryText,
                    tableRows = tableRows
                )
            )
            outRuns.add(StyledTextRun(text = "", isParagraphBreak = true))
        }
    }

    private fun extractParagraph(
        pEl: Element,
        styleMap: Map<String, StyleInfo>,
        numberingMap: Map<String, Map<Int, Boolean>>,
        listCounters: MutableMap<String, Int>,
        outRuns: MutableList<StyledTextRun>
    ) {
        val pPr = pEl.firstChildElement("pPr")
        val styleId = pPr?.firstChildElement("pStyle")?.getWordAttr("val")
        val styleInfo = styleId?.let { styleMap[it] }
        val headingLevel = styleInfo?.headingLevel ?: styleId?.let { resolveHeadingLevel(it, it) }
        val isHeading = headingLevel != null
        val numPr = pPr?.firstChildElement("numPr")
        val listPrefix = if (numPr != null && !isHeading) {
            val numId = numPr.firstChildElement("numId")?.getWordAttr("val") ?: "0"
            if (numId == "0") {
                null
            } else {
                val ilvl = numPr.firstChildElement("ilvl")?.getWordAttr("val")?.toIntOrNull() ?: 0
                val indent = "  ".repeat(ilvl.coerceIn(0, 4))
                val isOrdered = numberingMap[numId]?.get(ilvl) == true
                if (isOrdered) {
                    val counterKey = "$numId:$ilvl"
                    val nextNum = (listCounters[counterKey] ?: 0) + 1
                    listCounters[counterKey] = nextNum
                    listCounters.keys.filter { it.startsWith("$numId:") && (it.substringAfter(':').toIntOrNull() ?: 0) > ilvl }
                        .forEach { listCounters.remove(it) }
                    "$indent$nextNum. "
                } else {
                    "$indent• "
                }
            }
        } else {
            null
        }

        val paragraphStartIdx = outRuns.size
        var paragraphHadText = false
        fun walkParagraphChildren(parent: Element) {
            val childNodes = parent.childNodes
            for (i in 0 until childNodes.length) {
                val child = childNodes.item(i) as? Element ?: continue
                when (child.localNameOrTag()) {
                    "r" -> {
                        val rPr = child.firstChildElement("rPr")
                        val isBold = rPr?.firstChildElement("b")?.let { isToggleEnabled(it) }
                            ?: (styleInfo?.isBold == true)
                        val isItalic = rPr?.firstChildElement("i")?.let { isToggleEnabled(it) } ?: false
                        val szHalfPts = rPr?.firstChildElement("sz")?.getWordAttr("val")?.toFloatOrNull()
                        val fontSize = szHalfPts?.div(2f) ?: styleInfo?.fontSizePt ?: 12f

                        val text = extractRunText(child)
                        if (text.isNotEmpty()) {
                            paragraphHadText = true
                            outRuns.add(
                                StyledTextRun(
                                    text = text,
                                    fontSize = fontSize,
                                    isBold = isBold,
                                    isItalic = isItalic,
                                    isHeadingStyle = isHeading,
                                    headingLevel = headingLevel
                                )
                            )
                        }
                    }
                    "hyperlink", "sdt", "sdtContent", "ins", "smartTag", "fldSimple" -> {
                        walkParagraphChildren(child)
                    }
                }
            }
        }
        walkParagraphChildren(pEl)

        if (paragraphHadText) {
            if (listPrefix != null) {
                val firstFontSize = outRuns.getOrNull(paragraphStartIdx)?.fontSize ?: styleInfo?.fontSizePt ?: 12f
                outRuns.add(
                    paragraphStartIdx,
                    StyledTextRun(
                        text = listPrefix,
                        fontSize = firstFontSize
                    )
                )
            }
            outRuns.add(StyledTextRun(text = "", isParagraphBreak = true))
        }
    }

    private fun extractRunText(runEl: Element): String {
        val sb = StringBuilder()
        val children = runEl.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i) as? Element ?: continue
            when (child.localNameOrTag()) {
                "t" -> sb.append(child.textContent)
                "tab" -> sb.append('\t')
                "br", "cr" -> sb.append('\n')
            }
        }
        return sb.toString().filter { ch ->
            ch == '\n' || ch == '\t' || !ch.isISOControl()
        }
    }

    private fun resolveHeadingLevel(styleId: String, styleName: String): Int? {
        val candidate = "$styleId $styleName".lowercase()
        return when {
            candidate.contains("subtitle") -> 2
            candidate.contains("heading 1") || candidate.contains("heading1") || candidate.contains("title") -> 1
            candidate.contains("heading 2") || candidate.contains("heading2") -> 2
            candidate.contains("heading 3") || candidate.contains("heading3") -> 3
            else -> null
        }
    }

    private fun isToggleEnabled(el: Element): Boolean {
        val value = el.getWordAttr("val") ?: return true
        return value != "0" && !value.equals("false", ignoreCase = true)
    }

    private fun Element.firstChildElement(localName: String): Element? {
        val children = childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType == Node.ELEMENT_NODE) {
                val el = child as Element
                if (el.localNameOrTag() == localName) return el
            }
        }
        return null
    }

    private fun Element.getWordAttr(name: String): String? {
        val nsAttr = getAttributeNS(WORD_NS, name)
        if (nsAttr.isNotEmpty()) return nsAttr
        val prefixed = getAttribute("w:$name")
        if (prefixed.isNotEmpty()) return prefixed
        val plain = getAttribute(name)
        return plain.ifEmpty { null }
    }

    private fun Element.localNameOrTag(): String {
        return localName ?: tagName.substringAfter(':')
    }

    private fun readZipEntryBounded(zip: ZipInputStream, currentTotalBytes: Long): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var entryBytes = 0L
        while (true) {
            val read = zip.read(buffer)
            if (read == -1) break
            entryBytes += read
            if (entryBytes > MAX_ENTRY_BYTES) {
                throw IllegalStateException("DOCX XML entry exceeds maximum allowed size ($MAX_ENTRY_BYTES bytes)")
            }
            if (currentTotalBytes + entryBytes > MAX_TOTAL_BYTES) {
                throw IllegalStateException("DOCX extracted XML exceeds maximum allowed total size ($MAX_TOTAL_BYTES bytes)")
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }
}
