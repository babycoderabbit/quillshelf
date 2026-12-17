package com.quillshelf.reader.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.quillshelf.reader.data.local.database.dao.AnnotationDao
import com.quillshelf.reader.data.local.database.dao.BookDao
import com.quillshelf.reader.data.local.database.dao.BookReaderSettingsDao
import com.quillshelf.reader.data.local.database.dao.ChapterDao
import com.quillshelf.reader.data.local.database.dao.CollectionDao
import com.quillshelf.reader.data.local.database.dao.DictionaryDao
import com.quillshelf.reader.data.local.database.dao.ReadingProgressDao
import com.quillshelf.reader.data.local.database.dao.TrashDao
import com.quillshelf.reader.data.local.database.entity.AnnotationEntity
import com.quillshelf.reader.data.local.database.entity.BookEntity
import com.quillshelf.reader.data.local.database.entity.BookReaderSettingsEntity
import com.quillshelf.reader.data.local.database.entity.ChapterEntity
import com.quillshelf.reader.data.local.database.entity.CollectionBookCrossRef
import com.quillshelf.reader.data.local.database.entity.CollectionEntity
import com.quillshelf.reader.data.local.database.entity.DictionaryEntryEntity
import com.quillshelf.reader.data.local.database.entity.ReadingProgressEntity
import com.quillshelf.reader.data.local.database.entity.TrashRecordEntity

@Database(
    entities = [
        BookEntity::class,
        ReadingProgressEntity::class,
        ChapterEntity::class,
        AnnotationEntity::class,
        TrashRecordEntity::class,
        CollectionEntity::class,
        CollectionBookCrossRef::class,
        BookReaderSettingsEntity::class,
        DictionaryEntryEntity::class
    ],
    version = 4,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class QuillshelfDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun readingProgressDao(): ReadingProgressDao
    abstract fun chapterDao(): ChapterDao
    abstract fun annotationDao(): AnnotationDao
    abstract fun trashDao(): TrashDao
    abstract fun collectionDao(): CollectionDao
    abstract fun bookReaderSettingsDao(): BookReaderSettingsDao
    abstract fun dictionaryDao(): DictionaryDao
}
