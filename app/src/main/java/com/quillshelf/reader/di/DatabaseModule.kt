package com.quillshelf.reader.di

import android.content.Context
import androidx.room.Room
import com.quillshelf.reader.data.local.database.QuillshelfDatabase
import com.quillshelf.reader.data.local.database.dao.AnnotationDao
import com.quillshelf.reader.data.local.database.dao.BookDao
import com.quillshelf.reader.data.local.database.dao.ChapterDao
import com.quillshelf.reader.data.local.database.dao.ReadingProgressDao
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
        ).build()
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
}
