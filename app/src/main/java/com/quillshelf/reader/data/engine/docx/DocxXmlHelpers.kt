package com.quillshelf.reader.data.engine.docx

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.util.Locale
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilder
import javax.xml.parsers.DocumentBuilderFactory

internal const val WORD_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
internal const val REL_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

internal val HEX_COLOR_REGEX = Regex("^[0-9A-Fa-f]{6}$")
internal val HEX_COLOR_3_REGEX = Regex("^[0-9A-Fa-f]{3}$")
private val UNSAFE_MEDIA_CHARS_REGEX = Regex("[^A-Za-z0-9._-]")

internal val WORD_HIGHLIGHT_COLORS: Map<String, String> = mapOf(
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

internal data class BorderDef(
    val style: String = "solid",
    val widthPt: Float = 0.75f,
    val colorHex: String = "#999999",
    val cssWidth: String? = null
) {
    val isNone: Boolean get() = style == "none"
    fun toCss(): String = if (isNone) "none" else "${cssWidth ?: formatPt(widthPt)} $style $colorHex"
}

internal data class TableBorders(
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

internal fun parseTableBorders(bordersEl: Element): TableBorders = TableBorders(
    top = bordersEl.firstChildElement("top")?.let { parseBorder(it) },
    bottom = bordersEl.firstChildElement("bottom")?.let { parseBorder(it) },
    left = bordersEl.firstChildElement("left")?.let { parseBorder(it) }
        ?: bordersEl.firstChildElement("start")?.let { parseBorder(it) },
    right = bordersEl.firstChildElement("right")?.let { parseBorder(it) }
        ?: bordersEl.firstChildElement("end")?.let { parseBorder(it) },
    insideH = bordersEl.firstChildElement("insideH")?.let { parseBorder(it) },
    insideV = bordersEl.firstChildElement("insideV")?.let { parseBorder(it) }
)

internal fun parseBorder(el: Element): BorderDef? {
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

internal fun normalizeHexColor(raw: String?): String? {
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

internal fun sanitizeMediaFileName(rawName: String): String? {
    val base = rawName.trim()
    if (base.isEmpty() || base.contains("..")) return null
    val sanitized = base.replace(UNSAFE_MEDIA_CHARS_REGEX, "_")
    if (sanitized.isEmpty() || sanitized == "." || sanitized == "..") return null
    return "media_$sanitized"
}

internal fun twipsToPt(raw: String?): Float? {
    val valNum = raw?.toFloatOrNull() ?: return null
    return valNum / 20f
}

internal fun formatPt(value: Float): String {
    return "%.1fpt".format(Locale.US, value)
}

internal fun isToggleEnabled(el: Element): Boolean {
    val value = el.getWordAttr("val") ?: return true
    return value != "0" && !value.equals("false", ignoreCase = true)
}

internal fun Element.firstChildElement(localName: String): Element? {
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

internal fun Element.lastChildElement(localName: String): Element? {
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

internal fun Element.getWordAttr(name: String): String? {
    val nsAttr = getAttributeNS(WORD_NS, name)
    if (nsAttr.isNotEmpty()) return nsAttr
    val prefixed = getAttribute("w:$name")
    if (prefixed.isNotEmpty()) return prefixed
    val plain = getAttribute(name)
    return plain.ifEmpty { null }
}

internal fun Element.getRelAttr(name: String): String? {
    val nsAttr = getAttributeNS(REL_NS, name)
    if (nsAttr.isNotEmpty()) return nsAttr
    val prefixed = getAttribute("r:$name")
    if (prefixed.isNotEmpty()) return prefixed
    val plain = getAttribute(name)
    return plain.ifEmpty { null }
}

internal fun Element.localNameOrTag(): String = localName ?: tagName.substringAfter(':')

internal fun escapeHtml(text: String): String {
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

internal fun escapeAttr(text: String): String = escapeHtml(text)

internal fun newXmlBuilder(): DocumentBuilder = DocumentBuilderFactory.newInstance().apply {
    isNamespaceAware = true
    isXIncludeAware = false
    isExpandEntityReferences = false
    runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
    runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
    runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
    runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
    runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
}.newDocumentBuilder()
