package com.quillshelf.reader.data.backup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.room.withTransaction
import com.quillshelf.reader.data.local.database.QuillshelfDatabase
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
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URLDecoder
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QuillshelfBackupManager private constructor(
    private val context: Context,
    private val bookDao: BookDao,
    private val readingProgressDao: ReadingProgressDao,
    private val annotationDao: AnnotationDao,
    private val collectionDao: CollectionDao,
    private val dictionaryDao: DictionaryDao,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore,
    private val bookReaderSettingsDao: BookReaderSettingsDao,
    private val database: QuillshelfDatabase?,
    @Suppress("UNUSED_PARAMETER") marker: Unit
) {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        bookDao: BookDao,
        readingProgressDao: ReadingProgressDao,
        annotationDao: AnnotationDao,
        collectionDao: CollectionDao,
        dictionaryDao: DictionaryDao,
        readerPreferencesDataStore: ReaderPreferencesDataStore,
        bookReaderSettingsDao: BookReaderSettingsDao,
        database: QuillshelfDatabase
    ) : this(
        context = context,
        bookDao = bookDao,
        readingProgressDao = readingProgressDao,
        annotationDao = annotationDao,
        collectionDao = collectionDao,
        dictionaryDao = dictionaryDao,
        readerPreferencesDataStore = readerPreferencesDataStore,
        bookReaderSettingsDao = bookReaderSettingsDao,
        database = database,
        marker = Unit
    )

    constructor(
        context: Context,
        bookDao: BookDao,
        readingProgressDao: ReadingProgressDao,
        annotationDao: AnnotationDao,
        collectionDao: CollectionDao,
        dictionaryDao: DictionaryDao,
        readerPreferencesDataStore: ReaderPreferencesDataStore,
        bookReaderSettingsDao: BookReaderSettingsDao
    ) : this(
        context = context,
        bookDao = bookDao,
        readingProgressDao = readingProgressDao,
        annotationDao = annotationDao,
        collectionDao = collectionDao,
        dictionaryDao = dictionaryDao,
        readerPreferencesDataStore = readerPreferencesDataStore,
        bookReaderSettingsDao = bookReaderSettingsDao,
        database = null,
        marker = Unit
    )

    private fun extractDisplayFileName(filePath: String): String {
        if (filePath.startsWith("content://", ignoreCase = true)) {
            val withoutQuery = filePath.substringBefore('?').substringBefore('#')
            val decoded = runCatching {
                URLDecoder.decode(withoutQuery, Charsets.UTF_8.name())
            }.getOrDefault(withoutQuery)
            return decoded.substringAfterLast('/').substringAfterLast(':')
        }
        return File(filePath).name
    }

    fun autoBackupFile(): File = File(context.filesDir, AUTO_BACKUP_RELATIVE_PATH)

    fun hasAutoBackupFile(): Boolean {
        val file = autoBackupFile()
        return file.exists() && file.length() > 0L
    }

    suspend fun markAutoBackupPromptDismissed() {
        readerPreferencesDataStore.markAutoBackupPromptDismissed(true)
    }

    suspend fun hasRestorableData(): Boolean {
        if (readingProgressDao.observeProgressCount().first() > 0) return true
        if (annotationDao.observeAnnotationCount().first() > 0) return true
        if (collectionDao.observeAllCollections().first().isNotEmpty()) return true
        if (dictionaryDao.getAllOnce().isNotEmpty()) return true
        val books = bookDao.getAllBooksOnce()
        val hasFlagsOrOverrides = books.any { book ->
            book.isFavorite ||
                book.toRead ||
                book.haveRead ||
                !book.titleOverride.isNullOrBlank() ||
                !book.author.isNullOrBlank() ||
                !book.series.isNullOrBlank()
        }
        if (hasFlagsOrOverrides) return true
        val hasBookSettings = books.any { book ->
            bookReaderSettingsDao.getSettingsOnce(book.id) != null
        }
        return hasBookSettings
    }

    suspend fun shouldPromptRestoreOnLaunch(): Boolean = withContext(Dispatchers.IO) {
        if (readerPreferencesDataStore.isAutoBackupPromptDismissed.first()) return@withContext false
        if (hasRestorableData()) return@withContext false
        val backupJson = readAvailableAutoBackupJson() ?: return@withContext false
        countRestorableItemsInJson(backupJson) > 0
    }

    suspend fun buildBackupJson(): String {
        val books = bookDao.getAllBooksOnce()

        val progressArray = JSONArray()
        val annotationsArray = JSONArray()
        for (book in books) {
            val fileName = extractDisplayFileName(book.filePath)
            val progress = readingProgressDao.observeProgress(book.id).first()
            if (progress != null) {
                progressArray.put(
                    JSONObject().apply {
                        put("filePath", book.filePath)
                        if (!book.contentHash.isNullOrBlank()) {
                            put("contentHash", book.contentHash)
                        }
                        put("fileName", fileName)
                        put("fileSizeBytes", book.fileSizeBytes)
                        put("textPosition", progress.textPosition)
                        put("characterOffset", progress.characterOffset)
                        put("percentageComplete", progress.percentageComplete.toDouble())
                        put("lastReadTimestamp", progress.lastReadTimestamp)
                    }
                )
            }

            val annotations = annotationDao.observeAnnotationsForBook(book.id).first()
            for (annotation in annotations) {
                annotationsArray.put(
                    JSONObject().apply {
                        put("filePath", book.filePath)
                        if (!book.contentHash.isNullOrBlank()) {
                            put("contentHash", book.contentHash)
                        }
                        put("fileName", fileName)
                        put("fileSizeBytes", book.fileSizeBytes)
                        put("highlightedText", annotation.highlightedText)
                        if (annotation.note != null) {
                            put("note", annotation.note)
                        }
                        put("position", annotation.position)
                        put("color", annotation.color.name)
                        put("timestamp", annotation.timestamp)
                    }
                )
            }
        }

        val collectionsArray = JSONArray()
        val collections = collectionDao.observeAllCollections().first()
        for (collection in collections) {
            val memberBooks = collectionDao.observeBooksInCollection(collection.id).first()
            val memberPaths = JSONArray().apply {
                memberBooks.forEach { put(it.filePath) }
            }
            val memberEntries = JSONArray().apply {
                memberBooks.forEach { member ->
                    put(
                        JSONObject().apply {
                            put("filePath", member.filePath)
                            if (!member.contentHash.isNullOrBlank()) {
                                put("contentHash", member.contentHash)
                            }
                            put("fileName", extractDisplayFileName(member.filePath))
                            put("fileSizeBytes", member.fileSizeBytes)
                        }
                    )
                }
            }
            collectionsArray.put(
                JSONObject().apply {
                    put("name", collection.name)
                    put("createdAt", collection.createdAt)
                    put("bookFilePaths", memberPaths)
                    put("bookMembers", memberEntries)
                }
            )
        }

        val dictionaryArray = JSONArray()
        val dictionaryEntries = dictionaryDao.getAllOnce()
        for (entry in dictionaryEntries) {
            dictionaryArray.put(
                JSONObject().apply {
                    put("word", entry.word)
                    if (entry.definition != null) {
                        put("definition", entry.definition)
                    }
                    put("createdAt", entry.createdAt)
                }
            )
        }

        val bookFlagsArray = JSONArray()
        val bookSettingsArray = JSONArray()
        for (book in books) {
            val fileName = extractDisplayFileName(book.filePath)
            if (
                book.isFavorite ||
                book.toRead ||
                book.haveRead ||
                !book.titleOverride.isNullOrBlank() ||
                !book.author.isNullOrBlank() ||
                !book.series.isNullOrBlank()
            ) {
                bookFlagsArray.put(
                    JSONObject().apply {
                        put("filePath", book.filePath)
                        if (!book.contentHash.isNullOrBlank()) {
                            put("contentHash", book.contentHash)
                        }
                        put("fileName", fileName)
                        put("fileSizeBytes", book.fileSizeBytes)
                        put("isFavorite", book.isFavorite)
                        put("toRead", book.toRead)
                        put("haveRead", book.haveRead)
                        if (book.titleOverride != null) put("titleOverride", book.titleOverride)
                        if (book.author != null) put("author", book.author)
                        if (book.series != null) put("series", book.series)
                    }
                )
            }
            val settings = bookReaderSettingsDao.getSettingsOnce(book.id)
            if (settings != null) {
                bookSettingsArray.put(
                    JSONObject().apply {
                        put("filePath", book.filePath)
                        if (!book.contentHash.isNullOrBlank()) {
                            put("contentHash", book.contentHash)
                        }
                        put("fileName", fileName)
                        put("fileSizeBytes", book.fileSizeBytes)
                        put("colorMode", settings.colorMode)
                        put("pageFlipStyle", settings.pageFlipStyle)
                        put("volumeButtonsFlip", settings.volumeButtonsFlip)
                        put("fontSizeSp", settings.fontSizeSp.toDouble())
                        put("fontFamily", settings.fontFamily)
                        put("textDirection", settings.textDirection)
                        put("pageMarginDp", settings.pageMarginDp)
                        put("progressIndicatorMode", settings.progressIndicatorMode)
                    }
                )
            }
        }

        return JSONObject().apply {
            put("schemaVersion", BACKUP_SCHEMA_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("readingProgress", progressArray)
            put("annotations", annotationsArray)
            put("collections", collectionsArray)
            put("dictionaryEntries", dictionaryArray)
            put("bookFlags", bookFlagsArray)
            put("bookReaderSettings", bookSettingsArray)
        }.toString(2)
    }

    suspend fun createAutoBackup(skipIfEmpty: Boolean = false): File = withContext(Dispatchers.IO) {
        val file = autoBackupFile()
        if (skipIfEmpty && !hasRestorableData()) {
            return@withContext file
        }
        val json = buildBackupJson()
        val parentDir = file.parentFile?.apply { mkdirs() }
        val tempFile = File(parentDir, "${file.name}.tmp")
        try {
            tempFile.outputStream().use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
                runCatching { out.fd.sync() }
            }
            if (!tempFile.renameTo(file)) {
                tempFile.copyTo(file, overwrite = true)
                tempFile.delete()
            }
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }

        val folderUriRaw = runCatching {
            readerPreferencesDataStore.settings.first().backupFolderUri
        }.getOrNull()
        if (!folderUriRaw.isNullOrBlank()) {
            val wroteToFolder = writeBackupToFolderUri(Uri.parse(folderUriRaw), json)
            if (!wroteToFolder) {
                throw IOException(
                    "Saved local backup, but failed to write to the selected backup folder. Check folder permissions."
                )
            }
        }
        file
    }

    private fun readBoundedUtf8(stream: InputStream): String? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0L
        while (true) {
            val read = stream.read(buffer)
            if (read <= 0) break
            total += read
            if (total > MAX_BACKUP_JSON_BYTES) return null
            out.write(buffer, 0, read)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private suspend fun readAvailableAutoBackupJson(): String? {
        val file = autoBackupFile()
        if (file.exists() && file.length() in 1L..MAX_BACKUP_JSON_BYTES) {
            runCatching { file.inputStream().use { readBoundedUtf8(it) } }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.let { return it }
        }
        val folderUriRaw = runCatching {
            readerPreferencesDataStore.settings.first().backupFolderUri
        }.getOrNull()
        if (!folderUriRaw.isNullOrBlank()) {
            return readBackupFromFolderUri(Uri.parse(folderUriRaw))
        }
        return null
    }

    private fun readBackupFromFolderUri(treeUri: Uri): String? = runCatching {
        val treeDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@runCatching null
        val backupDoc = treeDoc.findFile(AUTO_BACKUP_FILE_NAME) ?: return@runCatching null
        if (backupDoc.length() > MAX_BACKUP_JSON_BYTES) return@runCatching null
        context.contentResolver.openInputStream(backupDoc.uri)?.use { stream ->
            readBoundedUtf8(stream)
        }?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun countRestorableItemsInJson(json: String): Int {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return 0
        return listOf(
            "readingProgress",
            "annotations",
            "collections",
            "dictionaryEntries",
            "bookFlags",
            "bookReaderSettings"
        ).sumOf { key -> root.optJSONArray(key)?.length() ?: 0 }
    }

    private fun writeBackupToFolderUri(treeUri: Uri, json: String): Boolean = runCatching {
        val treeDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@runCatching false
        if (!treeDoc.canWrite()) return@runCatching false
        val targetDoc = treeDoc.findFile(AUTO_BACKUP_FILE_NAME)
            ?: treeDoc.createFile("application/json", AUTO_BACKUP_FILE_NAME)
            ?: return@runCatching false
        context.contentResolver.openOutputStream(targetDoc.uri, "wt")?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
        } != null
    }.getOrDefault(false)

    suspend fun exportBackupToUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val json = buildBackupJson()
            val stream = try {
                context.contentResolver.openOutputStream(uri, "wt")
            } catch (_: IllegalArgumentException) {
                context.contentResolver.openOutputStream(uri, "w")
            } ?: return@withContext false
            stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            true
        }.getOrDefault(false)
    }

    suspend fun importBackupFromJson(json: String): Int {
        if (json.isBlank() || json.length.toLong() > MAX_BACKUP_JSON_BYTES) return -1
        if (json.length.toLong() > MAX_BACKUP_JSON_BYTES / 3L &&
            json.toByteArray(Charsets.UTF_8).size.toLong() > MAX_BACKUP_JSON_BYTES
        ) {
            return -1
        }
        val root = try {
            JSONObject(json)
        } catch (_: JSONException) {
            return -1
        }
        val orderedBooks = bookDao.getAllBooksOnce().sortedBy { it.id }
        val booksByPath = orderedBooks.associateBy { it.filePath }
        val booksByHash = orderedBooks
            .filter { !it.contentHash.isNullOrBlank() }
            .groupBy { it.contentHash!!.lowercase() }
            .mapValues { it.value.first() }
        val booksByNameAndSize = orderedBooks
            .filter { it.fileSizeBytes > 0L }
            .groupBy { extractDisplayFileName(it.filePath).lowercase() to it.fileSizeBytes }
            .mapValues { it.value.first() }

        fun resolveBook(
            filePath: String,
            contentHash: String?,
            fileName: String?,
            fileSizeBytes: Long
        ): BookEntity? {
            if (filePath.isNotBlank()) {
                booksByPath[filePath]?.let { return it }
            }
            if (!contentHash.isNullOrBlank()) {
                booksByHash[contentHash.lowercase()]?.let { return it }
            }
            val effectiveName = fileName?.takeIf { it.isNotBlank() }
                ?: filePath.takeIf { it.isNotBlank() }?.let { extractDisplayFileName(it) }
            if (!effectiveName.isNullOrBlank() && fileSizeBytes > 0L) {
                booksByNameAndSize[effectiveName.lowercase() to fileSizeBytes]?.let { return it }
            }
            return null
        }

        suspend fun runImport(): Int {
            var restoredCount = 0

        val progressArray = root.optJSONArray("readingProgress")
        if (progressArray != null) {
            for (i in 0 until progressArray.length()) {
                val obj = progressArray.optJSONObject(i) ?: continue
                val book = resolveBook(
                    filePath = obj.optString("filePath", ""),
                    contentHash = obj.optString("contentHash", "").takeIf { it.isNotBlank() },
                    fileName = obj.optString("fileName", "").takeIf { it.isNotBlank() },
                    fileSizeBytes = obj.optLong("fileSizeBytes", 0L)
                ) ?: continue
                val textPosition = obj.optString("textPosition", "")
                val characterOffset = obj.optLong("characterOffset", 0L)
                val percentageComplete = obj.optDouble("percentageComplete", 0.0).toFloat()
                val lastReadTimestamp = obj.optLong("lastReadTimestamp", System.currentTimeMillis())
                val existingProgress = readingProgressDao.observeProgress(book.id).first()
                if (existingProgress != null && existingProgress.lastReadTimestamp > lastReadTimestamp) {
                    continue
                }
                readingProgressDao.upsertProgress(
                    ReadingProgressEntity(
                        bookId = book.id,
                        textPosition = textPosition,
                        characterOffset = characterOffset,
                        percentageComplete = percentageComplete,
                        lastReadTimestamp = lastReadTimestamp
                    )
                )
                restoredCount++
            }
        }

        val annotationsArray = root.optJSONArray("annotations")
        if (annotationsArray != null) {
            val existingByBookId = mutableMapOf<Long, MutableList<AnnotationEntity>>()
            for (i in 0 until annotationsArray.length()) {
                val obj = annotationsArray.optJSONObject(i) ?: continue
                val book = resolveBook(
                    filePath = obj.optString("filePath", ""),
                    contentHash = obj.optString("contentHash", "").takeIf { it.isNotBlank() },
                    fileName = obj.optString("fileName", "").takeIf { it.isNotBlank() },
                    fileSizeBytes = obj.optLong("fileSizeBytes", 0L)
                ) ?: continue
                val highlightedText = obj.optString("highlightedText", "")
                val position = obj.optString("position", "")
                val note = if (obj.has("note") && !obj.isNull("note")) obj.getString("note") else null
                val colorName = obj.optString("color", AnnotationColor.YELLOW.name)
                val color = runCatching { AnnotationColor.valueOf(colorName) }
                    .getOrDefault(AnnotationColor.YELLOW)
                val timestamp = obj.optLong("timestamp", System.currentTimeMillis())

                val existing = existingByBookId.getOrPut(book.id) {
                    annotationDao.observeAnnotationsForBook(book.id).first().toMutableList()
                }
                val duplicate = existing.any {
                    it.position == position &&
                        it.highlightedText == highlightedText &&
                        it.note == note &&
                        it.timestamp == timestamp
                }
                if (!duplicate) {
                    val entity = AnnotationEntity(
                        bookId = book.id,
                        chapterId = null,
                        highlightedText = highlightedText,
                        note = note,
                        position = position,
                        color = color,
                        timestamp = timestamp
                    )
                    annotationDao.upsertAnnotation(entity)
                    existing.add(entity)
                    restoredCount++
                }
            }
        }

        val collectionsArray = root.optJSONArray("collections")
        if (collectionsArray != null) {
            val existingCollections = collectionDao.observeAllCollections().first()
                .associateBy { it.name.lowercase() }
                .toMutableMap()
            for (i in 0 until collectionsArray.length()) {
                val obj = collectionsArray.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isEmpty()) continue
                val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                val existing = existingCollections[name.lowercase()]
                val collectionId = if (existing != null) {
                    existing.id
                } else {
                    val newId = collectionDao.insertCollection(
                        CollectionEntity(name = name, createdAt = createdAt)
                    )
                    existingCollections[name.lowercase()] = CollectionEntity(
                        id = newId,
                        name = name,
                        createdAt = createdAt
                    )
                    restoredCount++
                    newId
                }

                val existingMemberIds = collectionDao.observeBooksInCollection(collectionId).first()
                    .map { it.id }
                    .toMutableSet()

                val memberObjects = obj.optJSONArray("bookMembers")
                if (memberObjects != null) {
                    for (j in 0 until memberObjects.length()) {
                        val m = memberObjects.optJSONObject(j) ?: continue
                        val book = resolveBook(
                            filePath = m.optString("filePath", ""),
                            contentHash = m.optString("contentHash", "").takeIf { it.isNotBlank() },
                            fileName = m.optString("fileName", "").takeIf { it.isNotBlank() },
                            fileSizeBytes = m.optLong("fileSizeBytes", 0L)
                        ) ?: continue
                        if (existingMemberIds.add(book.id)) {
                            collectionDao.addBookToCollection(
                                CollectionBookCrossRef(
                                    collectionId = collectionId,
                                    bookId = book.id,
                                    addedAt = createdAt
                                )
                            )
                            restoredCount++
                        }
                    }
                } else {
                    val memberPaths = obj.optJSONArray("bookFilePaths")
                    if (memberPaths != null) {
                        for (j in 0 until memberPaths.length()) {
                            val path = memberPaths.optString(j, "")
                            val book = booksByPath[path] ?: continue
                            if (existingMemberIds.add(book.id)) {
                                collectionDao.addBookToCollection(
                                    CollectionBookCrossRef(
                                        collectionId = collectionId,
                                        bookId = book.id,
                                        addedAt = createdAt
                                    )
                                )
                                restoredCount++
                            }
                        }
                    }
                }
            }
        }

        val dictionaryArray = root.optJSONArray("dictionaryEntries")
        if (dictionaryArray != null) {
            for (i in 0 until dictionaryArray.length()) {
                val obj = dictionaryArray.optJSONObject(i) ?: continue
                val word = obj.optString("word", "").trim()
                if (word.isEmpty()) continue
                val definition = if (obj.has("definition") && !obj.isNull("definition")) {
                    obj.getString("definition").trim().takeIf { it.isNotEmpty() }
                } else {
                    null
                }
                val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                val existing = dictionaryDao.getByWord(word)
                dictionaryDao.upsert(
                    DictionaryEntryEntity(
                        id = existing?.id ?: 0L,
                        word = existing?.word ?: word,
                        definition = definition ?: existing?.definition,
                        createdAt = existing?.createdAt ?: createdAt
                    )
                )
                restoredCount++
            }
        }

        val bookFlagsArray = root.optJSONArray("bookFlags")
        if (bookFlagsArray != null) {
            for (i in 0 until bookFlagsArray.length()) {
                val obj = bookFlagsArray.optJSONObject(i) ?: continue
                val book = resolveBook(
                    filePath = obj.optString("filePath", ""),
                    contentHash = obj.optString("contentHash", "").takeIf { it.isNotBlank() },
                    fileName = obj.optString("fileName", "").takeIf { it.isNotBlank() },
                    fileSizeBytes = obj.optLong("fileSizeBytes", 0L)
                ) ?: continue
                var applied = false
                if (obj.optBoolean("isFavorite", false) && !book.isFavorite) {
                    bookDao.setFavorite(book.id, true)
                    applied = true
                }
                if (obj.optBoolean("toRead", false) && !book.toRead) {
                    bookDao.setToRead(book.id, true)
                    applied = true
                }
                if (obj.optBoolean("haveRead", false) && !book.haveRead) {
                    bookDao.setHaveRead(book.id, true)
                    applied = true
                }
                val backupTitleOverride = if (obj.has("titleOverride") && !obj.isNull("titleOverride")) {
                    obj.getString("titleOverride").trim().takeIf { it.isNotEmpty() }
                } else null
                val backupAuthor = if (obj.has("author") && !obj.isNull("author")) {
                    obj.getString("author").trim().takeIf { it.isNotEmpty() }
                } else null
                val backupSeries = if (obj.has("series") && !obj.isNull("series")) {
                    obj.getString("series").trim().takeIf { it.isNotEmpty() }
                } else null

                val mergedTitle = backupTitleOverride ?: book.titleOverride
                val mergedAuthor = backupAuthor ?: book.author
                val mergedSeries = backupSeries ?: book.series
                if (
                    mergedTitle != book.titleOverride ||
                    mergedAuthor != book.author ||
                    mergedSeries != book.series
                ) {
                    bookDao.updateBookMetadata(book.id, mergedTitle, mergedAuthor, mergedSeries)
                    applied = true
                }
                if (applied) {
                    restoredCount++
                }
            }
        }

        val bookSettingsArray = root.optJSONArray("bookReaderSettings")
        if (bookSettingsArray != null) {
            for (i in 0 until bookSettingsArray.length()) {
                val obj = bookSettingsArray.optJSONObject(i) ?: continue
                val book = resolveBook(
                    filePath = obj.optString("filePath", ""),
                    contentHash = obj.optString("contentHash", "").takeIf { it.isNotBlank() },
                    fileName = obj.optString("fileName", "").takeIf { it.isNotBlank() },
                    fileSizeBytes = obj.optLong("fileSizeBytes", 0L)
                ) ?: continue
                val existing = bookReaderSettingsDao.getSettingsOnce(book.id)
                bookReaderSettingsDao.upsertSettings(
                    BookReaderSettingsEntity(
                        bookId = book.id,
                        colorMode = obj.optString("colorMode", existing?.colorMode ?: "DAY"),
                        pageFlipStyle = obj.optString("pageFlipStyle", existing?.pageFlipStyle ?: "HORIZONTAL"),
                        volumeButtonsFlip = obj.optBoolean("volumeButtonsFlip", existing?.volumeButtonsFlip ?: false),
                        fontSizeSp = obj.optDouble("fontSizeSp", existing?.fontSizeSp?.toDouble() ?: 17.0).toFloat(),
                        fontFamily = obj.optString("fontFamily", existing?.fontFamily ?: "SERIF"),
                        textDirection = obj.optString("textDirection", existing?.textDirection ?: "LTR"),
                        pageMarginDp = obj.optInt("pageMarginDp", existing?.pageMarginDp ?: 16),
                        progressIndicatorMode = obj.optString(
                            "progressIndicatorMode",
                            existing?.progressIndicatorMode ?: "LINE"
                        )
                    )
                )
                restoredCount++
            }
        }

            return restoredCount
        }

        return if (database != null) {
            database.withTransaction { runImport() }
        } else {
            runImport()
        }
    }

    suspend fun importBackupFromUri(uri: Uri): Int = withContext(Dispatchers.IO) {
        val json = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                readBoundedUtf8(stream)
            }
        }.getOrNull() ?: return@withContext -1
        importBackupFromJson(json)
    }

    suspend fun importAutoBackup(): Int = withContext(Dispatchers.IO) {
        val json = readAvailableAutoBackupJson() ?: return@withContext 0
        importBackupFromJson(json)
    }

    companion object {
        const val BACKUP_SCHEMA_VERSION = 3
        const val MAX_BACKUP_JSON_BYTES = 25L * 1024L * 1024L // 25 MB
        const val AUTO_BACKUP_FILE_NAME = "quillshelf_auto_backup.json"
        const val AUTO_BACKUP_RELATIVE_PATH = "backups/quillshelf_auto_backup.json"
    }
}
