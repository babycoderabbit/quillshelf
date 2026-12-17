package com.quillshelf.reader.ui.components

import com.quillshelf.reader.domain.model.LibraryLayoutMode
import com.quillshelf.reader.domain.model.ReaderSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryDrawerAndLayoutTest {

    @Test
    fun drawerDestinations_matchExactRequiredOrder() {
        val labels = LibraryDrawerDestination.entries.map { it.label }
        assertEquals(
            listOf(
                "Reading Now",
                "Books & Documents",
                "Favorites",
                "To Read",
                "Have Read",
                "Collections",
                "Formats",
                "Folders",
                "Downloads",
                "Trash"
            ),
            labels
        )
    }

    @Test
    fun drawerDestinations_haveDistinctNonBlankRoutes() {
        val routes = LibraryDrawerDestination.entries.map { it.route }
        assertEquals(10, routes.size)
        assertEquals(routes.size, routes.distinct().size)
        assertTrue(routes.all { it.isNotBlank() })
    }

    @Test
    fun readerSettings_defaultsToGridLayoutAndSupportsList() {
        val defaults = ReaderSettings()
        assertEquals(LibraryLayoutMode.GRID, defaults.libraryLayoutMode)
        assertEquals(listOf(LibraryLayoutMode.GRID, LibraryLayoutMode.LIST), LibraryLayoutMode.entries)
    }
}
