package com.quillshelf.reader.data.engine.docx

import com.quillshelf.reader.data.engine.common.ChapterDetectionHeuristic
import com.quillshelf.reader.data.engine.common.ReflowEngine
import com.quillshelf.reader.data.engine.common.StyledTextRun
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.document.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

object DocxXmlParser {

    private const val WORD_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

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

        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                when (entry.name) {
                    "word/document.xml" -> documentXmlBytes = zip.readBytes()
                    "word/styles.xml" -> stylesXmlBytes = zip.readBytes()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val docBytes = documentXmlBytes
            ?: error("Invalid DOCX archive: word/document.xml not found")

        val styleMap = stylesXmlBytes?.let { parseStyles(it) } ?: emptyMap()
        val runs = parseDocumentXml(docBytes, styleMap)
        val reflowed = ReflowEngine.reflow(runs)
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

    private fun parseDocumentXml(
        bytes: ByteArray,
        styleMap: Map<String, StyleInfo>
    ): List<StyledTextRun> {
        val doc = newXmlBuilder().parse(ByteArrayInputStream(bytes))
        val body = doc.getElementsByTagNameNS("*", "body").item(0) as? Element ?: return emptyList()

        val runs = mutableListOf<StyledTextRun>()
        extractBodyContainer(body, styleMap, runs)
        return runs
    }

    private fun extractBodyContainer(
        container: Element,
        styleMap: Map<String, StyleInfo>,
        outRuns: MutableList<StyledTextRun>
    ) {
        val children = container.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val el = node as Element
            when (el.localNameOrTag()) {
                "p" -> extractParagraph(el, styleMap, outRuns)
                "tbl" -> extractTable(el, styleMap, outRuns)
                "sdt", "sdtContent", "ins", "customXml" -> extractBodyContainer(el, styleMap, outRuns)
            }
        }
    }

    private fun extractTable(
        tblEl: Element,
        styleMap: Map<String, StyleInfo>,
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
                extractBodyContainer(cellEl, styleMap, cellRuns)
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
        outRuns: MutableList<StyledTextRun>
    ) {
        val pPr = pEl.firstChildElement("pPr")
        val styleId = pPr?.firstChildElement("pStyle")?.getWordAttr("val")
        val styleInfo = styleId?.let { styleMap[it] }
        val headingLevel = styleInfo?.headingLevel ?: styleId?.let { resolveHeadingLevel(it, it) }
        val isHeading = headingLevel != null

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
            candidate.contains("heading 1") || candidate.contains("heading1") || candidate.contains("title") -> 1
            candidate.contains("heading 2") || candidate.contains("heading2") || candidate.contains("subtitle") -> 2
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

    private fun newXmlBuilder() = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
    }.newDocumentBuilder()
}
