package com.quillshelf.reader.di

import com.quillshelf.reader.data.engine.DocumentEngine
import com.quillshelf.reader.data.engine.DocumentInputSource
import com.quillshelf.reader.data.engine.SafDocumentInputSource
import com.quillshelf.reader.data.engine.docx.DocxDocumentEngine
import com.quillshelf.reader.data.engine.epub.ReadiumEpubMobiEngine
import com.quillshelf.reader.data.engine.pdf.MuPdfEngine
import com.quillshelf.reader.data.engine.text.TextDocumentEngine
import com.quillshelf.reader.data.repository.DocumentRepository
import com.quillshelf.reader.data.repository.DocumentRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class EngineModule {

    @Binds
    @Singleton
    abstract fun bindDocumentInputSource(
        impl: SafDocumentInputSource
    ): DocumentInputSource

    @Binds
    @Singleton
    abstract fun bindDocumentRepository(
        impl: DocumentRepositoryImpl
    ): DocumentRepository

    @Binds
    @IntoSet
    abstract fun bindMuPdfEngine(engine: MuPdfEngine): DocumentEngine

    @Binds
    @IntoSet
    abstract fun bindReadiumEpubMobiEngine(engine: ReadiumEpubMobiEngine): DocumentEngine

    @Binds
    @IntoSet
    abstract fun bindTextDocumentEngine(engine: TextDocumentEngine): DocumentEngine

    @Binds
    @IntoSet
    abstract fun bindDocxDocumentEngine(engine: DocxDocumentEngine): DocumentEngine
}
