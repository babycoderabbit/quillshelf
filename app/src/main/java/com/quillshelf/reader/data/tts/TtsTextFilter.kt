package com.quillshelf.reader.data.tts

/**
 * Cleans text before speech synthesis so TTS skips decorative brackets,
 * footnote markers, bare URLs, repeated divider symbols, and optional user rules.
 */
object TtsTextFilter {

    private val DECORATIVE_BRACKETS = Regex("""[【】〖〗「」『』《》〈〉]""")
    private val FOOTNOTE_BRACKETS = Regex("""\[\s*\d{1,4}\s*]""")
    private val URL_REGEX = Regex("""(?:https?://|www\.)\S+""", RegexOption.IGNORE_CASE)
    private val SYMBOL_RUNS = Regex("""([*\-_~=#+`^|\\/<>])\1{2,}""")
    private val MULTI_SPACE = Regex("""\s{2,}""")

    fun filter(
        rawText: String,
        enabled: Boolean = true,
        customRules: String = ""
    ): String {
        if (rawText.isBlank()) return ""
        var text = rawText
        if (enabled) {
            text = URL_REGEX.replace(text, " ")
            text = FOOTNOTE_BRACKETS.replace(text, " ")
            text = DECORATIVE_BRACKETS.replace(text, " ")
            text = SYMBOL_RUNS.replace(text, " ")
        }
        if (customRules.isNotBlank()) {
            val lines = customRules.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            for (rule in lines) {
                text = if (rule.startsWith("/") && rule.endsWith("/") && rule.length > 2) {
                    val pattern = rule.substring(1, rule.length - 1)
                    runCatching { Regex(pattern).replace(text, " ") }.getOrDefault(text)
                } else {
                    text.replace(rule, " ", ignoreCase = false)
                }
            }
        }
        return MULTI_SPACE.replace(text, " ").trim()
    }
}
