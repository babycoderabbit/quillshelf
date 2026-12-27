package com.quillshelf.reader.data.engine.docx

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

object DocxHtmlRenderer {

    private const val WORD_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private const val REL_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val MAX_CACHED_DOCS = 8
    internal const val MAX_ZIP_ENTRY_BYTES = 10L * 1024L * 1024L // 10 MB per ZIP entry
    internal const val MAX_ZIP_TOTAL_BYTES = 50L * 1024L * 1024L // 50 MB cumulative per DOCX
    private val cacheLock = Any()

    private val HEX_COLOR_REGEX = Regex("^[0-9A-Fa-f]{6}$")
    private val HEX_COLOR_3_REGEX = Regex("^[0-9A-Fa-f]{3}$")

    private val WORD_HIGHLIGHT_COLORS: Map<String, String> = mapOf(
        "yellow" to "#FFFF00",
        "green" to "#00FF00",
        "cyan" to "#00FFFF",
        "magenta" to "#FF00FF",
        "blue" to "#0000FF",
        "red" to "#FF0000",
        "darkblue" to "#000080",
        "darkcyan" to "#008080",
        "darkgreen" to "#008000",
        "darkmagenta" to "#800080",
        "darkred" to "#800000",
        "darkyellow" to "#808000",
        "darkgray" to "#808080",
        "lightgray" to "#C0C0C0",
        "black" to "#000000",
        "white" to "#FFFFFF"
    )

    private data class BorderDef(
        val style: String = "solid",
        val widthPt: Float = 0.75f,
        val colorHex: String = "#999999",
        val cssWidth: String? = null
    ) {
        val isNone: Boolean get() = style == "none"
        fun toCss(): String = if (isNone) "none" else "${cssWidth ?: formatPt(widthPt)} $style $colorHex"
    }

    private data class RunProps(
        val colorHex: String? = null,
        val highlightHex: String? = null,
        val shadingHex: String? = null,
        val fontFamily: String? = null,
        val fontSizePt: Float? = null,
        val bold: Boolean? = null,
        val italic: Boolean? = null,
        val underline: Boolean? = null,
        val strike: Boolean? = null,
        val vertAlign: String? = null
    ) {
        fun mergeOver(base: RunProps): RunProps = RunProps(
            colorHex = colorHex ?: base.colorHex,
            highlightHex = highlightHex ?: base.highlightHex,
            shadingHex = shadingHex ?: base.shadingHex,
            fontFamily = fontFamily ?: base.fontFamily,
            fontSizePt = fontSizePt ?: base.fontSizePt,
            bold = bold ?: base.bold,
            italic = italic ?: base.italic,
            underline = underline ?: base.underline,
            strike = strike ?: base.strike,
            vertAlign = vertAlign ?: base.vertAlign
        )
    }

    private data class ParaProps(
        val align: String? = null,
        val shadingHex: String? = null,
        val borderTop: BorderDef? = null,
        val borderBottom: BorderDef? = null,
        val borderLeft: BorderDef? = null,
        val borderRight: BorderDef? = null,
        val marginLeftPt: Float? = null,
        val marginRightPt: Float? = null,
        val textIndentPt: Float? = null,
        val spaceBeforePt: Float? = null,
        val spaceAfterPt: Float? = null,
        val lineHeightCss: String? = null,
        val pageBreakBefore: Boolean? = null,
        val numId: String? = null,
        val ilvl: Int? = null
    ) {
        fun mergeOver(base: ParaProps): ParaProps = ParaProps(
            align = align ?: base.align,
            shadingHex = shadingHex ?: base.shadingHex,
            borderTop = borderTop ?: base.borderTop,
            borderBottom = borderBottom ?: base.borderBottom,
            borderLeft = borderLeft ?: base.borderLeft,
            borderRight = borderRight ?: base.borderRight,
            marginLeftPt = marginLeftPt ?: base.marginLeftPt,
            marginRightPt = marginRightPt ?: base.marginRightPt,
            textIndentPt = textIndentPt ?: base.textIndentPt,
            spaceBeforePt = spaceBeforePt ?: base.spaceBeforePt,
            spaceAfterPt = spaceAfterPt ?: base.spaceAfterPt,
            lineHeightCss = lineHeightCss ?: base.lineHeightCss,
            pageBreakBefore = pageBreakBefore ?: base.pageBreakBefore,
            numId = numId ?: base.numId,
            ilvl = ilvl ?: base.ilvl
        )
    }

    private data class StyleDef(
        val styleId: String,
        val type: String?,
        val name: String,
        val basedOn: String?,
        val pPr: ParaProps,
        val rPr: RunProps,
        val tblBorders: TableBorders = TableBorders(),
        val tblHeaderShadingHex: String? = null
    )

    private data class StylesBundle(
        val defaultRunProps: RunProps = RunProps(),
        val defaultParaProps: ParaProps = ParaProps(),
        val defaultParaStyleId: String? = null,
        val defaultTableStyleId: String? = null,
        val styles: Map<String, StyleDef> = emptyMap()
    )

    private data class NumberLevelDef(
        val numFmt: String,
        val lvlText: String?,
        val start: Int = 1
    )

    private data class RelTarget(
        val target: String,
        val isExternal: Boolean
    )

    private data class TableBorders(
        val top: BorderDef? = null,
        val bottom: BorderDef? = null,
        val left: BorderDef? = null,
        val right: BorderDef? = null,
        val insideH: BorderDef? = null,
        val insideV: BorderDef? = null
    ) {
        fun mergeOver(base: TableBorders): TableBorders = TableBorders(
            top = top ?: base.top,
            bottom = bottom ?: base.bottom,
            left = left ?: base.left,
            right = right ?: base.right,
            insideH = insideH ?: base.insideH,
            insideV = insideV ?: base.insideV
        )
    }

    private data class ResolvedTableStyle(
        val borders: TableBorders = TableBorders(),
        val headerShadingHex: String? = null
    )

    private val DEFAULT_GRID_BORDER = BorderDef(
        style = "solid",
        widthPt = 0.75f,
        colorHex = "#888",
        cssWidth = "1px"
    )

    private val DEFAULT_GRID_TABLE_BORDERS = TableBorders(
        top = DEFAULT_GRID_BORDER,
        bottom = DEFAULT_GRID_BORDER,
        left = DEFAULT_GRID_BORDER,
        right = DEFAULT_GRID_BORDER,
        insideH = DEFAULT_GRID_BORDER,
        insideV = DEFAULT_GRID_BORDER
    )

    private data class ParsedCell(
        val element: Element,
        val gridSpan: Int,
        val vMerge: String?,
        val shadingHex: String?,
        val borders: TableBorders,
        val vAlign: String?,
        val padTopPt: Float?,
        val padBottomPt: Float?,
        val padLeftPt: Float?,
        val padRightPt: Float?,
        var rowSpan: Int = 1,
        var skipped: Boolean = false
    )

    fun getCacheDir(baseCacheDir: File, filePath: String): File {
        synchronized(cacheLock) {
            val root = File(baseCacheDir, "docx_cache").apply { mkdirs() }
            pruneOldCacheDirs(root, MAX_CACHED_DOCS)
            val hash = sha256Short(filePath)
            val dir = File(root, hash).apply { mkdirs() }
            dir.setLastModified(System.currentTimeMillis())
            return dir
        }
    }

    private fun pruneOldCacheDirs(root: File, maxKeep: Int) {
        val dirs = root.listFiles()?.filter { it.isDirectory } ?: return
        if (dirs.size < maxKeep) return
        val sorted = dirs.sortedBy { it.lastModified() }
        val toRemove = (dirs.size - maxKeep + 1).coerceAtLeast(0)
        for (i in 0 until toRemove) {
            runCatching { sorted[i].deleteRecursively() }
        }
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun readBoundedBytes(input: InputStream, entryName: String, remainingTotal: Long): ByteArray {
        val out = ByteArrayOutputStream()
        copyBounded(input, out, entryName, remainingTotal)
        return out.toByteArray()
    }

    private fun copyBounded(
        input: InputStream,
        output: OutputStream,
        entryName: String,
        remainingTotal: Long
    ): Long {
        val buffer = ByteArray(8 * 1024)
        var entryBytes = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            entryBytes += read
            if (entryBytes > MAX_ZIP_ENTRY_BYTES) {
                error("DOCX entry '$entryName' exceeds maximum uncompressed size of ${MAX_ZIP_ENTRY_BYTES / (1024 * 1024)} MB")
            }
            if (entryBytes > remainingTotal) {
                error("DOCX archive exceeds maximum cumulative uncompressed size of ${MAX_ZIP_TOTAL_BYTES / (1024 * 1024)} MB")
            }
            output.write(buffer, 0, read)
        }
        return entryBytes
    }

    fun renderToHtml(inputStream: InputStream, mediaOutputDir: File): String {
        mediaOutputDir.mkdirs()
        // Purge stale extracted media and prewritten index when rewriting cache for same path
        mediaOutputDir.listFiles()?.forEach { existing ->
            if (existing.isFile && (existing.name.startsWith("media_") || existing.name == "index.html")) {
                runCatching { existing.delete() }
            }
        }
        val canonicalRoot = mediaOutputDir.canonicalPath
        val canonicalPrefix = if (canonicalRoot.endsWith(File.separator)) {
            canonicalRoot
        } else {
            canonicalRoot + File.separator
        }

        var documentXmlBytes: ByteArray? = null
        var stylesXmlBytes: ByteArray? = null
        var numberingXmlBytes: ByteArray? = null
        var relsXmlBytes: ByteArray? = null
        val extractedMedia = mutableMapOf<String, File>()
        var totalExtractedBytes = 0L

        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val rawName = entry.name.replace('\\', '/')
                if (!entry.isDirectory) {
                    val remaining = (MAX_ZIP_TOTAL_BYTES - totalExtractedBytes).coerceAtLeast(0L)
                    when {
                        rawName.equals("word/document.xml", ignoreCase = true) -> {
                            val bytes = readBoundedBytes(zip, rawName, remaining)
                            totalExtractedBytes += bytes.size
                            documentXmlBytes = bytes
                        }
                        rawName.equals("word/styles.xml", ignoreCase = true) -> {
                            val bytes = readBoundedBytes(zip, rawName, remaining)
                            totalExtractedBytes += bytes.size
                            stylesXmlBytes = bytes
                        }
                        rawName.equals("word/numbering.xml", ignoreCase = true) -> {
                            val bytes = readBoundedBytes(zip, rawName, remaining)
                            totalExtractedBytes += bytes.size
                            numberingXmlBytes = bytes
                        }
                        rawName.equals("word/_rels/document.xml.rels", ignoreCase = true) -> {
                            val bytes = readBoundedBytes(zip, rawName, remaining)
                            totalExtractedBytes += bytes.size
                            relsXmlBytes = bytes
                        }
                        rawName.startsWith("word/media/", ignoreCase = true) -> {
                            val safeName = sanitizeMediaFileName(rawName.substringAfterLast('/'))
                            if (safeName != null) {
                                val outFile = File(mediaOutputDir, safeName)
                                val canonicalOut = outFile.canonicalPath
                                if (canonicalOut.startsWith(canonicalPrefix)) {
                                    outFile.parentFile?.mkdirs()
                                    val written = outFile.outputStream().use { out ->
                                        copyBounded(zip, out, rawName, remaining)
                                    }
                                    totalExtractedBytes += written
                                    extractedMedia[rawName.lowercase()] = outFile
                                    val relPath = rawName.removePrefix("word/").lowercase()
                                    extractedMedia[relPath] = outFile
                                }
                            }
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val docBytes = documentXmlBytes
            ?: error("Invalid DOCX archive: word/document.xml not found")

        val stylesBundle = stylesXmlBytes?.let { parseStyles(it) } ?: StylesBundle()
        val numberingMap = numberingXmlBytes?.let { parseNumbering(it) } ?: emptyMap()
        val relsMap = relsXmlBytes?.let { parseRels(it) } ?: emptyMap()

        val doc = newXmlBuilder().parse(ByteArrayInputStream(docBytes))
        val docElement = doc.documentElement

        val backgroundEl = docElement.firstChildElement("background")
        val pageBgColor = normalizeHexColor(backgroundEl?.getWordAttr("color")) ?: "#FFFFFF"

        val bodyEl = docElement.firstChildElement("body")
            ?: (doc.getElementsByTagNameNS("*", "body").item(0) as? Element)
            ?: return wrapHtml("", pageBgColor, 54f, 54f, 54f, 54f)

        val sectPr = bodyEl.lastChildElement("sectPr")
        val pgMar = sectPr?.firstChildElement("pgMar")
        val padTopPt = twipsToPt(pgMar?.getWordAttr("top")) ?: 42f
        val padBottomPt = twipsToPt(pgMar?.getWordAttr("bottom")) ?: 42f
        val padLeftPt = twipsToPt(pgMar?.getWordAttr("left")) ?: 42f
        val padRightPt = twipsToPt(pgMar?.getWordAttr("right")) ?: 42f

        val ctx = RenderContext(
            styles = stylesBundle,
            numbering = numberingMap,
            rels = relsMap,
            media = extractedMedia,
            listCounters = mutableMapOf()
        )

        val bodyHtml = StringBuilder()
        renderContainer(bodyEl, ctx, bodyHtml, inTableCell = false)

        return wrapHtml(
            bodyHtml = bodyHtml.toString(),
            pageBgHex = pageBgColor,
            padTopPt = padTopPt.coerceIn(12f, 96f),
            padBottomPt = padBottomPt.coerceIn(12f, 96f),
            padLeftPt = padLeftPt.coerceIn(12f, 96f),
            padRightPt = padRightPt.coerceIn(12f, 96f)
        )
    }

    private class RenderContext(
        val styles: StylesBundle,
        val numbering: Map<String, Map<Int, NumberLevelDef>>,
        val rels: Map<String, RelTarget>,
        val media: Map<String, File>,
        val listCounters: MutableMap<String, Int>,
        val resolvedParaCache: MutableMap<String, ParaProps> = mutableMapOf(),
        val resolvedRunCache: MutableMap<String, RunProps> = mutableMapOf(),
        val resolvedTableCache: MutableMap<String, ResolvedTableStyle> = mutableMapOf()
    ) {
        fun resolveParaStyle(styleId: String?): ParaProps {
            val id = styleId ?: styles.defaultParaStyleId ?: return styles.defaultParaProps
            resolvedParaCache[id]?.let { return it }
            val result = resolveParaStyleChain(id, mutableSetOf())
            resolvedParaCache[id] = result
            return result
        }

        private fun resolveParaStyleChain(styleId: String, visited: MutableSet<String>): ParaProps {
            if (!visited.add(styleId)) return styles.defaultParaProps
            val def = styles.styles[styleId] ?: return styles.defaultParaProps
            val base = def.basedOn?.let { resolveParaStyleChain(it, visited) } ?: styles.defaultParaProps
            return def.pPr.mergeOver(base)
        }

        fun resolveRunStyleForPara(styleId: String?): RunProps {
            val id = styleId ?: styles.defaultParaStyleId ?: return styles.defaultRunProps
            val key = "p:$id"
            resolvedRunCache[key]?.let { return it }
            val result = resolveRunStyleChain(id, mutableSetOf())
            resolvedRunCache[key] = result
            return result
        }

        fun resolveCharStyle(styleId: String?, base: RunProps): RunProps {
            if (styleId == null) return base
            val key = "r:$styleId"
            val chain = resolvedRunCache[key] ?: resolveRunStyleChain(styleId, mutableSetOf()).also {
                resolvedRunCache[key] = it
            }
            return chain.mergeOver(base)
        }

        private fun resolveRunStyleChain(styleId: String, visited: MutableSet<String>): RunProps {
            if (!visited.add(styleId)) return styles.defaultRunProps
            val def = styles.styles[styleId] ?: return styles.defaultRunProps
            val base = def.basedOn?.let { resolveRunStyleChain(it, visited) } ?: styles.defaultRunProps
            return def.rPr.mergeOver(base)
        }

        fun resolveTableStyle(styleId: String?): ResolvedTableStyle {
            val id = styleId ?: styles.defaultTableStyleId ?: return ResolvedTableStyle()
            resolvedTableCache[id]?.let { return it }
            val result = resolveTableStyleChain(id, mutableSetOf())
            resolvedTableCache[id] = result
            return result
        }

        private fun isGridTableStyle(styleId: String, def: StyleDef?): Boolean {
            val normalizedId = styleId.lowercase()
            val normalizedName = def?.name.orEmpty().lowercase()
            return normalizedId.contains("grid") || normalizedName.contains("grid")
        }

        private fun resolveTableStyleChain(styleId: String, visited: MutableSet<String>): ResolvedTableStyle {
            if (!visited.add(styleId)) return ResolvedTableStyle()
            val def = styles.styles[styleId]
            val base = def?.basedOn?.let { resolveTableStyleChain(it, visited) } ?: ResolvedTableStyle()
            val mergedBorders = (def?.tblBorders ?: TableBorders()).mergeOver(base.borders)
            val finalBorders = if (isGridTableStyle(styleId, def)) {
                mergedBorders.mergeOver(DEFAULT_GRID_TABLE_BORDERS)
            } else {
                mergedBorders
            }
            val headerShading = def?.tblHeaderShadingHex ?: base.headerShadingHex
            return ResolvedTableStyle(borders = finalBorders, headerShadingHex = headerShading)
        }

        fun resolveHeadingTag(styleId: String?): String? {
            val id = styleId ?: return null
            val def = styles.styles[id]
            val candidate = "${id} ${def?.name.orEmpty()}".lowercase()
            return when {
                candidate.contains("heading 1") || candidate.contains("heading1") || candidate == "title" -> "h1"
                candidate.contains("heading 2") || candidate.contains("heading2") || candidate == "subtitle" -> "h2"
                candidate.contains("heading 3") || candidate.contains("heading3") -> "h3"
                candidate.contains("heading 4") || candidate.contains("heading4") -> "h4"
                else -> null
            }
        }

        fun resolveMediaFileUrl(relId: String): String? {
            val rel = rels[relId] ?: return null
            if (rel.isExternal) return null
            val normalized = rel.target.replace('\\', '/').trimStart('/').removePrefix("word/").lowercase()
            val file = media[normalized] ?: media["word/$normalized"] ?: return null
            return file.toURI().toString()
        }
    }

    private fun renderContainer(
        container: Element,
        ctx: RenderContext,
        out: StringBuilder,
        inTableCell: Boolean
    ) {
        val children = container.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val el = node as Element
            when (el.localNameOrTag()) {
                "p" -> renderParagraph(el, ctx, out, inTableCell)
                "tbl" -> renderTable(el, ctx, out)
                "sdt", "sdtContent", "ins", "customXml" -> renderContainer(el, ctx, out, inTableCell)
            }
        }
    }

    private fun renderParagraph(
        pEl: Element,
        ctx: RenderContext,
        out: StringBuilder,
        inTableCell: Boolean
    ) {
        val pPrEl = pEl.firstChildElement("pPr")
        val styleId = pPrEl?.firstChildElement("pStyle")?.getWordAttr("val")
        val basePara = ctx.resolveParaStyle(styleId)
        val localPara = pPrEl?.let { parseParaProps(it) } ?: ParaProps()
        val effectivePara = localPara.mergeOver(basePara)
        val paraBaseRun = ctx.resolveRunStyleForPara(styleId)
        val pPrRun = pPrEl?.firstChildElement("rPr")?.let { parseRunProps(it) } ?: RunProps()
        val combinedRunBase = pPrRun.mergeOver(paraBaseRun)

        if (effectivePara.pageBreakBefore == true && !inTableCell) {
            out.append("<div class=\"page-break\" role=\"separator\"></div>\n")
        }

        val headingTag = ctx.resolveHeadingTag(styleId)
        val tag = headingTag ?: "p"

        val listMarkerHtml = effectivePara.numId?.let { numId ->
            if (numId == "0") return@let null
            val ilvl = (effectivePara.ilvl ?: 0).coerceIn(0, 8)
            val lvlDef = ctx.numbering[numId]?.get(ilvl)
            if (lvlDef == null) {
                "• "
            } else {
                val fmt = lvlDef.numFmt.lowercase()
                if (fmt == "bullet") {
                    val bullet = when (ilvl % 3) {
                        0 -> "•"
                        1 -> "◦"
                        else -> "▪"
                    }
                    "$bullet "
                } else if (fmt == "none") {
                    null
                } else {
                    val counterKey = "$numId:$ilvl"
                    val nextNum = (ctx.listCounters[counterKey] ?: (lvlDef.start - 1)) + 1
                    ctx.listCounters[counterKey] = nextNum
                    ctx.listCounters.keys
                        .filter { it.startsWith("$numId:") && (it.substringAfter(':').toIntOrNull() ?: 0) > ilvl }
                        .forEach { ctx.listCounters.remove(it) }
                    "${formatListNumber(nextNum, fmt)}. "
                }
            }
        }

        val cssParts = mutableListOf<String>()
        effectivePara.align?.let { cssParts.add("text-align:$it") }
        effectivePara.shadingHex?.let { cssParts.add("background-color:$it") }
        effectivePara.borderTop?.let { cssParts.add("border-top:${it.toCss()}") }
        effectivePara.borderBottom?.let { cssParts.add("border-bottom:${it.toCss()}") }
        effectivePara.borderLeft?.let { cssParts.add("border-left:${it.toCss()}") }
        effectivePara.borderRight?.let { cssParts.add("border-right:${it.toCss()}") }
        if (effectivePara.shadingHex != null || effectivePara.borderTop != null ||
            effectivePara.borderBottom != null || effectivePara.borderLeft != null ||
            effectivePara.borderRight != null
        ) {
            cssParts.add("padding:4pt 6pt")
        }
        val indentLeft = effectivePara.marginLeftPt
            ?: if (effectivePara.numId != null && effectivePara.numId != "0") {
                18f * ((effectivePara.ilvl ?: 0) + 1)
            } else {
                null
            }
        indentLeft?.let { if (it > 0f) cssParts.add("margin-left:${formatPt(it)}") }
        effectivePara.marginRightPt?.let { if (it > 0f) cssParts.add("margin-right:${formatPt(it)}") }
        effectivePara.textIndentPt?.let { if (it != 0f) cssParts.add("text-indent:${formatPt(it)}") }
        effectivePara.spaceBeforePt?.let { cssParts.add("margin-top:${formatPt(it)}") }
        effectivePara.spaceAfterPt?.let { cssParts.add("margin-bottom:${formatPt(it)}") }
        effectivePara.lineHeightCss?.let { cssParts.add("line-height:$it") }

        val innerHtml = StringBuilder()
        var hasVisibleContent = false
        var hasPageBreak = false

        fun walkInline(parent: Element) {
            val children = parent.childNodes
            for (i in 0 until children.length) {
                val child = children.item(i) as? Element ?: continue
                when (child.localNameOrTag()) {
                    "r" -> {
                        val (runHtml, runHadPageBreak) = renderRun(child, combinedRunBase, ctx)
                        if (runHadPageBreak && !inTableCell) {
                            hasPageBreak = true
                        }
                        if (runHtml.isNotEmpty()) {
                            hasVisibleContent = true
                            innerHtml.append(runHtml)
                        }
                    }
                    "hyperlink" -> {
                        val relId = child.getRelAttr("id")
                        val anchor = child.getWordAttr("anchor")
                        val href = resolveSafeHref(relId, anchor, ctx.rels)
                        val linkInner = StringBuilder()
                        val prevLen = innerHtml.length
                        val childNodes = child.childNodes
                        for (j in 0 until childNodes.length) {
                            val sub = childNodes.item(j) as? Element ?: continue
                            if (sub.localNameOrTag() == "r") {
                                val (rHtml, rPb) = renderRun(sub, combinedRunBase, ctx)
                                if (rPb && !inTableCell) hasPageBreak = true
                                linkInner.append(rHtml)
                            }
                        }
                        if (linkInner.isNotEmpty()) {
                            hasVisibleContent = true
                            if (href != null) {
                                innerHtml.append("<a href=\"")
                                    .append(escapeAttr(href))
                                    .append("\">")
                                    .append(linkInner)
                                    .append("</a>")
                            } else {
                                innerHtml.append(linkInner)
                            }
                        }
                        if (innerHtml.length > prevLen) hasVisibleContent = true
                    }
                    "sdt", "sdtContent", "ins", "smartTag", "fldSimple" -> walkInline(child)
                }
            }
        }
        walkInline(pEl)

        val styleAttr = if (cssParts.isNotEmpty()) " style=\"${escapeAttr(cssParts.joinToString(";"))}\"" else ""
        if (hasVisibleContent || listMarkerHtml != null) {
            out.append("<$tag$styleAttr>")
            if (listMarkerHtml != null) {
                out.append("<span class=\"list-marker\">").append(escapeHtml(listMarkerHtml)).append("</span>")
            }
            out.append(innerHtml)
            out.append("</$tag>\n")
        } else if (!hasPageBreak) {
            out.append("<p class=\"empty-p\">&nbsp;</p>\n")
        }
        if (hasPageBreak && !inTableCell) {
            out.append("<div class=\"page-break\" role=\"separator\"></div>\n")
        }
    }

    private fun renderRun(
        runEl: Element,
        paraBaseRun: RunProps,
        ctx: RenderContext
    ): Pair<String, Boolean> {
        val rPrEl = runEl.firstChildElement("rPr")
        val charStyleId = rPrEl?.firstChildElement("rStyle")?.getWordAttr("val")
        val baseWithChar = ctx.resolveCharStyle(charStyleId, paraBaseRun)
        val localRun = rPrEl?.let { parseRunProps(it) } ?: RunProps()
        val effective = localRun.mergeOver(baseWithChar)

        val contentSb = StringBuilder()
        var hadPageBreak = false
        val children = runEl.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i) as? Element ?: continue
            when (child.localNameOrTag()) {
                "t" -> contentSb.append(escapeHtml(child.textContent.orEmpty()))
                "tab" -> contentSb.append("<span class=\"tab\">&emsp;</span>")
                "br" -> {
                    val brType = child.getWordAttr("type")
                    if (brType.equals("page", ignoreCase = true)) {
                        hadPageBreak = true
                    } else {
                        contentSb.append("<br/>")
                    }
                }
                "cr" -> contentSb.append("<br/>")
                "drawing", "pict" -> {
                    val mediaUrl = extractImageUrlFromContainer(child, ctx)
                    if (mediaUrl != null) {
                        contentSb.append("<img src=\"")
                            .append(escapeAttr(mediaUrl))
                            .append("\" alt=\"Embedded image\" style=\"max-width:100%;height:auto;\"/>")
                    }
                }
            }
        }

        if (contentSb.isEmpty()) return "" to hadPageBreak

        val css = mutableListOf<String>()
        effective.colorHex?.let { css.add("color:$it") }
        val bgHex = effective.highlightHex ?: effective.shadingHex
        bgHex?.let { css.add("background-color:$it") }
        effective.fontFamily?.let { fam ->
            css.add("font-family:'${fam.replace("'", "")}',sans-serif")
        }
        effective.fontSizePt?.let { css.add("font-size:${formatPt(it)}") }

        val decorations = mutableListOf<String>()
        if (effective.underline == true) decorations.add("underline")
        if (effective.strike == true) decorations.add("line-through")
        if (decorations.isNotEmpty()) {
            css.add("text-decoration:${decorations.joinToString(" ")}")
        }

        var html = contentSb.toString()
        if (effective.bold == true) html = "<strong>$html</strong>"
        if (effective.italic == true) html = "<em>$html</em>"
        when (effective.vertAlign?.lowercase()) {
            "superscript" -> html = "<sup>$html</sup>"
            "subscript" -> html = "<sub>$html</sub>"
        }
        if (css.isNotEmpty()) {
            html = "<span style=\"${escapeAttr(css.joinToString(";"))}\">$html</span>"
        }
        return html to hadPageBreak
    }

    private fun extractImageUrlFromContainer(el: Element, ctx: RenderContext): String? {
        val blips = el.getElementsByTagNameNS("*", "blip")
        for (i in 0 until blips.length) {
            val blip = blips.item(i) as? Element ?: continue
            val embedId = blip.getRelAttr("embed") ?: blip.getRelAttr("link")
            if (embedId != null) {
                val url = ctx.resolveMediaFileUrl(embedId)
                if (url != null) return url
            }
        }
        val imagedatas = el.getElementsByTagNameNS("*", "imagedata")
        for (i in 0 until imagedatas.length) {
            val img = imagedatas.item(i) as? Element ?: continue
            val relId = img.getRelAttr("id")
            if (relId != null) {
                val url = ctx.resolveMediaFileUrl(relId)
                if (url != null) return url
            }
        }
        return null
    }

    private fun renderTable(tblEl: Element, ctx: RenderContext, out: StringBuilder) {
        val tblPr = tblEl.firstChildElement("tblPr")
        val tblStyleId = tblPr?.firstChildElement("tblStyle")?.getWordAttr("val")
        val resolvedTblStyle = ctx.resolveTableStyle(tblStyleId)
        val localTblBorders = tblPr?.firstChildElement("tblBorders")?.let { parseTableBorders(it) } ?: TableBorders()
        val tblBorders = localTblBorders.mergeOver(resolvedTblStyle.borders)
        val tblLook = tblPr?.firstChildElement("tblLook")
        val useFirstRowStyle = tblLook?.let { el ->
            val attr = el.getWordAttr("firstRow")
            attr == null || attr == "1" || attr.equals("true", ignoreCase = true)
        } ?: true
        val defaultCellMar = tblPr?.firstChildElement("tblCellMar")
        val defPadTop = twipsToPt(defaultCellMar?.firstChildElement("top")?.getWordAttr("w")) ?: 4f
        val defPadBottom = twipsToPt(defaultCellMar?.firstChildElement("bottom")?.getWordAttr("w")) ?: 4f
        val defPadLeft = twipsToPt(defaultCellMar?.firstChildElement("left")?.getWordAttr("w"))
            ?: twipsToPt(defaultCellMar?.firstChildElement("start")?.getWordAttr("w")) ?: 6f
        val defPadRight = twipsToPt(defaultCellMar?.firstChildElement("right")?.getWordAttr("w"))
            ?: twipsToPt(defaultCellMar?.firstChildElement("end")?.getWordAttr("w")) ?: 6f

        val rawRows = mutableListOf<List<ParsedCell>>()
        val children = tblEl.childNodes
        for (i in 0 until children.length) {
            val trEl = children.item(i) as? Element ?: continue
            if (trEl.localNameOrTag() != "tr") continue
            val rowCells = mutableListOf<ParsedCell>()
            val trChildren = trEl.childNodes
            for (j in 0 until trChildren.length) {
                val tcEl = trChildren.item(j) as? Element ?: continue
                if (tcEl.localNameOrTag() != "tc") continue
                val tcPr = tcEl.firstChildElement("tcPr")
                val gridSpan = tcPr?.firstChildElement("gridSpan")?.getWordAttr("val")?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                val vMergeEl = tcPr?.firstChildElement("vMerge")
                val vMerge = if (vMergeEl != null) {
                    vMergeEl.getWordAttr("val")?.lowercase() ?: "continue"
                } else {
                    null
                }
                val shd = normalizeHexColor(tcPr?.firstChildElement("shd")?.getWordAttr("fill"))
                    ?: if (rawRows.isEmpty() && useFirstRowStyle) resolvedTblStyle.headerShadingHex else null
                val tcBorders = tcPr?.firstChildElement("tcBorders")?.let { parseTableBorders(it) } ?: TableBorders()
                val vAlign = tcPr?.firstChildElement("vAlign")?.getWordAttr("val")?.lowercase()
                val tcMar = tcPr?.firstChildElement("tcMar")
                val padT = twipsToPt(tcMar?.firstChildElement("top")?.getWordAttr("w")) ?: defPadTop
                val padB = twipsToPt(tcMar?.firstChildElement("bottom")?.getWordAttr("w")) ?: defPadBottom
                val padL = twipsToPt(tcMar?.firstChildElement("left")?.getWordAttr("w"))
                    ?: twipsToPt(tcMar?.firstChildElement("start")?.getWordAttr("w")) ?: defPadLeft
                val padR = twipsToPt(tcMar?.firstChildElement("right")?.getWordAttr("w"))
                    ?: twipsToPt(tcMar?.firstChildElement("end")?.getWordAttr("w")) ?: defPadRight

                rowCells.add(
                    ParsedCell(
                        element = tcEl,
                        gridSpan = gridSpan,
                        vMerge = vMerge,
                        shadingHex = shd,
                        borders = tcBorders,
                        vAlign = vAlign,
                        padTopPt = padT,
                        padBottomPt = padB,
                        padLeftPt = padL,
                        padRightPt = padR
                    )
                )
            }
            if (rowCells.isNotEmpty()) {
                rawRows.add(rowCells)
            }
        }
        if (rawRows.isEmpty()) return

        // Resolve vertical merges (rowSpan) across full gridSpan column-slot ranges
        val activeVMerge = mutableMapOf<Int, ParsedCell>()
        for (row in rawRows) {
            var colSlot = 0
            for (cell in row) {
                val slotRange = colSlot until (colSlot + cell.gridSpan)
                when (cell.vMerge) {
                    "restart" -> {
                        for (slot in slotRange) {
                            activeVMerge[slot] = cell
                        }
                    }
                    "continue" -> {
                        val anchor = activeVMerge[colSlot]
                        if (anchor != null) {
                            anchor.rowSpan += 1
                            cell.skipped = true
                        }
                    }
                    else -> {
                        for (slot in slotRange) {
                            activeVMerge.remove(slot)
                        }
                    }
                }
                colSlot += cell.gridSpan
            }
        }

        val tblCss = mutableListOf("border-collapse:collapse", "width:100%", "margin:8pt 0")
        tblBorders.top?.let { tblCss.add("border-top:${it.toCss()}") }
        tblBorders.bottom?.let { tblCss.add("border-bottom:${it.toCss()}") }
        tblBorders.left?.let { tblCss.add("border-left:${it.toCss()}") }
        tblBorders.right?.let { tblCss.add("border-right:${it.toCss()}") }

        out.append("<div class=\"table-wrap\"><table style=\"")
            .append(escapeAttr(tblCss.joinToString(";")))
            .append("\">\n")

        for ((rIdx, row) in rawRows.withIndex()) {
            out.append("<tr>\n")
            for ((cIdx, cell) in row.withIndex()) {
                if (cell.skipped) continue
                val cellCss = mutableListOf<String>()
                cellCss.add(
                    "padding:${formatPt(cell.padTopPt ?: 4f)} ${formatPt(cell.padRightPt ?: 6f)} " +
                        "${formatPt(cell.padBottomPt ?: 4f)} ${formatPt(cell.padLeftPt ?: 6f)}"
                )
                cell.shadingHex?.let { cellCss.add("background-color:$it") }
                when (cell.vAlign) {
                    "center" -> cellCss.add("vertical-align:middle")
                    "bottom" -> cellCss.add("vertical-align:bottom")
                    else -> cellCss.add("vertical-align:top")
                }

                val bTop = cell.borders.top ?: if (rIdx == 0) tblBorders.top else tblBorders.insideH
                val bBottom = cell.borders.bottom ?: if (rIdx == rawRows.lastIndex) tblBorders.bottom else tblBorders.insideH
                val bLeft = cell.borders.left ?: if (cIdx == 0) tblBorders.left else tblBorders.insideV
                val bRight = cell.borders.right ?: if (cIdx == row.lastIndex) tblBorders.right else tblBorders.insideV

                bTop?.let { cellCss.add("border-top:${it.toCss()}") }
                bBottom?.let { cellCss.add("border-bottom:${it.toCss()}") }
                bLeft?.let { cellCss.add("border-left:${it.toCss()}") }
                bRight?.let { cellCss.add("border-right:${it.toCss()}") }

                out.append("<td")
                if (cell.gridSpan > 1) out.append(" colspan=\"${cell.gridSpan}\"")
                if (cell.rowSpan > 1) out.append(" rowspan=\"${cell.rowSpan}\"")
                out.append(" style=\"").append(escapeAttr(cellCss.joinToString(";"))).append("\">")
                renderContainer(cell.element, ctx, out, inTableCell = true)
                out.append("</td>\n")
            }
            out.append("</tr>\n")
        }
        out.append("</table></div>\n")
    }

    private fun parseStyles(bytes: ByteArray): StylesBundle {
        val doc = newXmlBuilder().parse(ByteArrayInputStream(bytes))
        var defaultRunProps = RunProps()
        var defaultParaProps = ParaProps()
        var defaultParaStyleId: String? = null
        var defaultTableStyleId: String? = null

        val docDefaults = doc.getElementsByTagNameNS("*", "docDefaults").item(0) as? Element
        if (docDefaults != null) {
            val rPrDefault = docDefaults.firstChildElement("rPrDefault")?.firstChildElement("rPr")
            if (rPrDefault != null) defaultRunProps = parseRunProps(rPrDefault)
            val pPrDefault = docDefaults.firstChildElement("pPrDefault")?.firstChildElement("pPr")
            if (pPrDefault != null) defaultParaProps = parseParaProps(pPrDefault)
        }

        val styles = mutableMapOf<String, StyleDef>()
        val styleNodes = doc.getElementsByTagNameNS("*", "style")
        for (i in 0 until styleNodes.length) {
            val el = styleNodes.item(i) as? Element ?: continue
            val styleId = el.getWordAttr("styleId") ?: continue
            val type = el.getWordAttr("type")
            val isDefault = el.getWordAttr("default").let { it == "1" || it.equals("true", ignoreCase = true) }
            if (isDefault && type.equals("paragraph", ignoreCase = true) && defaultParaStyleId == null) {
                defaultParaStyleId = styleId
            }
            if (isDefault && type.equals("table", ignoreCase = true) && defaultTableStyleId == null) {
                defaultTableStyleId = styleId
            }
            val name = el.firstChildElement("name")?.getWordAttr("val").orEmpty()
            val basedOn = el.firstChildElement("basedOn")?.getWordAttr("val")
            val pPr = el.firstChildElement("pPr")?.let { parseParaProps(it) } ?: ParaProps()
            val rPr = el.firstChildElement("rPr")?.let { parseRunProps(it) } ?: RunProps()
            val tblBorders = el.firstChildElement("tblPr")
                ?.firstChildElement("tblBorders")
                ?.let { parseTableBorders(it) }
                ?: el.firstChildElement("tcPr")
                    ?.firstChildElement("tcBorders")
                    ?.let { parseTableBorders(it) }
                ?: TableBorders()
            var tblHeaderShadingHex: String? = null
            val childNodes = el.childNodes
            for (j in 0 until childNodes.length) {
                val child = childNodes.item(j) as? Element ?: continue
                if (child.localNameOrTag() == "tblStylePr" &&
                    child.getWordAttr("type").equals("firstRow", ignoreCase = true)
                ) {
                    tblHeaderShadingHex = normalizeHexColor(
                        child.firstChildElement("tcPr")?.firstChildElement("shd")?.getWordAttr("fill")
                    )
                    break
                }
            }

            styles[styleId] = StyleDef(
                styleId = styleId,
                type = type,
                name = name,
                basedOn = basedOn,
                pPr = pPr,
                rPr = rPr,
                tblBorders = tblBorders,
                tblHeaderShadingHex = tblHeaderShadingHex
            )
        }

        return StylesBundle(
            defaultRunProps = defaultRunProps,
            defaultParaProps = defaultParaProps,
            defaultParaStyleId = defaultParaStyleId,
            defaultTableStyleId = defaultTableStyleId,
            styles = styles
        )
    }

    private fun parseNumbering(bytes: ByteArray): Map<String, Map<Int, NumberLevelDef>> {
        val doc = newXmlBuilder().parse(ByteArrayInputStream(bytes))
        val abstractMap = mutableMapOf<String, Map<Int, NumberLevelDef>>()
        val abstractNodes = doc.getElementsByTagNameNS("*", "abstractNum")
        for (i in 0 until abstractNodes.length) {
            val el = abstractNodes.item(i) as? Element ?: continue
            val abstractId = el.getWordAttr("abstractNumId") ?: continue
            val levels = mutableMapOf<Int, NumberLevelDef>()
            val children = el.childNodes
            for (j in 0 until children.length) {
                val lvlEl = children.item(j) as? Element ?: continue
                if (lvlEl.localNameOrTag() != "lvl") continue
                val ilvl = lvlEl.getWordAttr("ilvl")?.toIntOrNull() ?: continue
                val numFmt = lvlEl.firstChildElement("numFmt")?.getWordAttr("val") ?: "bullet"
                val lvlText = lvlEl.firstChildElement("lvlText")?.getWordAttr("val")
                val start = lvlEl.firstChildElement("start")?.getWordAttr("val")?.toIntOrNull() ?: 1
                levels[ilvl] = NumberLevelDef(numFmt = numFmt, lvlText = lvlText, start = start)
            }
            abstractMap[abstractId] = levels
        }

        val numMap = mutableMapOf<String, Map<Int, NumberLevelDef>>()
        val numNodes = doc.getElementsByTagNameNS("*", "num")
        for (i in 0 until numNodes.length) {
            val el = numNodes.item(i) as? Element ?: continue
            val numId = el.getWordAttr("numId") ?: continue
            val abstractId = el.firstChildElement("abstractNumId")?.getWordAttr("val") ?: continue
            abstractMap[abstractId]?.let { numMap[numId] = it }
        }
        return numMap
    }

    private fun parseRels(bytes: ByteArray): Map<String, RelTarget> {
        val doc = newXmlBuilder().parse(ByteArrayInputStream(bytes))
        val map = mutableMapOf<String, RelTarget>()
        val relNodes = doc.getElementsByTagNameNS("*", "Relationship")
        for (i in 0 until relNodes.length) {
            val el = relNodes.item(i) as? Element ?: continue
            val id = el.getAttribute("Id")
            if (id.isEmpty()) continue
            val target = el.getAttribute("Target")
            if (target.isEmpty()) continue
            val mode = el.getAttribute("TargetMode")
            map[id] = RelTarget(
                target = target,
                isExternal = mode.equals("External", ignoreCase = true)
            )
        }
        return map
    }

    private fun parseRunProps(rPr: Element): RunProps {
        val colorHex = normalizeHexColor(rPr.firstChildElement("color")?.getWordAttr("val"))
        val highlightVal = rPr.firstChildElement("highlight")?.getWordAttr("val")?.lowercase()
        val highlightHex = highlightVal?.let { WORD_HIGHLIGHT_COLORS[it] }
        val shadingHex = normalizeHexColor(rPr.firstChildElement("shd")?.getWordAttr("fill"))
        val rFonts = rPr.firstChildElement("rFonts")
        val fontFamily = rFonts?.getWordAttr("ascii")
            ?: rFonts?.getWordAttr("hAnsi")
            ?: rFonts?.getWordAttr("cs")
            ?: rFonts?.getWordAttr("eastAsia")
        val fontSizePt = rPr.firstChildElement("sz")?.getWordAttr("val")?.toFloatOrNull()?.div(2f)
        val bold = rPr.firstChildElement("b")?.let { isToggleEnabled(it) }
        val italic = rPr.firstChildElement("i")?.let { isToggleEnabled(it) }
        val underline = rPr.firstChildElement("u")?.let { el ->
            val v = el.getWordAttr("val")?.lowercase()
            v != "none"
        }
        val strike = rPr.firstChildElement("strike")?.let { isToggleEnabled(it) }
            ?: rPr.firstChildElement("dstrike")?.let { isToggleEnabled(it) }
        val vertAlign = rPr.firstChildElement("vertAlign")?.getWordAttr("val")

        return RunProps(
            colorHex = colorHex,
            highlightHex = highlightHex,
            shadingHex = shadingHex,
            fontFamily = fontFamily,
            fontSizePt = fontSizePt,
            bold = bold,
            italic = italic,
            underline = underline,
            strike = strike,
            vertAlign = vertAlign
        )
    }

    private fun parseParaProps(pPr: Element): ParaProps {
        val jc = pPr.firstChildElement("jc")?.getWordAttr("val")?.lowercase()
        val align = when (jc) {
            "left", "start" -> "left"
            "center" -> "center"
            "right", "end" -> "right"
            "both", "distribute" -> "justify"
            else -> null
        }
        val shadingHex = normalizeHexColor(pPr.firstChildElement("shd")?.getWordAttr("fill"))
        val pBdr = pPr.firstChildElement("pBdr")
        val borderTop = pBdr?.firstChildElement("top")?.let { parseBorder(it) }
        val borderBottom = pBdr?.firstChildElement("bottom")?.let { parseBorder(it) }
        val borderLeft = pBdr?.firstChildElement("left")?.let { parseBorder(it) }
        val borderRight = pBdr?.firstChildElement("right")?.let { parseBorder(it) }

        val ind = pPr.firstChildElement("ind")
        val leftPt = twipsToPt(ind?.getWordAttr("left")) ?: twipsToPt(ind?.getWordAttr("start"))
        val rightPt = twipsToPt(ind?.getWordAttr("right")) ?: twipsToPt(ind?.getWordAttr("end"))
        val firstLinePt = twipsToPt(ind?.getWordAttr("firstLine"))
        val hangingPt = twipsToPt(ind?.getWordAttr("hanging"))
        val textIndentPt = firstLinePt ?: hangingPt?.let { -it }

        val spacing = pPr.firstChildElement("spacing")
        val spaceBeforePt = twipsToPt(spacing?.getWordAttr("before"))
        val spaceAfterPt = twipsToPt(spacing?.getWordAttr("after"))
        val lineVal = spacing?.getWordAttr("line")?.toFloatOrNull()
        val lineRule = spacing?.getWordAttr("lineRule")?.lowercase()
        val lineHeightCss = if (lineVal != null && lineVal > 0f) {
            when (lineRule) {
                "exact", "atleast" -> formatPt(lineVal / 20f)
                else -> "%.2f".format(java.util.Locale.US, (lineVal / 240f).coerceIn(1.0f, 3.0f))
            }
        } else {
            null
        }

        val pageBreakBefore = pPr.firstChildElement("pageBreakBefore")?.let { isToggleEnabled(it) }
        val numPr = pPr.firstChildElement("numPr")
        val numId = numPr?.firstChildElement("numId")?.getWordAttr("val")
        val ilvl = numPr?.firstChildElement("ilvl")?.getWordAttr("val")?.toIntOrNull()

        return ParaProps(
            align = align,
            shadingHex = shadingHex,
            borderTop = borderTop,
            borderBottom = borderBottom,
            borderLeft = borderLeft,
            borderRight = borderRight,
            marginLeftPt = leftPt,
            marginRightPt = rightPt,
            textIndentPt = textIndentPt,
            spaceBeforePt = spaceBeforePt,
            spaceAfterPt = spaceAfterPt,
            lineHeightCss = lineHeightCss,
            pageBreakBefore = pageBreakBefore,
            numId = numId,
            ilvl = ilvl
        )
    }

    private fun parseTableBorders(bordersEl: Element): TableBorders = TableBorders(
        top = bordersEl.firstChildElement("top")?.let { parseBorder(it) },
        bottom = bordersEl.firstChildElement("bottom")?.let { parseBorder(it) },
        left = bordersEl.firstChildElement("left")?.let { parseBorder(it) }
            ?: bordersEl.firstChildElement("start")?.let { parseBorder(it) },
        right = bordersEl.firstChildElement("right")?.let { parseBorder(it) }
            ?: bordersEl.firstChildElement("end")?.let { parseBorder(it) },
        insideH = bordersEl.firstChildElement("insideH")?.let { parseBorder(it) },
        insideV = bordersEl.firstChildElement("insideV")?.let { parseBorder(it) }
    )

    private fun parseBorder(el: Element): BorderDef? {
        val rawVal = el.getWordAttr("val")?.lowercase() ?: return null
        if (rawVal == "none" || rawVal == "nil") {
            return BorderDef(style = "none", widthPt = 0f, colorHex = "#000000")
        }
        val cssStyle = when {
            rawVal.contains("dashed") || rawVal.contains("dash") -> "dashed"
            rawVal.contains("dotted") || rawVal.contains("dot") -> "dotted"
            rawVal == "double" -> "double"
            else -> "solid"
        }
        val szEighths = el.getWordAttr("sz")?.toFloatOrNull() ?: 6f
        val widthPt = (szEighths / 8f).coerceIn(0.5f, 6f)
        val colorHex = normalizeHexColor(el.getWordAttr("color")) ?: "#666666"
        return BorderDef(style = cssStyle, widthPt = widthPt, colorHex = colorHex)
    }

    private fun resolveSafeHref(
        relId: String?,
        anchor: String?,
        rels: Map<String, RelTarget>
    ): String? {
        if (!anchor.isNullOrBlank()) return "#$anchor"
        if (relId == null) return null
        val target = rels[relId]?.target?.trim() ?: return null
        val lower = target.lowercase()
        return if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("mailto:")) {
            target
        } else {
            null
        }
    }

    private fun normalizeHexColor(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().removePrefix("#")
        if (cleaned.equals("auto", ignoreCase = true) || cleaned.equals("none", ignoreCase = true)) {
            return null
        }
        return when {
            HEX_COLOR_REGEX.matches(cleaned) -> "#${cleaned.uppercase()}"
            HEX_COLOR_3_REGEX.matches(cleaned) -> {
                val r = cleaned[0]
                val g = cleaned[1]
                val b = cleaned[2]
                "#${r}${r}${g}${g}${b}${b}".uppercase()
            }
            else -> null
        }
    }

    private fun sanitizeMediaFileName(rawName: String): String? {
        val base = rawName.trim()
        if (base.isEmpty() || base.contains("..")) return null
        val sanitized = base.replace(Regex("[^A-Za-z0-9._-]"), "_")
        if (sanitized.isEmpty() || sanitized == "." || sanitized == "..") return null
        return "media_$sanitized"
    }

    private fun twipsToPt(raw: String?): Float? {
        val valNum = raw?.toFloatOrNull() ?: return null
        return valNum / 20f
    }

    private fun formatPt(value: Float): String {
        return "%.1fpt".format(java.util.Locale.US, value)
    }

    private fun formatListNumber(n: Int, fmt: String): String = when (fmt) {
        "lowerletter" -> toAlpha(n).lowercase()
        "upperletter" -> toAlpha(n)
        "lowerroman" -> toRoman(n).lowercase()
        "upperroman" -> toRoman(n)
        else -> n.toString()
    }

    private fun toAlpha(n: Int): String {
        if (n <= 0) return n.toString()
        var num = n
        val sb = StringBuilder()
        while (num > 0) {
            num -= 1
            sb.append(('A' + (num % 26)))
            num /= 26
        }
        return sb.reverse().toString()
    }

    private fun toRoman(n: Int): String {
        if (n !in 1..3999) return n.toString()
        val pairs = listOf(
            1000 to "M", 900 to "CM", 500 to "D", 400 to "CD",
            100 to "C", 90 to "XC", 50 to "L", 40 to "XL",
            10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I"
        )
        var rem = n
        val sb = StringBuilder()
        for ((v, sym) in pairs) {
            while (rem >= v) {
                sb.append(sym)
                rem -= v
            }
        }
        return sb.toString()
    }

    private fun wrapHtml(
        bodyHtml: String,
        pageBgHex: String,
        padTopPt: Float,
        padBottomPt: Float,
        padLeftPt: Float,
        padRightPt: Float
    ): String = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8"/>
<meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=yes"/>
<style>
  * { box-sizing: border-box; }
  html, body {
    margin: 0;
    padding: 0;
    background-color: $pageBgHex;
    color: #1A1A1A;
    font-family: 'Segoe UI', Roboto, 'Noto Sans', Arial, sans-serif;
    font-size: 11pt;
    line-height: 1.45;
    -webkit-text-size-adjust: 100%;
    word-wrap: break-word;
  }
  .page-sheet {
    width: 100%;
    margin: 0;
    background-color: $pageBgHex;
    padding: ${formatPt(padTopPt.coerceIn(16f, 36f))} ${formatPt(padRightPt.coerceIn(16f, 28f))} ${formatPt(padBottomPt.coerceIn(16f, 36f))} ${formatPt(padLeftPt.coerceIn(16f, 28f))};
    min-height: 100vh;
  }
  p { margin: 0 0 6pt 0; }
  p.empty-p { margin: 0; line-height: 0.9; font-size: 8pt; }
  h1 { font-size: 20pt; margin: 12pt 0 6pt 0; line-height: 1.25; }
  h2 { font-size: 16pt; margin: 10pt 0 5pt 0; line-height: 1.28; }
  h3 { font-size: 13pt; margin: 8pt 0 4pt 0; line-height: 1.3; }
  h4 { font-size: 11.5pt; margin: 6pt 0 3pt 0; line-height: 1.3; }
  .list-marker { font-weight: 600; margin-right: 4pt; }
  .table-wrap { width: 100%; overflow-x: auto; -webkit-overflow-scrolling: touch; margin: 8pt 0; }
  table { border-collapse: collapse; width: 100%; table-layout: auto; }
  td, th { text-align: left; vertical-align: top; }
  td p { margin: 0 0 3pt 0; }
  td p:last-child { margin-bottom: 0; }
  img { max-width: 100%; height: auto; display: inline-block; }
  a { color: #1A56DB; text-decoration: underline; }
  .page-break {
    height: 1px;
    border: none;
    border-top: 2px dashed #CBD5E1;
    margin: 20pt 0;
  }
  .tab { display: inline-block; min-width: 24pt; }
  @media (max-width: 600px) {
    .page-sheet {
      margin: 0;
      padding: ${formatPt(padTopPt.coerceIn(12f, 28f))} ${formatPt(padRightPt.coerceIn(12f, 22f))} ${formatPt(padBottomPt.coerceIn(12f, 28f))} ${formatPt(padLeftPt.coerceIn(12f, 22f))};
    }
  }
</style>
</head>
<body>
<div class="page-sheet">
$bodyHtml
</div>
<script>
(function() {
  var scrollTimer = null;
  var userScrolled = false;
  var lastScrollY = window.scrollY || 0;
  var selTimer = null;
  var hasActiveSelection = false;
  var lastSelectionRect = null;

  function reportScroll() {
    var docEl = document.documentElement;
    var maxScroll = Math.max(0, (docEl.scrollHeight || document.body.scrollHeight) - window.innerHeight);
    if (maxScroll <= 1 || !userScrolled) return;
    var frac = Math.min(1, Math.max(0, window.scrollY / maxScroll));
    if (window.QuillshelfBridge && window.QuillshelfBridge.onProgressChanged) {
      window.QuillshelfBridge.onProgressChanged(frac);
    }
  }
  window.addEventListener('scroll', function() {
    var currentY = window.scrollY || 0;
    if (Math.abs(currentY - lastScrollY) > 2) {
      userScrolled = true;
      lastScrollY = currentY;
    }
    if (scrollTimer) clearTimeout(scrollTimer);
    scrollTimer = setTimeout(reportScroll, 90);
  }, { passive: true });

  function notifySelection() {
    var sel = window.getSelection ? window.getSelection() : null;
    var text = sel ? String(sel).trim() : '';
    if (text.length > 0 && sel.rangeCount > 0) {
      var rect = sel.getRangeAt(0).getBoundingClientRect();
      if (rect && (rect.width > 0 || rect.height > 0)) {
        hasActiveSelection = true;
        lastSelectionRect = rect;
        if (window.QuillshelfBridge && window.QuillshelfBridge.onSelectionChanged) {
          var vv = window.visualViewport;
          var vvWidth = (vv && vv.width) ? vv.width : (window.innerWidth || 1);
          var vvHeight = (vv && vv.height) ? vv.height : (window.innerHeight || 1);
          var vvOffsetLeft = (vv && vv.offsetLeft) ? vv.offsetLeft : 0;
          var vvOffsetTop = (vv && vv.offsetTop) ? vv.offsetTop : 0;
          window.QuillshelfBridge.onSelectionChanged(
            text,
            rect.left - vvOffsetLeft,
            rect.top - vvOffsetTop,
            rect.right - vvOffsetLeft,
            rect.bottom - vvOffsetTop,
            vvWidth,
            vvHeight
          );
        }
        return;
      }
    }
    if (hasActiveSelection) {
      hasActiveSelection = false;
      lastSelectionRect = null;
      if (window.QuillshelfBridge && window.QuillshelfBridge.onSelectionCleared) {
        window.QuillshelfBridge.onSelectionCleared();
      }
    }
  }

  document.addEventListener('selectionchange', function() {
    if (selTimer) clearTimeout(selTimer);
    selTimer = setTimeout(notifySelection, 120);
  });

  window.__quillshelfClearSelection = function() {
    try {
      var sel = window.getSelection ? window.getSelection() : null;
      if (sel) sel.removeAllRanges();
    } catch (err) {}
    if (hasActiveSelection) {
      hasActiveSelection = false;
      lastSelectionRect = null;
      if (window.QuillshelfBridge && window.QuillshelfBridge.onSelectionCleared) {
        window.QuillshelfBridge.onSelectionCleared();
      }
    }
  };

  function isPointInSelectionRect(x, y) {
    if (!lastSelectionRect) return false;
    var pad = 12;
    return x >= (lastSelectionRect.left - pad) &&
      x <= (lastSelectionRect.right + pad) &&
      y >= (lastSelectionRect.top - pad) &&
      y <= (lastSelectionRect.bottom + pad);
  }

  var startX = 0, startY = 0, startTime = 0, multiTouch = false, moved = false;
  document.addEventListener('touchstart', function(e) {
    if (e.touches && e.touches.length > 1) { multiTouch = true; return; }
    multiTouch = false;
    moved = false;
    startTime = Date.now();
    startX = e.touches[0].clientX;
    startY = e.touches[0].clientY;
  }, { passive: true });
  document.addEventListener('touchmove', function(e) {
    if (!e.touches || e.touches.length === 0) return;
    if (e.touches.length > 1) { multiTouch = true; return; }
    var dx = Math.abs(e.touches[0].clientX - startX);
    var dy = Math.abs(e.touches[0].clientY - startY);
    if (dx > 12 || dy > 12) moved = true;
  }, { passive: true });
  document.addEventListener('touchend', function(e) {
    if (multiTouch || moved) return;
    var elapsed = Date.now() - startTime;
    if (elapsed > 260) return;
    var sel = window.getSelection ? String(window.getSelection()).trim() : '';
    if (sel.length > 0 || hasActiveSelection) {
      if (!isPointInSelectionRect(startX, startY)) {
        window.__quillshelfClearSelection();
      }
      return;
    }
    var tag = e.target && e.target.tagName ? e.target.tagName.toLowerCase() : '';
    if (tag === 'a') return;
    if (window.QuillshelfBridge && window.QuillshelfBridge.onTap) {
      window.QuillshelfBridge.onTap();
    }
  }, { passive: true });

  window.__quillshelfScrollToFraction = function(frac) {
    var clamped = Math.min(1, Math.max(0, Number(frac) || 0));
    var docEl = document.documentElement;
    var maxScroll = Math.max(0, (docEl.scrollHeight || document.body.scrollHeight) - window.innerHeight);
    window.scrollTo(0, Math.round(maxScroll * clamped));
    lastScrollY = window.scrollY || 0;
  };
})();
</script>
</body>
</html>"""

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

    private fun Element.lastChildElement(localName: String): Element? {
        val children = childNodes
        for (i in children.length - 1 downTo 0) {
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

    private fun Element.getRelAttr(name: String): String? {
        val nsAttr = getAttributeNS(REL_NS, name)
        if (nsAttr.isNotEmpty()) return nsAttr
        val prefixed = getAttribute("r:$name")
        if (prefixed.isNotEmpty()) return prefixed
        val plain = getAttribute(name)
        return plain.ifEmpty { null }
    }

    private fun Element.localNameOrTag(): String = localName ?: tagName.substringAfter(':')

    private fun escapeHtml(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#39;")
                else -> if (ch == '\n' || ch == '\t' || !ch.isISOControl()) sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun escapeAttr(text: String): String = escapeHtml(text)

    private fun newXmlBuilder() = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
    }.newDocumentBuilder()
}
