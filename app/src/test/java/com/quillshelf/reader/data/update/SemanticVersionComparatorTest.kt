package com.quillshelf.reader.data.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticVersionComparatorTest {

    @Test
    fun `detects newer semantic versions across v-prefixed tags`() {
        assertTrue(SemanticVersionComparator.isNewerVersion("1.0.4", "v1.0.5"))
        assertTrue(SemanticVersionComparator.isNewerVersion("1.0.5", "v1.1.0"))
        assertTrue(SemanticVersionComparator.isNewerVersion("1.0.5", "v2.0.0"))
    }

    @Test
    fun `returns false for same or older versions`() {
        assertFalse(SemanticVersionComparator.isNewerVersion("1.0.5", "v1.0.5"))
        assertFalse(SemanticVersionComparator.isNewerVersion("1.0.5", "v1.0.4"))
        assertFalse(SemanticVersionComparator.isNewerVersion("2.0.0", "v1.9.9"))
    }
}
