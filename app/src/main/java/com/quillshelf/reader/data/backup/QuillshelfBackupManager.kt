package com.quillshelf.reader.data.backup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.quillshelf.reader.data.local.database.dao.AnnotationDao
import com.quillshelf.reader.data.local.database.dao.BookDao
import com.quillshelf.reader.data.local.database.dao.CollectionDao
import com.quillshelf.reader.data.local.database.dao.DictionaryDao
import com.quillshelf.reader.data.local.database.dao.ReadingProgressDao
import com.quillshelf.reader.data.local.database.entity.AnnotationEntity
import com.quillshelf.reader.data.local.database.entity.BookEntity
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
import org.json.JSONObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QuillshelfBackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bookDao: BookDao,
    private val readingProgressDao: ReadingProgressDao,
    private val annotationDao: AnnotationDao,
    private val collectionDao: CollectionDao,
    private val dictionaryDao: DictionaryDao,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore
) {

    fun autoBackupFile(): File = File(context.filesDir, AUTO_BACKUP_RELATIVE_PATH)

    fun hasAutoBackupFile(): Boolean {
        val file = autoBackupFile()
        return file.exists() && file.length() > 0L
    }

    suspend fun shouldPromptRestoreOnLaunch(): Boolean {
        if (!hasAutoBackupFile()) return false
        val hasProgress = readingProgressDao.observeProgressCount().first() > 0
        val hasAnnotations = annotationDao.observeAnnotationCount().first() > 0
        val hasCollections = collectionDao.observeAllCollections().first().isNotEmpty()
        val hasDictionary = dictionaryDao.getAllOnce().isNotEmpty()
        return !hasProgress && !hasAnnotations && !hasCollections && !hasDictionary
    }

    suspend fun buildBackupJson(): String {
        val books = bookDao.getAllBooksOnce()

        val progressArray = JSONArray()
        val annotationsArray = JSONArray()
        for (book in books) {
            val fileName = File(book.filePath).name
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
                            put("fileName", File(member.filePath).name)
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

        return JSONObject().apply {
            put("schemaVersion", BACKUP_SCHEMA_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("readingProgress", progressArray)
            put("annotations", annotationsArray)
            put("collections", collectionsArray)
            put("dictionaryEntries", dictionaryArray)
        }.toString(2)
    }

    suspend fun createAutoBackup(): File = withContext(Dispatchers.IO) {
        val json = buildBackupJson()
        val file = autoBackupFile()
        file.parentFile?.mkdirs()
        file.writeText(json, Charsets.UTF_8)

        val folderUriRaw = runCatching {
            readerPreferencesDataStore.settings.first().backupFolderUri
        }.getOrNull()
        if (!folderUriRaw.isNullOrBlank()) {
            writeBackupToFolderUri(Uri.parse(folderUriRaw), json)
        }
        file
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
            val stream = context.contentResolver.openOutputStream(uri) ?: return@withContext false
            stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            true
        }.getOrDefault(false)
    }

    suspend fun importBackupFromJson(json: String): Int {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return -1
        val allBooks = bookDao.getAllBooksOnce()
        val booksByHash = allBooks
            .filter { !it.contentHash.isNullOrBlank() }
            .associateBy { it.contentHash!!.lowercase() }
        val booksByPath = allBooks.associateBy { it.filePath }
        val booksByNameAndSize = allBooks
            .filter { it.fileSizeBytes > 0L }
            .associateBy { File(it.filePath).name.lowercase() to it.fileSizeBytes }

        fun resolveBook(
            filePath: String,
            contentHash: String?,
            fileName: String?,
            fileSizeBytes: Long
        ): BookEntity? {
            if (!contentHash.isNullOrBlank()) {
                booksByHash[contentHash.lowercase()]?.let { return it }
            }
            if (filePath.isNotBlank()) {
                booksByPath[filePath]?.let { return it }
            }
            val effectiveName = fileName?.takeIf { it.isNotBlank() }
                ?: filePath.takeIf { it.isNotBlank() }?.let { File(it).name }
            if (!effectiveName.isNullOrBlank() && fileSizeBytes > 0L) {
                booksByNameAndSize[effectiveName.lowercase() to fileSizeBytes]?.let { return it }
            }
            return null
        }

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
            val existingByBookId = mutableMapOf<Long, List<AnnotationEntity>>()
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
                    annotationDao.observeAnnotationsForBook(book.id).first()
                }
                val duplicate = existing.any {
                    it.position == position &&
                        it.highlightedText == highlightedText &&
                        it.note == note &&
                        it.timestamp == timestamp
                }
                if (!duplicate) {
                    annotationDao.upsertAnnotation(
                        AnnotationEntity(
                            bookId = book.id,
                            chapterId = null,
                            highlightedText = highlightedText,
                            note = note,
                            position = position,
                            color = color,
                            timestamp = timestamp
                        )
                    )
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
                        collectionDao.addBookToCollection(
                            CollectionBookCrossRef(
                                collectionId = collectionId,
                                bookId = book.id,
                                addedAt = createdAt
                            )
                        )
                        restoredCount++
                    }
                } else {
                    val memberPaths = obj.optJSONArray("bookFilePaths")
                    if (memberPaths != null) {
                        for (j in 0 until memberPaths.length()) {
                            val path = memberPaths.optString(j, "")
                            val book = booksByPath[path] ?: continue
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

        val dictionaryArray = root.optJSONArray("dictionaryEntries")
        if (dictionaryArray != null) {
            for (i in 0 until dictionaryArray.length()) {
                val obj = dictionaryArray.optJSONObject(i) ?: continue
                val word = obj.optString("word", "").trim()
                if (word.isEmpty()) continue
                val definition = if (obj.has("definition") && !obj.isNull("definition")) {
                    obj.getString("definition")
                } else {
                    null
                }
                val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                val existing = dictionaryDao.getByWord(word)
                dictionaryDao.upsert(
                    DictionaryEntryEntity(
                        id = existing?.id ?: 0L,
                        word = word,
                        definition = definition,
                        createdAt = existing?.createdAt ?: createdAt
                    )
                )
                restoredCount++
            }
        }

        return restoredCount
    }

    suspend fun importBackupFromUri(uri: Uri): Int = withContext(Dispatchers.IO) {
        val json = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            }
        }.getOrNull() ?: return@withContext -1
        importBackupFromJson(json)
    }

    suspend fun importAutoBackup(): Int = withContext(Dispatchers.IO) {
        val file = autoBackupFile()
        if (!file.exists() || file.length() == 0L) return@withContext 0
        val json = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return@withContext -1
        importBackupFromJson(json)
    }

    companion object {
        const val BACKUP_SCHEMA_VERSION = 2
        const val AUTO_BACKUP_FILE_NAME = "quillshelf_auto_backup.json"
        const val AUTO_BACKUP_RELATIVE_PATH = "backups/quillshelf_auto_backup.json"
    }
}
