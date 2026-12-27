package com.quillshelf.reader

import android.content.ContextWrapper
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.quillshelf.reader.data.backup.QuillshelfBackupManager
import com.quillshelf.reader.data.local.database.dao.AnnotationDao
import com.quillshelf.reader.data.local.database.dao.BookDao
import com.quillshelf.reader.data.local.database.dao.BookReaderSettingsDao
import com.quillshelf.reader.data.local.database.dao.CollectionDao
import com.quillshelf.reader.data.local.database.dao.DictionaryDao
import com.quillshelf.reader.data.local.database.dao.ReadingProgressDao
import com.quillshelf.reader.data.local.database.entity.AnnotationEntity
import com.quillshelf.reader.data.local.database.entity.BookEntity
import com.quillshelf.reader.data.local.database.entity.BookReaderSettingsEntity
import com.quillshelf.reader.data.local.database.entity.CollectionBookCrossRef
import com.quillshelf.reader.data.local.database.entity.CollectionEntity
import com.quillshelf.reader.data.local.database.entity.DictionaryEntryEntity
import com.quillshelf.reader.data.local.database.entity.ReadingProgressEntity
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.domain.model.AnnotationColor
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.ProgressIndicatorMode
import com.quillshelf.reader.domain.model.ReaderSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class Phase5SettingsAndBackupTest {

    @Test
    fun readerSettings_hasExpectedPhase5Defaults() {
        val defaults = ReaderSettings()

        assertTrue(defaults.autoStartScan)
        assertFalse(defaults.scanHiddenFiles)
        assertTrue(defaults.scanExclusions.isEmpty())
        assertTrue(defaults.autoBackupEnabled)
        assertFalse(defaults.readBookOnStart)
        assertTrue(defaults.defaultFlipAnimation)
        assertFalse(defaults.defaultVolumeButtonsFlip)
        assertFalse(defaults.defaultVerticalFlip)
        assertEquals(ProgressIndicatorMode.LINE, defaults.defaultProgressIndicatorMode)
        assertEquals(
            "https://translate.google.com/?sl=auto&tl=en&text=",
            defaults.translatorBaseUrl
        )
        assertFalse(defaults.useExternalDictionaryApp)
        assertFalse(defaults.fullScreenReading)
        assertFalse(defaults.multiDocumentMode)
        assertEquals(10, defaults.screenOnExtraMinutes)
        assertEquals("system", defaults.interfaceLanguage)
    }

    @Test
    fun backupManager_roundTripsMetadataWithoutBookContents() = runBlocking {
        val tempDir = Files.createTempDirectory("quillshelf_backup_test").toFile()
        try {
            val testContext = object : ContextWrapper(null) {
                override fun getFilesDir(): File = tempDir
            }

            val book = BookEntity(
                id = 10L,
                title = "Sample Novel",
                author = "Author Name",
                filePath = "/storage/emulated/0/Books/sample.epub",
                format = BookFormat.EPUB,
                dateAdded = 1000L,
                fileSizeBytes = 2048L
            )

            val sourceBookDao = InMemoryBookDao(listOf(book))
            val sourceProgressDao = InMemoryReadingProgressDao().apply {
                upsertProgress(
                    ReadingProgressEntity(
                        bookId = 10L,
                        textPosition = "chapter-3",
                        characterOffset = 4200L,
                        percentageComplete = 0.42f,
                        lastReadTimestamp = 5000L
                    )
                )
            }
            val sourceAnnotationDao = InMemoryAnnotationDao().apply {
                upsertAnnotation(
                    AnnotationEntity(
                        id = 1L,
                        bookId = 10L,
                        highlightedText = "Important quote",
                        note = "Remember this",
                        position = "chapter-3:120",
                        color = AnnotationColor.BLUE,
                        timestamp = 6000L
                    )
                )
            }
            val sourceCollectionDao = InMemoryCollectionDao().apply {
                val colId = insertCollection(CollectionEntity(name = "Favorites", createdAt = 7000L))
                addBookToCollection(CollectionBookCrossRef(collectionId = colId, bookId = 10L, addedAt = 7000L))
            }
            val sourceDictionaryDao = InMemoryDictionaryDao().apply {
                upsert(
                    DictionaryEntryEntity(
                        id = 1L,
                        word = "ephemeral",
                        definition = "lasting for a very short time",
                        createdAt = 8000L
                    )
                )
            }

            val sourcePrefs = ReaderPreferencesDataStore(InMemoryPreferencesDataStore())
            val sourceManager = QuillshelfBackupManager(
                context = testContext,
                bookDao = sourceBookDao,
                readingProgressDao = sourceProgressDao,
                annotationDao = sourceAnnotationDao,
                collectionDao = sourceCollectionDao,
                dictionaryDao = sourceDictionaryDao,
                readerPreferencesDataStore = sourcePrefs,
                bookReaderSettingsDao = InMemoryBookReaderSettingsDao()
            )

            val json = sourceManager.buildBackupJson()
            assertTrue(json.contains("/storage/emulated/0/Books/sample.epub"))
            assertTrue(json.contains("Important quote"))
            assertTrue(json.contains("Favorites"))
            assertTrue(json.contains("ephemeral"))
            assertFalse(json.contains("contentBytes"))
            assertFalse(json.contains("binary"))

            val targetBook = book.copy(id = 99L)
            val targetBookDao = InMemoryBookDao(listOf(targetBook))
            val targetProgressDao = InMemoryReadingProgressDao()
            val targetAnnotationDao = InMemoryAnnotationDao()
            val targetCollectionDao = InMemoryCollectionDao()
            val targetDictionaryDao = InMemoryDictionaryDao()

            val targetPrefs = ReaderPreferencesDataStore(InMemoryPreferencesDataStore())
            val targetManager = QuillshelfBackupManager(
                context = testContext,
                bookDao = targetBookDao,
                readingProgressDao = targetProgressDao,
                annotationDao = targetAnnotationDao,
                collectionDao = targetCollectionDao,
                dictionaryDao = targetDictionaryDao,
                readerPreferencesDataStore = targetPrefs,
                bookReaderSettingsDao = InMemoryBookReaderSettingsDao()
            )

            val restoredCount = targetManager.importBackupFromJson(json)
            assertTrue(restoredCount >= 5)

            val restoredProgress = targetProgressDao.observeProgress(99L).first()
            assertEquals("chapter-3", restoredProgress?.textPosition)
            assertEquals(4200L, restoredProgress?.characterOffset)

            val restoredAnnotations = targetAnnotationDao.observeAnnotationsForBook(99L).first()
            assertEquals(1, restoredAnnotations.size)
            assertEquals("Important quote", restoredAnnotations.first().highlightedText)
            assertEquals("Remember this", restoredAnnotations.first().note)

            val restoredCollections = targetCollectionDao.observeAllCollections().first()
            assertEquals(1, restoredCollections.size)
            assertEquals("Favorites", restoredCollections.first().name)

            val restoredDictionary = targetDictionaryDao.getAllOnce()
            assertEquals(1, restoredDictionary.size)
            assertEquals("ephemeral", restoredDictionary.first().word)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun backupRestore_matchesCrossDeviceByHashThenNameAndSize() = runBlocking {
        val tempDir = Files.createTempDirectory("quillshelf-backup-v2-test").toFile()
        try {
            val testContext = object : ContextWrapper(null) {
                override fun getFilesDir(): File = tempDir
            }
            val bookByHash = BookEntity(
                id = 1L,
                title = "Hash Book",
                filePath = "/storage/emulated/0/OldFolder/book_a.epub",
                format = BookFormat.EPUB,
                dateAdded = 1000L,
                fileSizeBytes = 12345L,
                contentHash = "abc123def456"
            )
            val bookByNameSize = BookEntity(
                id = 2L,
                title = "NameSize Book",
                filePath = "/storage/emulated/0/OldFolder/book_b.pdf",
                format = BookFormat.PDF,
                dateAdded = 1000L,
                fileSizeBytes = 67890L,
                contentHash = null
            )

            val sourceProgress = InMemoryReadingProgressDao().apply {
                upsertProgress(
                    ReadingProgressEntity(
                        bookId = 1L,
                        textPosition = "chapter-5",
                        characterOffset = 900L,
                        percentageComplete = 0.55f,
                        lastReadTimestamp = 2000L
                    )
                )
                upsertProgress(
                    ReadingProgressEntity(
                        bookId = 2L,
                        textPosition = "pdf_page:12",
                        characterOffset = 0L,
                        percentageComplete = 0.30f,
                        lastReadTimestamp = 3000L
                    )
                )
            }
            val sourceManager = QuillshelfBackupManager(
                context = testContext,
                bookDao = InMemoryBookDao(listOf(bookByHash, bookByNameSize)),
                readingProgressDao = sourceProgress,
                annotationDao = InMemoryAnnotationDao(),
                collectionDao = InMemoryCollectionDao(),
                dictionaryDao = InMemoryDictionaryDao(),
                readerPreferencesDataStore = ReaderPreferencesDataStore(InMemoryPreferencesDataStore()),
                bookReaderSettingsDao = InMemoryBookReaderSettingsDao()
            )
            val json = sourceManager.buildBackupJson()

            val relocatedHashBook = bookByHash.copy(
                id = 10L,
                filePath = "/storage/emulated/0/NewDevice/renamed_copy.epub"
            )
            val relocatedNameSizeBook = bookByNameSize.copy(
                id = 20L,
                filePath = "/storage/emulated/0/NewDevice/book_b.pdf"
            )
            val targetProgress = InMemoryReadingProgressDao()
            val targetManager = QuillshelfBackupManager(
                context = testContext,
                bookDao = InMemoryBookDao(listOf(relocatedHashBook, relocatedNameSizeBook)),
                readingProgressDao = targetProgress,
                annotationDao = InMemoryAnnotationDao(),
                collectionDao = InMemoryCollectionDao(),
                dictionaryDao = InMemoryDictionaryDao(),
                readerPreferencesDataStore = ReaderPreferencesDataStore(InMemoryPreferencesDataStore()),
                bookReaderSettingsDao = InMemoryBookReaderSettingsDao()
            )

            val restored = targetManager.importBackupFromJson(json)
            assertEquals(2, restored)
            assertEquals("chapter-5", targetProgress.observeProgress(10L).first()?.textPosition)
            assertEquals("pdf_page:12", targetProgress.observeProgress(20L).first()?.textPosition)
        } finally {
            tempDir.deleteRecursively()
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

    private class InMemoryBookDao(initial: List<BookEntity> = emptyList()) : BookDao {
        private val books = MutableStateFlow(initial)
        override fun observeAllBooks(): Flow<List<BookEntity>> = books
        override fun observeTrashedBooks(): Flow<List<BookEntity>> = MutableStateFlow(emptyList())
        override fun observeBookById(id: Long): Flow<BookEntity?> = books.map { list -> list.find { it.id == id } }
        override fun observeBookCount(): Flow<Int> = books.map { it.size }
        override suspend fun getAllBooksOnce(): List<BookEntity> = books.value
        override suspend fun getBookByFilePath(filePath: String): BookEntity? =
            books.value.find { it.filePath == filePath }
        override suspend fun insertBooks(books: List<BookEntity>): List<Long> = emptyList()
        override suspend fun updateBooks(books: List<BookEntity>) {}
        override suspend fun updateBookError(bookId: Long, error: String?) {}
        override suspend fun setFavorite(bookId: Long, isFavorite: Boolean) {}
        override suspend fun setToRead(bookId: Long, toRead: Boolean) {}
        override suspend fun setHaveRead(bookId: Long, haveRead: Boolean) {}
        override suspend fun clearAllFavorites() {}
        override suspend fun clearAllToRead() {}
        override suspend fun clearAllHaveRead() {}
        override suspend fun deleteBookById(bookId: Long) {}
        override suspend fun updateBookMetadata(bookId: Long, titleOverride: String?, author: String?, series: String?) {}
        override suspend fun deleteByFilePaths(filePaths: List<String>) {}
        override suspend fun deleteAll() { books.value = emptyList() }
    }

    private class InMemoryReadingProgressDao : ReadingProgressDao {
        private val store = MutableStateFlow<Map<Long, ReadingProgressEntity>>(emptyMap())
        override fun observeProgress(bookId: Long): Flow<ReadingProgressEntity?> = store.map { it[bookId] }
        override fun observeRecentlyRead(limit: Int): Flow<List<ReadingProgressEntity>> =
            store.map { it.values.sortedByDescending { p -> p.lastReadTimestamp }.take(limit) }
        override fun observeAllProgress(): Flow<List<ReadingProgressEntity>> =
            store.map { it.values.sortedByDescending { p -> p.lastReadTimestamp } }
        override fun observeProgressCount(): Flow<Int> = store.map { it.size }
        override suspend fun upsertProgress(progress: ReadingProgressEntity) {
            store.value = store.value + (progress.bookId to progress)
        }
        override suspend fun deleteProgress(bookId: Long) {
            store.value = store.value - bookId
        }
    }

    private class InMemoryAnnotationDao : AnnotationDao {
        private var nextId = 1L
        private val store = MutableStateFlow<List<AnnotationEntity>>(emptyList())
        override fun observeAnnotationsForBook(bookId: Long): Flow<List<AnnotationEntity>> =
            store.map { list -> list.filter { it.bookId == bookId } }
        override fun observeAnnotationsForChapter(chapterId: Long): Flow<List<AnnotationEntity>> =
            store.map { list -> list.filter { it.chapterId == chapterId } }
        override fun observeAnnotationCount(): Flow<Int> = store.map { it.size }
        override suspend fun upsertAnnotation(annotation: AnnotationEntity): Long {
            val id = if (annotation.id == 0L) nextId++ else annotation.id
            store.value = store.value.filterNot { it.id == id } + annotation.copy(id = id)
            return id
        }
        override suspend fun deleteAnnotation(id: Long) {
            store.value = store.value.filterNot { it.id == id }
        }
    }

    private class InMemoryCollectionDao : CollectionDao {
        private var nextId = 1L
        private val collections = MutableStateFlow<List<CollectionEntity>>(emptyList())
        private val crossRefs = MutableStateFlow<List<CollectionBookCrossRef>>(emptyList())

        override fun observeAllCollections(): Flow<List<CollectionEntity>> = collections
        override suspend fun getCollectionByNameIgnoreCase(name: String): CollectionEntity? =
            collections.value.firstOrNull { it.name.equals(name, ignoreCase = true) }
        override fun observeBooksInCollection(collectionId: Long): Flow<List<BookEntity>> =
            crossRefs.map { refs ->
                refs.filter { it.collectionId == collectionId }.map { ref ->
                    BookEntity(
                        id = ref.bookId,
                        title = "Book ${ref.bookId}",
                        filePath = "/storage/emulated/0/Books/sample.epub",
                        format = BookFormat.EPUB,
                        dateAdded = 0L
                    )
                }
            }
        override fun observeCollectionsForBook(bookId: Long): Flow<List<CollectionEntity>> =
            MutableStateFlow(emptyList())
        override suspend fun insertCollection(collection: CollectionEntity): Long {
            val id = if (collection.id == 0L) nextId++ else collection.id
            collections.value = collections.value + collection.copy(id = id)
            return id
        }
        override suspend fun renameCollection(collectionId: Long, newName: String) {}
        override suspend fun deleteCollection(collectionId: Long) {}
        override suspend fun addBookToCollection(crossRef: CollectionBookCrossRef) {
            crossRefs.value = crossRefs.value + crossRef
        }
        override suspend fun removeBookFromCollection(collectionId: Long, bookId: Long) {}
    }

    private class InMemoryDictionaryDao : DictionaryDao {
        private var nextId = 1L
        private val entries = MutableStateFlow<List<DictionaryEntryEntity>>(emptyList())
        override fun observeAll(): Flow<List<DictionaryEntryEntity>> = entries
        override suspend fun getAllOnce(): List<DictionaryEntryEntity> = entries.value
        override suspend fun getByWord(word: String): DictionaryEntryEntity? =
            entries.value.find { it.word == word }
        override suspend fun upsert(entity: DictionaryEntryEntity) {
            val id = if (entity.id == 0L) nextId++ else entity.id
            entries.value = entries.value.filterNot { it.id == id || it.word == entity.word } +
                entity.copy(id = id)
        }
        override suspend fun deleteById(id: Long) {
            entries.value = entries.value.filterNot { it.id == id }
        }
        override suspend fun deleteAll() {
            entries.value = emptyList()
        }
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
}
