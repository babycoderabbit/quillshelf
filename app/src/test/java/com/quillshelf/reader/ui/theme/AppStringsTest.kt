package com.quillshelf.reader.ui.theme

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStringsTest {

    @Test
    fun `all seven interface languages provide distinct non-blank translations`() {
        val english = stringsForLanguage("en")
        val codes = listOf("ar", "el", "la", "de", "fr", "es")

        assertTrue(english.tabLibrary.isNotBlank())
        assertTrue(english.settingsTitle.isNotBlank())
        assertTrue(english.drawerFavorites.isNotBlank())

        for (code in codes) {
            val localized = stringsForLanguage(code)
            assertTrue("tabLibrary blank for $code", localized.tabLibrary.isNotBlank())
            assertTrue("tabSettings blank for $code", localized.tabSettings.isNotBlank())
            assertTrue("drawerTrash blank for $code", localized.drawerTrash.isNotBlank())
            assertTrue("highlightAndNote blank for $code", localized.highlightAndNote.isNotBlank())
            assertNotEquals("tabLibrary not translated for $code", english.tabLibrary, localized.tabLibrary)
            assertNotEquals("tabSettings not translated for $code", english.tabSettings, localized.tabSettings)
        }
    }
}
