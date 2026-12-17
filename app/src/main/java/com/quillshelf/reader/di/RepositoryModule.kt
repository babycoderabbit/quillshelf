package com.quillshelf.reader.di

import com.quillshelf.reader.data.repository.AnnotationRepository
import com.quillshelf.reader.data.repository.AnnotationRepositoryImpl
import com.quillshelf.reader.data.repository.BookReaderSettingsRepository
import com.quillshelf.reader.data.repository.BookReaderSettingsRepositoryImpl
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.BookRepositoryImpl
import com.quillshelf.reader.data.repository.ChapterRepository
import com.quillshelf.reader.data.repository.ChapterRepositoryImpl
import com.quillshelf.reader.data.repository.CollectionRepository
import com.quillshelf.reader.data.repository.CollectionRepositoryImpl
import com.quillshelf.reader.data.repository.DictionaryRepository
import com.quillshelf.reader.data.repository.DictionaryRepositoryImpl
import com.quillshelf.reader.data.repository.LibraryRootRepository
import com.quillshelf.reader.data.repository.LibraryRootRepositoryImpl
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.data.repository.ReadingProgressRepositoryImpl
import com.quillshelf.reader.data.repository.TrashRepository
import com.quillshelf.reader.data.repository.TrashRepositoryImpl
import com.quillshelf.reader.data.saf.SafDocumentScanner
import com.quillshelf.reader.data.saf.SafDocumentScannerImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindSafDocumentScanner(
        impl: SafDocumentScannerImpl
    ): SafDocumentScanner

    @Binds
    @Singleton
    abstract fun bindBookRepository(
        impl: BookRepositoryImpl
    ): BookRepository

    @Binds
    @Singleton
    abstract fun bindReadingProgressRepository(
        impl: ReadingProgressRepositoryImpl
    ): ReadingProgressRepository

    @Binds
    @Singleton
    abstract fun bindChapterRepository(
        impl: ChapterRepositoryImpl
    ): ChapterRepository

    @Binds
    @Singleton
    abstract fun bindAnnotationRepository(
        impl: AnnotationRepositoryImpl
    ): AnnotationRepository

    @Binds
    @Singleton
    abstract fun bindLibraryRootRepository(
        impl: LibraryRootRepositoryImpl
    ): LibraryRootRepository

    @Binds
    @Singleton
    abstract fun bindTrashRepository(
        impl: TrashRepositoryImpl
    ): TrashRepository

    @Binds
    @Singleton
    abstract fun bindCollectionRepository(
        impl: CollectionRepositoryImpl
    ): CollectionRepository

    @Binds
    @Singleton
    abstract fun bindBookReaderSettingsRepository(
        impl: BookReaderSettingsRepositoryImpl
    ): BookReaderSettingsRepository

    @Binds
    @Singleton
    abstract fun bindDictionaryRepository(
        impl: DictionaryRepositoryImpl
    ): DictionaryRepository
}
