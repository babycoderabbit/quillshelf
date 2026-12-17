package com.quillshelf.reader.di

import android.content.Context
import androidx.room.Room
import com.quillshelf.reader.data.local.database.Migrations
import com.quillshelf.reader.data.local.database.QuillshelfDatabase
import com.quillshelf.reader.data.local.database.dao.AnnotationDao
import com.quillshelf.reader.data.local.database.dao.BookDao
import com.quillshelf.reader.data.local.database.dao.BookReaderSettingsDao
import com.quillshelf.reader.data.local.database.dao.ChapterDao
import com.quillshelf.reader.data.local.database.dao.CollectionDao
import com.quillshelf.reader.data.local.database.dao.DictionaryDao
import com.quillshelf.reader.data.local.database.dao.ReadingProgressDao
import com.quillshelf.reader.data.local.database.dao.TrashDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private const val DATABASE_NAME = "quillshelf.db"

    @Provides
    @Singleton
    fun provideQuillshelfDatabase(
        @ApplicationContext context: Context
    ): QuillshelfDatabase {
        return Room.databaseBuilder(
            context,
            QuillshelfDatabase::class.java,
            DATABASE_NAME
        )
            .addMigrations(Migrations.MIGRATION_1_2, Migrations.MIGRATION_2_3, Migrations.MIGRATION_3_4)
            .build()
    }

    @Provides
    fun provideBookDao(database: QuillshelfDatabase): BookDao = database.bookDao()

    @Provides
    fun provideReadingProgressDao(database: QuillshelfDatabase): ReadingProgressDao =
        database.readingProgressDao()

    @Provides
    fun provideChapterDao(database: QuillshelfDatabase): ChapterDao = database.chapterDao()

    @Provides
    fun provideAnnotationDao(database: QuillshelfDatabase): AnnotationDao = database.annotationDao()

    @Provides
    fun provideTrashDao(database: QuillshelfDatabase): TrashDao = database.trashDao()

    @Provides
    fun provideCollectionDao(database: QuillshelfDatabase): CollectionDao =
        database.collectionDao()

    @Provides
    fun provideBookReaderSettingsDao(database: QuillshelfDatabase): BookReaderSettingsDao =
        database.bookReaderSettingsDao()

    @Provides
    fun provideDictionaryDao(database: QuillshelfDatabase): DictionaryDao =
        database.dictionaryDao()
}
