package com.quillshelf.reader

import androidx.compose.ui.graphics.Color
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.quillshelf.reader.data.local.database.dao.BookReaderSettingsDao
import com.quillshelf.reader.data.local.database.entity.BookReaderSettingsEntity
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.repository.BookReaderSettingsRepositoryImpl
import com.quillshelf.reader.domain.model.BookReaderSettings
import com.quillshelf.reader.domain.model.PageFlipStyle
import com.quillshelf.reader.domain.model.ProgressIndicatorMode
import com.quillshelf.reader.domain.model.ReaderColorMode
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.ReaderTextDirection
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.ui.reader.ReaderBlockItem
import com.quillshelf.reader.ui.reader.ReaderPaginator
import com.quillshelf.reader.ui.reader.resolveReaderPageColors
import com.quillshelf.reader.ui.theme.QuillshelfGlassColors
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase4ReaderSettingsAndModesTest {

    @Test
    fun allSixColorModes_resolveDistinctAndExpectedColors() {
        val lightGlass = QuillshelfGlassColors(
            isDark = false,
            background = Color(0xFFF9F9FE),
            glassTint = Color(0xFFE8ECF5),
            primaryAccent = Color(0xFF30568B),
            secondaryTint = Color(0xFF5B8A72),
            textPrimary = Color(0xFF1A1C1F),
            textSecondary = Color(0xFF5A5F6A)
        )
        val darkGlass = lightGlass.copy(
            isDark = true,
            background = Color(0xFF121317),
            textPrimary = Color(0xFFE2E2E7)
        )

        val white = resolveReaderPageColors(ReaderColorMode.WHITE, lightGlass)
        val black = resolveReaderPageColors(ReaderColorMode.BLACK, lightGlass)
        val sepia = resolveReaderPageColors(ReaderColorMode.SEPIA, lightGlass)
        val gray = resolveReaderPageColors(ReaderColorMode.GRAY_SOFT, lightGlass)
        val highContrast = resolveReaderPageColors(ReaderColorMode.HIGH_CONTRAST, lightGlass)
        val followLight = resolveReaderPageColors(ReaderColorMode.FOLLOW_SYSTEM, lightGlass)
        val followDark = resolveReaderPageColors(ReaderColorMode.FOLLOW_SYSTEM, darkGlass)

        assertEquals(Color(0xFFFFFFFF), white.background)
        assertEquals(Color(0xFF000000), black.background)
        assertEquals(Color(0xFFF4ECD8), sepia.background)
        assertEquals(Color(0xFF2B2D30), gray.background)
        assertEquals(Color(0xFFFFFFFF), highContrast.text)
        assertEquals(Color(0xFFFFD60A), highContrast.accent)
        assertEquals(lightGlass.background, followLight.background)
        assertEquals(darkGlass.background, followDark.background)
        assertNotEquals(white.background, black.background)
    }

    @Test
    fun perBookSettings_areIsolatedAcrossDifferentBooks() = runBlocking {
        val dao = InMemoryBookReaderSettingsDao()
        val prefsDataStore = ReaderPreferencesDataStore(InMemoryPreferencesDataStore())
        val repo = BookReaderSettingsRepositoryImpl(dao, prefsDataStore)

        // Book 1 customized across every per-book setting
        val book1Custom = BookReaderSettings(
            bookId = 1L,
            colorMode = ReaderColorMode.SEPIA,
            pageFlipStyle = PageFlipStyle.VERTICAL,
            volumeButtonsFlip = true,
            fontSizeSp = 22f,
            fontFamily = ReaderFontFamily.MONOSPACE,
            textDirection = ReaderTextDirection.RTL,
            pageMarginDp = 32,
            progressIndicatorMode = ProgressIndicatorMode.PAGE_NUMBER
        )
        repo.saveSettings(book1Custom)

        // Book 2 has no saved settings yet -> must receive clean defaults, zero leakage from Book 1
        val book2Initial = repo.observeSettings(2L).first()
        assertEquals(2L, book2Initial.bookId)
        assertEquals(ReaderColorMode.FOLLOW_SYSTEM, book2Initial.colorMode)
        assertEquals(PageFlipStyle.HORIZONTAL, book2Initial.pageFlipStyle)
        assertEquals(false, book2Initial.volumeButtonsFlip)
        assertEquals(17f, book2Initial.fontSizeSp)
        assertEquals(ReaderFontFamily.SERIF, book2Initial.fontFamily)
        assertEquals(ReaderTextDirection.SYSTEM, book2Initial.textDirection)
        assertEquals(20, book2Initial.pageMarginDp)
        assertEquals(ProgressIndicatorMode.LINE, book2Initial.progressIndicatorMode)

        // Customize Book 2 differently -> Book 1 must remain untouched
        val book2Custom = BookReaderSettings(
            bookId = 2L,
            colorMode = ReaderColorMode.HIGH_CONTRAST,
            pageFlipStyle = PageFlipStyle.HORIZONTAL,
            volumeButtonsFlip = false,
            fontSizeSp = 14f,
            fontFamily = ReaderFontFamily.SANS_SERIF,
            textDirection = ReaderTextDirection.LTR,
            pageMarginDp = 12,
            progressIndicatorMode = ProgressIndicatorMode.PERCENTAGE
        )
        repo.saveSettings(book2Custom)

        assertEquals(book1Custom, repo.observeSettings(1L).first())
        assertEquals(book2Custom, repo.observeSettings(2L).first())
    }

    @Test
    fun paginator_handlesPortraitLandscapeAndOffsets() {
        val emptyPages = ReaderPaginator.paginate(
            blocks = emptyList(),
            fontSizeSp = 17f,
            pageMarginDp = 20,
            isLandscape = false
        )
        assertEquals(1, emptyPages.size)

        val blocks = (0 until 20).map { i ->
            val start = i * 400L
            ReaderBlockItem(
                id = i,
                chapterIndex = 0,
                block = DocumentBlock(
                    type = BlockType.PARAGRAPH,
                    text = "Paragraph $i " + "word ".repeat(75),
                    startOffset = start
                )
            )
        }

        val portraitPages = ReaderPaginator.paginate(blocks, fontSizeSp = 17f, pageMarginDp = 20, isLandscape = false)
        val landscapePages = ReaderPaginator.paginate(blocks, fontSizeSp = 17f, pageMarginDp = 20, isLandscape = true)

        assertTrue(portraitPages.size > 1)
        assertTrue(landscapePages.size >= portraitPages.size)
        val mappedPage = ReaderPaginator.pageIndexForOffset(portraitPages, offset = 4000L)
        assertTrue(mappedPage in portraitPages.indices)
    }

    private class InMemoryBookReaderSettingsDao : BookReaderSettingsDao {
        private val store = MutableStateFlow<Map<Long, BookReaderSettingsEntity>>(emptyMap())

        override fun observeSettings(bookId: Long): Flow<BookReaderSettingsEntity?> =
            store.map { it[bookId] }

        override suspend fun getSettingsOnce(bookId: Long): BookReaderSettingsEntity? =
            store.value[bookId]

        override suspend fun upsertSettings(entity: BookReaderSettingsEntity) {
            store.value = store.value + (entity.bookId to entity)
        }

        override suspend fun applyFlippingDefaultsToAll(
            pageFlipStyle: String,
            volumeButtonsFlip: Boolean,
            progressIndicatorMode: String
        ) {
            store.value = store.value.mapValues { (_, entity) ->
                entity.copy(
                    pageFlipStyle = pageFlipStyle,
                    volumeButtonsFlip = volumeButtonsFlip,
                    progressIndicatorMode = progressIndicatorMode
                )
            }
        }
    }

    private class InMemoryPreferencesDataStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            val updated = transform(state.value)
            state.value = updated
            return updated
        }
    }
}
