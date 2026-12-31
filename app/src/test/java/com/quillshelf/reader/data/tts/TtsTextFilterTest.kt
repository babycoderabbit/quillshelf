package com.quillshelf.reader.data.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsTextFilterTest {

    @Test
    fun stripsDecorativeBracketsFootnotesUrlsAndSymbolRuns() {
        val raw = "Hello 【world】 [12] visit https://example.com/a/b *** next --- 「done」"
        val filtered = TtsTextFilter.filter(raw, enabled = true, customRules = "")
        assertFalse(filtered.contains("【"))
        assertFalse(filtered.contains("[12]"))
        assertFalse(filtered.contains("https://"))
        assertFalse(filtered.contains("***"))
        assertFalse(filtered.contains("---"))
        assertTrue(filtered.contains("Hello world"))
        assertTrue(filtered.contains("next"))
        assertTrue(filtered.contains("done"))
    }

    @Test
    fun appliesLiteralAndRegexCustomRules() {
        val raw = "Chapter 1: [Translator Note] The hero arrives. SkipMe please."
        val rules = "SkipMe\n/\\[Translator Note\\]/"
        val filtered = TtsTextFilter.filter(raw, enabled = true, customRules = rules)
        assertEquals("Chapter 1: The hero arrives. please.", filtered)
    }

    @Test
    fun handlesInvalidRegexSafelyWithoutCrashing() {
        val raw = "Simple sentence."
        val filtered = TtsTextFilter.filter(raw, enabled = true, customRules = "/[unclosed/")
        assertEquals("Simple sentence.", filtered)
    }
}
